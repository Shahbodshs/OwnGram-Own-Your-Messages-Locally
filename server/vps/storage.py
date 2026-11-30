#!/usr/bin/env python3
"""Storage maintenance for a dedicated FriendsGram Ubuntu VPS."""

import argparse
import json
import os
import re
import subprocess
import sys
import time
import uuid
from pathlib import Path

ROOT = Path("/opt/friendsgram")
TOPIC_GROUP = {"Inbox-T": "Inbox-MainCommunity-S", "Sync-T": "Sync-MainCommunity-S"}
HISTORY = ("messages", "saved_dialogs", "drafts", "message_read_outbox", "hash_tags", "user_pts_updates", "auth_seq_updates")
SCHEMA = set("""
auth_key_infos auth_keys auth_op_logs auth_seq_updates auth_users auths bot_commands bots
chat_invite_participants chat_invites chat_participants chats default_history_ttl devices
dialog_filters dialogs documents drafts encrypted_files hash_tags imported_contacts
message_read_outbox messages phone_books photo_sizes photos popular_contacts predefined_users
saved_dialogs unregistered_contacts user_contacts user_global_privacy_settings user_notify_settings
user_peer_blocks user_peer_settings user_presences user_privacies user_profile_photos user_pts_updates
user_saved_music user_settings username users video_sizes
""".split())
JOURNAL = {"friendsgram_maintenance", "friendsgram_media_gc"}
RESET_CACHE_PATTERNS = (
    "dialog.1#*", "pinned_dialog_id_list.1#*", "folder_pinned_dialog_id_list.1#*", "dialog_id_list.1#*",
    "folder_dialog_id_list.1#*", "user_conversations.1#*", "user_chats.1#*", "user_channels.1#*",
    "all_draft_id_list.1#*", "draft.1#*",
)
ID_TOKEN = re.compile(rb"(?<![0-9])[0-9]{1,19}(?![0-9])")
SQL_NAME = re.compile(r"[a-zA-Z0-9_]+")
OPAQUE_DOCS = """
    d.mime_type='application/x-friendsgram' AND d.uploaded_file_name='attachment.fg'
    AND d.document_id > 0 AND BINARY d.file_path = CONCAT(d.document_id, '.dat')
    AND d.thumb_id=0 AND d.video_thumb_id=0
"""


def quote_name(name):
    if not SQL_NAME.fullmatch(name):
        raise ValueError("Unexpected SQL identifier in the pinned schema.")
    return "`" + name + "`"


def confirm(phrase):
    if not sys.stdin.isatty():
        raise ValueError("Run this operation interactively from an administrator terminal.")
    if input(f"Type {phrase} to proceed: ").strip() != phrase:
        raise ValueError("Confirmation did not match. No changes were made.")


def chunks(iterator, size=40):
    batch = []
    for item in iterator:
        batch.append(item)
        if len(batch) == size:
            yield batch
            batch = []
    if batch:
        yield batch


def run(args, data=None, capture=False, check=True):
    return subprocess.run(args, input=data, text=True, encoding="utf-8", stdout=subprocess.PIPE if capture else None,
                          check=check)


