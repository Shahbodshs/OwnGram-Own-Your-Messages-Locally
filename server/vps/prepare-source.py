#!/usr/bin/env python3
"""Prepare the pinned Teamgram source for the existing FriendsGram container build."""

import re
import shutil
import sys
from pathlib import Path


def edit(path, pattern, replacement, expected=1):
    updated, count = re.subn(pattern, replacement, path.read_text(encoding="utf-8"))
    if count != expected:
        raise ValueError(f"Unexpected contents in {path.name}: {count} patch matches")
    path.write_text(updated, encoding="utf-8", newline="\n")


def prepare(bundle, build):
    auth = build / "app/bff/authorization/internal"
    accounts = build / "internal/friendsgram/accounts"
    admin = build / "cmd/friendsgram-admin"
    accounts.mkdir(parents=True)
    admin.mkdir(parents=True)
    for name in ("accounts.go", "accounts_test.go"):
        shutil.copyfile(bundle / name, accounts / name)
    shutil.copyfile(bundle / "admin.go", admin / "main.go")
    shutil.copyfile(bundle / "verifier.go", build / "pkg/code/none/none_verify_code.go")
    shutil.copyfile(bundle / "server.Dockerfile", build / "Dockerfile")

    sample = build / "teamgramd/bin/server_pkcs1.key"
    sample.unlink(missing_ok=True)
    for script in build.rglob("*.sh"):
        original = script.read_bytes()
        if b"\r\n" in original:
            script.write_bytes(original.replace(b"\r\n", b"\n"))

    send = auth / "core/auth.sendCode_handler.go"
    edit(send, r"(?s)\n\tif phoneRegistered \{\n\t\t// https://core\.telegram\.org/api/auth#future-auth-tokens.*?(?=\n\t// phoneRegistered = user != nil)", "", 1)
    edit(send, r'(?m)^[ \t]*"fmt"\n', "", 1)
    edit(send, r'(?m)^[ \t]*"github\.com/teamgram/teamgram-server/app/service/authsession/authsession"\n', "", 1)
    edit(send, "needSendSms = false", "needSendSms = true", 2)

    edit(auth / "logic/auth_logic.go",
         r"if codeData\.State != model\.CodeStateOk &&\s*codeData\.State != model\.CodeStateSignIn &&\s*codeData\.State != model\.CodeStateDeleted &&\s*codeData\.State != model\.CodeStateSignUp \{",
         "if codeData.State != model.CodeStateSignIn {")
    rpc = auth / "server/grpc/service/authorization_service_impl.go"
    value = rpc.read_text(encoding="utf-8")
    rpc.write_text(re.sub(r'(?m)^\s*c\.Logger\.Debugf\("auth\.signIn - metadata:[^\n]+\n', "\n", value),
                   encoding="utf-8", newline="\n")

    for config in (build / "teamgramd/etc2").glob("*.yaml"):
        value = config.read_text(encoding="utf-8")
        value = re.sub(r"(?m)^Telemetry:[ \t]*\n(?:[ \t]+[^\n]*\n)*", "", value)
        value = value.replace("Level: debug", "Level: error")
        if config.name == "gnetway.yaml":
            value = (bundle / "vps/gateway.template.yaml").read_text(encoding="utf-8")
        config.write_text(value, encoding="utf-8", newline="\n")

    dfs = build / "app/service/dfs/internal/dao/ssdb.go"
    edit(dfs, re.escape('"conn.Send(HSET %d, %d, %s) error(%v)", ownerId, fileId, filePart, err'),
         '"conn.Send(HSET %d, %d, %d) error(%v)", ownerId, fileId, filePart, err')

    sql = build / "teamgramd/deploy/sql"
    edit(sql / "migrate-20260309.sql",
         r"(?m)^(  ADD KEY `idx_chat_user` \(`chat_id`, `user_id`\)),\n  ADD KEY `idx_chat_requested` \(`chat_id`, `requested`\);",
         r"\1;")
    (sql / "Dockerfile").write_text("FROM mysql:8.0\nCOPY *.sql /docker-entrypoint-initdb.d/\n", encoding="utf-8")


if __name__ == "__main__":
    prepare(*(Path(p).resolve() for p in sys.argv[1:]))
