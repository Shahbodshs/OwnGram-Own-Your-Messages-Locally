# Server management

Run commands from `/opt/friendsgram` in the Ubuntu shell. Use `sudo bash vps/runtime.sh add-user alice` to issue credentials. This toolkit exposes add-user. Account listing, revocation and password reset are not implemented as public manager commands.

Use `sudo bash vps/runtime.sh status` for health, `sudo bash vps/runtime.sh logs teamgram` for recent gateway/application service output and `sudo bash vps/runtime.sh stop` followed by `sudo bash vps/runtime.sh start` to restart. Use `df -h`, `free -h`, `uptime` and `sudo docker system df` for system metrics. Log rotation and Kafka retention are set in the VPS Compose override.

Preview actions with `sudo python3 vps/storage.py report`, `sudo python3 vps/storage.py cleanup`, `sudo python3 vps/storage.py prune-media --days 30`, and `sudo python3 vps/storage.py reset-history`. Back up first. Adding `--apply` requests confirmation before destructive operations. The history reset targets chat data and preserves accounts, authentication, key files and instance configuration. Read the preview before approving. Use `sudo python3 vps/storage.py resume` to finish interrupted maintenance. Do not remove maintenance journals by hand.

Only tracked protected document objects are eligible for the managed object removal queue. Ordinary GIFs, profile pictures and unmanaged objects can remain after history deletion. Backups, local device caches and recipients' copies are outside the scope of server deletion.

To inspect stored data, use a disposable deployment and uniquely identifiable test strings and files. Verify the database stores the `FG1:` or `FGM1:` envelope, that original attachment names and captions are absent, and that protected objects cannot be opened as their original file types. Separately verify that GIF and profile images are readable as documented. An envelope prefix alone cannot prove correct encryption.


After sending a disposable test message containing the marker `FG_TEST_ONLY_012345`, run the following read-only query from the toolkit folder. It reports counts and leaves database contents out of the console.

```bash
sudo docker compose --env-file .env -f compose.yaml -f compose.vps.yaml exec -T mysql sh -ec '
  MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql --batch --raw -uroot teamgram -e "$1"
' fg "SELECT COUNT(*) AS rows_with_envelopes FROM messages WHERE LOCATE('FG1:',message_data)>0 OR LOCATE('FGM1:',message_data)>0; SELECT COUNT(*) AS rows_with_clear_marker FROM messages WHERE LOCATE('FG_TEST_ONLY_012345',message_data)>0;"
```

Expect the envelope count to increase after new protected sends and the clear-marker count to remain zero. Check the send itself succeeded before interpreting a zero. This query exercises the expected message table and cannot establish correctness for every storage location.