class Storage:
    def __init__(self, root=ROOT):
        self.root = root
        self.pending = root / "private/maintenance/pending.json"
        self.compose_command = ["docker", "compose", "--project-directory", str(root), "--env-file", str(root / ".env"),
                                "-f", str(root / "compose.yaml"), "-f", str(root / "compose.vps.yaml")]
        self.mysql_command = self.compose_command + [
            "exec", "-T", "mysql", "sh", "-ec",
            'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql --batch --raw --skip-column-names -uroot teamgram',
        ]

    def compose(self, *args, **kwargs):
        return run(self.compose_command + list(args), **kwargs)

    def db(self, sql):
        return run(self.mysql_command, data=sql, capture=True).stdout.splitlines()

    def db_stream(self, sql):
        with subprocess.Popen(self.mysql_command, stdin=subprocess.PIPE, stdout=subprocess.PIPE) as child:
            child.stdin.write(sql.encode("utf-8"))
            child.stdin.close()
            for line in child.stdout:
                yield line.rstrip(b"\r\n")
            if child.wait() != 0:
                raise ValueError("MySQL failed while scanning attachment references.")

    def schema(self):
        engines = dict(line.split("\t", 1) for line in self.db(
            "SELECT table_name,engine FROM information_schema.tables "
            "WHERE table_schema=DATABASE() ORDER BY table_name;"))
        missing = SCHEMA - engines.keys()
        unknown = engines.keys() - SCHEMA - JOURNAL
        non_innodb = [name for name, engine in engines.items() if engine != "InnoDB"]
        if missing or unknown or non_innodb:
            raise ValueError(f"Unexpected VPS schema (missing {sorted(missing)}, additional {sorted(unknown)}, "
                             f"non-InnoDB {sorted(non_innodb)}). Maintenance stopped.")

    def journal_tables(self):
        self.db("""
            CREATE TABLE IF NOT EXISTS friendsgram_maintenance (
                operation CHAR(32) PRIMARY KEY
            ) ENGINE=InnoDB;
            CREATE TABLE IF NOT EXISTS friendsgram_media_gc (
                operation CHAR(32) NOT NULL, document_id BIGINT NOT NULL, PRIMARY KEY (operation, document_id)
            ) ENGINE=InnoDB;
        """)

    def candidates(self, days=None, reset=False):
        age = "" if days is None else f"AND d.created_at < UTC_TIMESTAMP() - INTERVAL {days} DAY"
        rows = self.db(f"""
            SELECT d.document_id, d.file_size FROM documents d
            WHERE {OPAQUE_DOCS} {age}
            AND (SELECT COUNT(*) FROM documents x WHERE x.document_id=d.document_id) = 1
            AND (SELECT COUNT(*) FROM documents x WHERE x.file_path=d.file_path) = 1
            ORDER BY d.document_id;
        """)
        candidates = dict(tuple(map(int, row.split("\t"))) for row in rows)
        if not candidates:
            return candidates
        columns = self.db("""
            SELECT table_name, column_name FROM information_schema.columns
            WHERE table_schema=DATABASE() AND
            (data_type='json' OR column_name IN ('document_id','file_id','file_path','media_id','photo_id','video_id'))
            ORDER BY table_name,column_name;
        """)
        for item in columns:
            table, column = item.split("\t")
            if table in JOURNAL or (table == "documents" and column in {"document_id", "file_path"}):
                continue
            if reset and (table in HISTORY or (table, column) == ("dialogs", "draft_message_data")):
                continue
            table_sql, column_sql = quote_name(table), quote_name(column)
            for line in self.db_stream(
                f"SELECT HEX(CAST({column_sql} AS CHAR)) FROM {table_sql} WHERE {column_sql} IS NOT NULL;"
            ):
                for match in ID_TOKEN.finditer(bytes.fromhex(line.decode("ascii"))):
                    candidates.pop(int(match.group()), None)
            if not candidates:
                break
        return candidates

    def running(self):
        return bool(self.compose("ps", "--status", "running", "-q", "teamgram", capture=True).stdout.strip())

    def save_state(self, state):
        directory = self.pending.parent
        with self.pending.with_suffix(".tmp").open("w", encoding="utf-8") as file:
            json.dump(state, file)
            file.flush()
            os.fsync(file.fileno())
        os.replace(self.pending.with_suffix(".tmp"), self.pending)
        descriptor = os.open(directory, os.O_RDONLY | os.O_DIRECTORY)
        try:
            os.fsync(descriptor)
        finally:
            os.close(descriptor)

    def validate_state(self, state):
        if not re.fullmatch(r"[0-9a-f]{32}", state["id"]) or state["kind"] not in {"prune", "reset"}:
            raise ValueError("Invalid maintenance journal.")
        if state["kind"] == "prune" and not 1 <= state["days"] <= 36500:
            raise ValueError("Invalid retention age in maintenance journal.")
        if not isinstance(state["restart"], bool) or not isinstance(state["done"], bool):
            raise ValueError("Invalid maintenance journal status.")
        if not isinstance(state["approved"], list) or any(type(item) is not int or item <= 0 for item in state["approved"]):
            raise ValueError("Invalid approved object list in maintenance journal.")

    def committed(self, state):
        identifier = state["id"]
        return bool(self.db(f"SELECT operation FROM friendsgram_maintenance WHERE operation='{identifier}';"))

    def apply_database(self, state):
        identifier = state["id"]
        if self.committed(state):
            return
        reset = state["kind"] == "reset"
        files = self.candidates(None if reset else state["days"], reset)
        if not reset:
            files = {key: size for key, size in files.items() if key in state["approved"]}
        sql = ["START TRANSACTION;"]
        if reset:
            sql.extend(f"DELETE FROM {quote_name(name)};" for name in HISTORY)
            sql.append("""
                UPDATE dialogs SET top_message=0, pinned_msg_id=0, unread_count=0, unread_mentions_count=0,
                    unread_reactions_count=0, unread_mark=0, draft_type=0, draft_message_data=CAST('null' AS JSON),
                    has_scheduled=0;
            """)
        for batch in chunks(files):
            values = ",".join(f"('{identifier}',{document})" for document in batch)
            sql.append(f"INSERT INTO friendsgram_media_gc VALUES {values};")
        sql.extend([
            f"DELETE d FROM documents d JOIN friendsgram_media_gc g ON d.document_id=g.document_id "
            f"WHERE g.operation='{identifier}' AND {OPAQUE_DOCS};",
            f"INSERT INTO friendsgram_maintenance VALUES ('{identifier}');",
            "COMMIT;",
        ])
        self.db("\n".join(sql))
        print(f"Committed database maintenance with {len(files)} attachment(s) queued for object cleanup.", flush=True)

    def kafka(self, tool, *arguments, **kwargs):
        return self.compose("exec", "-T", "kafka", "/opt/kafka/bin/" + tool + ".sh",
                            "--bootstrap-server", "kafka:9092", *arguments, **kwargs)

    def kafka_offsets(self, time_spec):
        offset_time = {"earliest": "-2", "latest": "-1"}[time_spec]
        topics = set(self.kafka("kafka-topics", "--list", capture=True).stdout.splitlines()) & TOPIC_GROUP.keys()
        offsets = {}
        for topic in sorted(topics):
            rows = self.kafka("kafka-get-offsets", "--topic", topic, "--time", offset_time, capture=True).stdout.splitlines()
            for row in rows:
                match = re.fullmatch(re.escape(topic) + r":([0-9]+):([0-9]+)", row.strip())
                if match:
                    partition, offset = map(int, match.groups())
                    offsets[(topic, partition)] = offset
            if not any(key[0] == topic for key in offsets):
                raise ValueError(f"Could not read Kafka offsets for {topic}.")
        return offsets

    def require_drained_topics(self):
        beginning = self.kafka_offsets("earliest")
        end = self.kafka_offsets("latest")
        if beginning.keys() != end.keys():
            raise ValueError("Kafka partitions changed during maintenance.")
        for topic, group in TOPIC_GROUP.items():
            pending = {partition: offset for (name, partition), offset in end.items()
                       if name == topic and offset > beginning[(name, partition)]}
            if not pending:
                continue
            for row in self.kafka("kafka-consumer-groups", "--describe", "--group", group, capture=True).stdout.splitlines():
                fields = row.split()
                if len(fields) >= 6 and fields[:2] == [group, topic] and fields[2].isdigit() and fields[3].isdigit():
                    partition, offset = map(int, fields[2:4])
                    if partition in pending and offset >= pending[partition]:
                        del pending[partition]
            if pending:
                raise ValueError(f"{topic} has unconsumed records. Resolve the consumer lag before maintenance.")

    def purge_chat_topics(self):
        beginning = self.kafka_offsets("earliest")
        end = self.kafka_offsets("latest")
        if beginning.keys() != end.keys():
            raise ValueError("Kafka partitions changed during maintenance.")
        partitions = [{"topic": topic, "partition": partition, "offset": offset}
                      for (topic, partition), offset in end.items() if offset > beginning[(topic, partition)]]
        if not partitions:
            return
        script = (
            'set -eu; path=$(mktemp); trap \'rm -f "$path"\' EXIT; cat >"$path"; '
            '/opt/kafka/bin/kafka-delete-records.sh --bootstrap-server kafka:9092 --offset-json-file "$path"'
        )
        self.compose("exec", "-T", "kafka", "sh", "-c", script, data=json.dumps({"partitions": partitions, "version": 1}))
        beginning = self.kafka_offsets("earliest")
        for key, offset in end.items():
            if beginning.get(key, -1) < offset:
                raise ValueError("Kafka did not confirm removal of all prior chat records. Resume maintenance.")

    def clear_cache(self, patterns=(), names=()):
        for pattern in patterns:
            result = self.compose("exec", "-T", "redis", "redis-cli", "--raw", "--scan", "--pattern", pattern, capture=True)
            pattern_key = re.compile(re.escape(pattern[:-1]) + r"-?[0-9]+(?:_-?[0-9]+)?")
            keys = [key for key in result.stdout.splitlines() if pattern_key.fullmatch(key)]
            for batch in chunks(keys):
                self.clear_cache(names=batch)
        for batch in chunks(names):
            result = self.compose("exec", "-T", "redis", "redis-cli", "--raw", "UNLINK", *batch, capture=True)
            if not result.stdout.strip().isdigit():
                raise ValueError("Redis did not confirm cache invalidation.")

    def remove_objects(self, operation):
        ids = [int(row) for row in self.db(
            f"SELECT document_id FROM friendsgram_media_gc WHERE operation='{operation}' ORDER BY document_id;")]
        if any(document <= 0 for document in ids):
            raise ValueError("Invalid object ID in maintenance journal.")
        for batch in chunks(ids, 20):
            self.clear_cache(names=[key for document in batch for key in
                                    (f"document_{document}", f"cache_file_info_{document}")])
            targets = [f"local/documents/{document}.dat" for document in batch]
            script = (
                'set -eu; mc alias set local http://minio:9000 minio "$FG_MINIO_PASSWORD" >/dev/null; '
                r'''for target in "$@"; do
  if output=$(mc --quiet rm --force "$target" 2>&1); then
    continue
  fi
  if [ -z "$output" ]; then
    printf 'mc failed without diagnostics for %s\n' "$target"
  else
    printf '%s\n' "$output"
  fi
done'''
            )
            result = self.compose("run", "--rm", "--no-deps", "-T", "--entrypoint", "sh",
                                  "minio-init", "-c", script, "fg", *targets, capture=True)
            absent = {f"mc: <ERROR> Failed to remove `{target}`. Object does not exist" for target in targets}
            for line in result.stdout.splitlines():
                if line and line.removesuffix(".") not in absent:
                    raise RuntimeError(f"MinIO removal failed: {line}")
            self.db(f"DELETE FROM friendsgram_media_gc WHERE operation='{operation}' "
                    f"AND document_id IN ({','.join(map(str, batch))});")

    def maintenance(self, state):
        self.validate_state(state)
        if not state["done"]:
            self.compose("stop", "teamgram")
            if self.running():
                raise ValueError("Teamgram did not stop.")
            self.schema()
            self.journal_tables()
            if not self.committed(state):
                self.require_drained_topics()
            self.apply_database(state)
            if state["kind"] == "reset":
                self.purge_chat_topics()
                self.clear_cache(patterns=RESET_CACHE_PATTERNS)
            self.remove_objects(state["id"])
            state["done"] = True
            self.save_state(state)
        # Keep the committed operation record as a small audit trail and an idempotency marker.
        self.pending.unlink()
        if state["restart"]:
            self.compose("up", "-d", "--no-build", "--pull", "never", "--wait", "--wait-timeout", "480", "teamgram")
        print("Storage maintenance completed.")

    def begin(self, kind, days, apply):
        self.schema()
        candidates = self.candidates(days, kind == "reset")
        print(f"{len(candidates)} managed object(s), {sum(candidates.values()):,} ciphertext bytes eligible.")
        if kind == "reset":
            print(f"{self.db('SELECT COUNT(*) FROM messages;')[0]} message rows will be removed, plus related history and update records.")
        if not apply or (kind == "prune" and not candidates):
            return
        self.require_drained_topics()
        confirm("RESET HISTORY" if kind == "reset" else "DELETE OLD MEDIA")
        state = {"id": uuid.uuid4().hex, "kind": kind, "days": days,
                 "approved": list(candidates) if kind == "prune" else [], "restart": self.running(), "done": False}
        self.save_state(state)
        self.maintenance(state)

    def abort(self, state):
        present = self.db("SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE() "
                          "AND table_name='friendsgram_maintenance';")
        if state["done"] or (present and self.committed(state)):
            raise ValueError("Database changes committed. Resume the maintenance to finish cleanup.")
        confirm("CANCEL MAINTENANCE")
        self.pending.unlink()
        if state["restart"]:
            self.compose("up", "-d", "--no-build", "--pull", "never", "--wait", "--wait-timeout", "480", "teamgram")
        print("Maintenance cancelled before database changes.")

    def report(self):
        print("Host filesystems", flush=True)
        docker_root = run(["docker", "info", "--format", "{{.DockerRootDir}}"], capture=True).stdout.strip()
        paths = {str(self.root), docker_root}
        if Path("/var/lib/containerd").is_dir():
            paths.add("/var/lib/containerd")
        run(["df", "-h", "--", *sorted(paths)])
        print("Docker storage", flush=True)
        run(["docker", "system", "df"])
        print("FriendsGram services and volumes", flush=True)
        self.compose("ps", "-a")
        for name in ("mysql", "redis", "etcd", "kafka", "media"):
            path = run(["docker", "volume", "inspect", "--format", "{{.Mountpoint}}", "friendsgram_" + name],
                       capture=True, check=False)
            if path.returncode == 0:
                print(name, flush=True)
                run(["du", "-sh", "--", path.stdout.strip()], check=False)
        run(["du", "-sh", "--", str(self.root / "private")], check=False)
        for service in ("teamgram", "mysql", "redis", "etcd", "kafka", "minio"):
            container = self.compose("ps", "-a", "-q", service, capture=True).stdout.strip()
            if container and re.fullmatch("[0-9a-f]+", container):
                path = run(["docker", "inspect", "--format", "{{.LogPath}}", container], capture=True).stdout.strip()
                if path and Path(path).is_file():
                    print(f"{service} container logs", flush=True)
                    run(["du", "-sh", "--", str(Path(path).parent)], check=False)
        if self.pending.exists():
            print("Maintenance is pending. Run storage.py resume before starting Teamgram.")

    def cleanup(self, apply, docker_unused, journal):
        directory = self.root / "staging"
        files = []
        if directory.is_dir() and not directory.is_symlink():
            for path in directory.glob("*.partial"):
                if not path.is_symlink() and path.is_file() and path.stat().st_mtime < time.time() - 7 * 86400:
                    files.append(path)
        print(f"{len(files)} staging .partial file(s) older than seven days.")
        if docker_unused:
            print("Docker-wide dangling images and unused build cache older than seven days.")
        if journal:
            print("Host journal rotation and vacuum to a 200 MiB archived-log target.")
        if not apply:
            return
        confirm("CLEAN UNUSED DATA")
        for path in files:
            path.unlink()
        if docker_unused:
            run(["docker", "image", "prune", "-f", "--filter", "until=168h"])
            run(["docker", "builder", "prune", "-f", "--filter", "until=168h"])
        if journal:
            run(["journalctl", "--rotate", "--vacuum-size=200M"])


