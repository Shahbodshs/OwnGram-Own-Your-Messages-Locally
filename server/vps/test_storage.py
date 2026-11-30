import json
import re
import os
import subprocess
import tempfile
import unittest
from pathlib import Path
from subprocess import CompletedProcess
from unittest.mock import Mock, patch

from storage import HISTORY, SCHEMA, Storage


class MaintenanceTest(unittest.TestCase):
    def test_schema_matches_pinned_archive(self):
        checkout = os.environ.get("FG_TEAMGRAM_TEST_SOURCE")
        if not checkout:
            self.skipTest("Set FG_TEAMGRAM_TEST_SOURCE to the pinned Teamgram checkout.")
        rev = subprocess.check_output(["git", "-C", checkout, "rev-parse", "HEAD"], text=True).strip()
        self.assertEqual(rev, "8adf26bc071159c12a62c22ad49625a73e922e79")
        sql = "\n".join(file.read_text(encoding="utf-8-sig")
                        for file in (Path(checkout) / "teamgramd/deploy/sql").glob("*.sql"))
        tables = set(re.findall(r"CREATE TABLE (?:IF NOT EXISTS )?`([a-zA-Z0-9_]+)", sql, re.I))
        self.assertEqual(SCHEMA, tables)

    def test_candidate_references_and_reset_scope(self):
        storage = Storage()
        storage.db = Mock(side_effect=[
            ["1001\t100", "1002\t200", "1003\t300", "1004\t400"],
            ["documents\tdocument_id", "messages\tmessage_data", "user_saved_music\tdocument_id", "auth_seq_updates\tupdate_data"],
            ["1001\t100", "1002\t200", "1003\t300", "1004\t400"],
            ["documents\tdocument_id", "messages\tmessage_data", "user_saved_music\tdocument_id", "auth_seq_updates\tupdate_data"],
        ])

        def stream(sql):
            values = {"messages": b'{"media":{"document":{"id":"1001"}},"random_number":11004}',
                      "user_saved_music": b"1002", "auth_seq_updates": b'{"nested": [{"document_id": 1003}]}'}
            table = re.search(r"FROM `([a-z_]+)`", sql)[1]
            yield values[table].hex().encode()

        storage.db_stream = stream
        self.assertEqual(storage.candidates(30), {1004: 400})
        self.assertEqual(storage.candidates(reset=True), {1001: 100, 1003: 300, 1004: 400})
        self.assertIn("INTERVAL 30 DAY", storage.db.call_args_list[0].args[0])

    def test_transaction_records_object_queue_and_preserves_account_tables(self):
        storage = Storage()
        storage.db = Mock(return_value=[])
        storage.candidates = Mock(return_value={1003: 300})
        state = {"id": "a" * 32, "kind": "reset", "days": None}
        storage.apply_database(state)
        sql = storage.db.call_args.args[0]
        self.assertTrue(sql.startswith("START TRANSACTION;"))
        self.assertTrue(sql.endswith("COMMIT;"))
        self.assertLess(sql.index("INSERT INTO friendsgram_media_gc"), sql.index("DELETE d FROM documents"))
        for table in HISTORY:
            self.assertIn(f"DELETE FROM `{table}`", sql)
        for table in ("users", "auths", "auth_keys", "auth_users", "chats", "chat_participants", "devices"):
            self.assertNotIn(f"DELETE FROM `{table}`", sql)
        self.assertNotIn("TRUNCATE", sql)

    def test_object_removal_failure_leaves_queue(self):
        storage = Storage()
        storage.db = Mock(side_effect=[["1003"], []])
        storage.clear_cache = Mock()
        storage.compose = Mock(side_effect=ValueError("MinIO not available"))
        with self.assertRaises(ValueError):
            storage.remove_objects("a" * 32)
        self.assertEqual(storage.db.call_count, 1)
        storage.db = Mock(side_effect=[["1003"], []])
        storage.compose = Mock(return_value=CompletedProcess([], 0, stdout=""))
        storage.remove_objects("a" * 32)
        arguments = storage.compose.call_args.args
        self.assertEqual(arguments[-1], "local/documents/1003.dat")
        self.assertIn("DELETE FROM friendsgram_media_gc", storage.db.call_args.args[0])

    def test_missing_object_is_accepted_but_unexpected_diagnostic_is_retained(self):
        storage = Storage()
        storage.clear_cache = Mock()
        for diagnostic, success in (
            ("mc: <ERROR> Failed to remove `local/documents/1003.dat`. Object does not exist.", True),
            ("mc: <ERROR> Failed to remove `local/documents/1003.dat`. Access Denied.", False),
            ("mc: <ERROR> Failed to remove `local/documents/9999.dat`. Object does not exist.", False),
        ):
            storage.db = Mock(side_effect=[["1003"], []])
            storage.compose = Mock(return_value=CompletedProcess([], 0, stdout=diagnostic))
            if success:
                storage.remove_objects("a" * 32)
                self.assertEqual(storage.db.call_count, 2)
            else:
                with self.assertRaises(RuntimeError):
                    storage.remove_objects("a" * 32)
                self.assertEqual(storage.db.call_count, 1)

    def test_resume_skips_committed_database_mutation(self):
        storage = Storage()
        storage.db = Mock(return_value=["a" * 32])
        storage.candidates = Mock()
        storage.apply_database({"id": "a" * 32, "kind": "reset", "days": None})
        storage.candidates.assert_not_called()
        self.assertEqual(storage.db.call_count, 1)

    def test_only_known_kafka_partitions_are_removed_and_verified(self):
        storage = Storage()
        storage.kafka_offsets = Mock(side_effect=[
            {("Inbox-T", 0): 4, ("Sync-T", 0): 3},
            {("Inbox-T", 0): 10, ("Sync-T", 0): 3},
            {("Inbox-T", 0): 10, ("Sync-T", 0): 3},
        ])
        storage.compose = Mock()
        storage.purge_chat_topics()
        self.assertEqual(json.loads(storage.compose.call_args.kwargs["data"]),
                         {"version": 1, "partitions": [{"topic": "Inbox-T", "partition": 0, "offset": 10}]})

    def test_redis_blocklist_preserves_other_keys(self):
        storage = Storage()
        storage.compose = Mock(side_effect=[
            CompletedProcess([], 0, "dialog.1#1_-4\ndialog.1#user-counter\nauth_41\n"),
            CompletedProcess([], 0, "1\n"),
        ])
        storage.clear_cache(patterns=["dialog.1#*"])
        self.assertEqual(storage.compose.call_args.args[-2:], ("UNLINK", "dialog.1#1_-4"))

    def test_cleanup_dry_run_and_confirmation(self):
        with tempfile.TemporaryDirectory() as root:
            storage = Storage(Path(root))
            directory = Path(root) / "staging"
            directory.mkdir()
            candidate = directory / "old.partial"
            candidate.touch()
            with patch("storage.time.time", return_value=candidate.stat().st_mtime + 8 * 86400):
                storage.cleanup(False, False, False)
                self.assertTrue(candidate.exists())
                with patch("storage.confirm", side_effect=ValueError("Declined")):
                    with self.assertRaises(ValueError):
                        storage.cleanup(True, False, False)
                self.assertTrue(candidate.exists())
                with patch("storage.confirm") as confirmation:
                    storage.cleanup(True, False, False)
                confirmation.assert_called_once_with("CLEAN UNUSED DATA")
                self.assertFalse(candidate.exists())


if __name__ == "__main__":
    unittest.main()