def main():
    import fcntl

    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="operation", required=True)
    commands.add_parser("report")
    commands.add_parser("resume")
    commands.add_parser("abort")
    prune = commands.add_parser("prune-media")
    prune.add_argument("--days", type=int, default=30)
    prune.add_argument("--apply", action="store_true")
    reset = commands.add_parser("reset-history")
    reset.add_argument("--apply", action="store_true")
    cleanup = commands.add_parser("cleanup")
    cleanup.add_argument("--apply", action="store_true")
    cleanup.add_argument("--docker-unused", action="store_true")
    cleanup.add_argument("--journal", action="store_true")
    args = parser.parse_args()
    if os.geteuid() != 0:
        parser.error("Run with sudo.")
    if args.operation == "prune-media" and not 1 <= args.days <= 36500:
        parser.error("--days must be between 1 and 36500.")
    os.umask(0o077)
    storage = Storage()
    if not (ROOT / ".env").is_file() or not storage.pending.parent.is_dir():
        parser.error("Run vps/runtime.sh init first.")
    with (storage.pending.parent / "lock").open("a", encoding="ascii") as lock:
        try:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            raise ValueError("Another FriendsGram management command is running.") from None
        if args.operation == "report":
            storage.report()
        elif args.operation in {"resume", "abort"}:
            if not storage.pending.exists():
                raise ValueError("There is no pending maintenance.")
            state = json.loads(storage.pending.read_text(encoding="utf-8"))
            storage.validate_state(state)
            if args.operation == "resume":
                confirm("RESUME MAINTENANCE")
                storage.maintenance(state)
            else:
                storage.abort(state)
        elif storage.pending.exists():
            raise ValueError("Finish the pending maintenance with storage.py resume first.")
        elif args.operation == "cleanup":
            storage.cleanup(args.apply, args.docker_unused, args.journal)
        elif args.operation == "prune-media":
            storage.begin("prune", args.days, args.apply)
        else:
            storage.begin("reset", None, args.apply)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, subprocess.CalledProcessError, KeyError, EOFError) as error:
        print(error, file=sys.stderr)
        if (ROOT / "private/maintenance/pending.json").exists():
            print("Teamgram startup is held until you run storage.py resume.", file=sys.stderr)
        sys.exit(1)
