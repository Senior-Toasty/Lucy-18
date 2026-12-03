#!/usr/bin/env python3
import base64
import json
import os
import signal
import subprocess
import sys
import time
import urllib.error
import urllib.request

PROJECT_ID = "lucy-4a8b8"
HOST = "127.0.0.1"
PORT = 8089
EMULATOR_JAR = "/opt/firebase-emulators/cloud-firestore-emulator-v1.22.0.jar"
RULES_PATH = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "firestore.rules")


def b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def make_emulator_jwt(uid: str) -> str:
    now = int(time.time())
    header = b64url(json.dumps({"alg": "none", "typ": "JWT"}).encode("utf-8"))
    payload = b64url(json.dumps({
        "iss": f"https://securetoken.google.com/{PROJECT_ID}",
        "aud": PROJECT_ID,
        "auth_time": now,
        "user_id": uid,
        "sub": uid,
        "iat": now,
        "exp": now + 3600,
        "email": f"{uid}@lucy.test",
        "email_verified": True,
        "firebase": {"sign_in_provider": "password"},
    }).encode("utf-8"))
    return f"{header}.{payload}."


def http_req(method: str, url: str, body=None, token: str | None = None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    data = None if body is None else json.dumps(body).encode("utf-8")
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=10) as resp:
            return resp.status, resp.read().decode("utf-8")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8")


def firestore_value(v):
    if v is None:
        return {"nullValue": None}
    if isinstance(v, bool):
        return {"booleanValue": v}
    if isinstance(v, int):
        return {"integerValue": str(v)}
    if isinstance(v, str):
        return {"stringValue": v}
    raise TypeError(f"Unsupported type: {type(v)}")


def to_fields(d: dict) -> dict:
    return {"fields": {k: firestore_value(v) for k, v in d.items()}}


def wait_for_emulator():
    url = f"http://{HOST}:{PORT}/"
    for _ in range(40):
        try:
            with urllib.request.urlopen(url, timeout=1):
                return
        except Exception:
            time.sleep(0.25)
    raise RuntimeError("Firestore emulator did not start in time")


def main():
    if not os.path.exists(EMULATOR_JAR):
        print(f"SKIP: Emulator jar not found at {EMULATOR_JAR}")
        sys.exit(1)

    with open(RULES_PATH, "r", encoding="utf-8") as f:
        rules_src = f.read()

    proc = subprocess.Popen(
        ["java", "-jar", EMULATOR_JAR, f"--host={HOST}", f"--port={PORT}"],
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )
    try:
        wait_for_emulator()

        status, resp = http_req(
            "PUT",
            f"http://{HOST}:{PORT}/emulator/v1/projects/{PROJECT_ID}:securityRules",
            {"rules": {"files": [{"name": "firestore.rules", "content": rules_src}]}},
        )
        assert status == 200, f"Failed to load rules: {status} {resp}"

        uid_a = "user_alpha"
        uid_b = "user_beta"
        tok_a = make_emulator_jwt(uid_a)
        tok_b = make_emulator_jwt(uid_b)
        base_docs = f"http://{HOST}:{PORT}/v1/projects/{PROJECT_ID}/databases/(default)/documents"

        valid_backup = {
            "version": 1,
            "backupId": "bkp_0001",
            "uid": uid_a,
            "status": "staging",
            "keyMode": "PASSPHRASE",
            "saltB64": "abcdefghijklmnop",
            "kdfIterations": 120000,
            "ivB64": "abcdefghijkl",
            "ciphertextB64": "ciphertext1234567890",
            "wrappedKeyB64": None,
            "wrappedKeyIvB64": None,
            "aad": f"lucy-backup-v1|uid={uid_a}|id=bkp_0001|ver=1",
            "plaintextSha256": "a" * 64,
            "createdAtMs": 1700000000000,
            "appVersion": "1.0.0",
            "schemaVersion": 1,
            "summaryGoalCount": 2,
            "summaryTxnCount": 5,
            "summarySizeBytes": 2048,
        }

        # 1. Unauthenticated create backup -> 403
        st, _ = http_req("PATCH", f"{base_docs}/users/{uid_a}/backups/bkp_0001?currentDocument.exists=false", to_fields(valid_backup))
        assert st == 403, f"Expected 403 for unauth backup create, got {st}"

        # 2. Direct create with status='complete' -> 403
        bad_complete = dict(valid_backup, status="complete")
        st, _ = http_req("PATCH", f"{base_docs}/users/{uid_a}/backups/bkp_0001?currentDocument.exists=false", to_fields(bad_complete), tok_a)
        assert st == 403, f"Expected 403 for direct complete backup create, got {st}"

        # 3. Cross-user create -> 403
        st, _ = http_req("PATCH", f"{base_docs}/users/{uid_a}/backups/bkp_0001?currentDocument.exists=false", to_fields(valid_backup), tok_b)
        assert st == 403, f"Expected 403 for cross-user backup create, got {st}"

        # 4. Owner valid staging create -> 200
        st, resp = http_req("PATCH", f"{base_docs}/users/{uid_a}/backups/bkp_0001?currentDocument.exists=false", to_fields(valid_backup), tok_a)
        assert st == 200, f"Expected 200 for valid staging create, got {st}: {resp}"

        # 5. Cross-user read -> 403
        st, _ = http_req("GET", f"{base_docs}/users/{uid_a}/backups/bkp_0001", token=tok_b)
        assert st == 403, f"Expected 403 for cross-user backup read, got {st}"

        # 6. Owner read -> 200
        st, _ = http_req("GET", f"{base_docs}/users/{uid_a}/backups/bkp_0001", token=tok_a)
        assert st == 200, f"Expected 200 for owner backup read, got {st}"

        # 7. Owner promote staging -> complete (only status changed) -> 200
        st, resp = http_req("PATCH", f"{base_docs}/users/{uid_a}/backups/bkp_0001?updateMask.fieldPaths=status", to_fields({"status": "complete"}), tok_a)
        assert st == 200, f"Expected 200 for staging->complete update, got {st}: {resp}"

        # 8. Attempt to mutate complete -> staging or modify ciphertext -> 403
        st, _ = http_req("PATCH", f"{base_docs}/users/{uid_a}/backups/bkp_0001?updateMask.fieldPaths=status", to_fields({"status": "staging"}), tok_a)
        assert st == 403, f"Expected 403 for complete->staging downgrade, got {st}"

        # 9. Sync document valid create/update -> 200
        valid_sync = {
            "uid": uid_a,
            "entityKey": "goal:g1",
            "entityType": "goal",
            "entityId": "g1",
            "operation": "UPSERT",
            "payloadJson": "{\"id\":\"g1\"}",
            "payloadHash": "b" * 64,
            "version": 1,
            "updatedAtMs": 1700000000100,
        }
        st, resp = http_req("PATCH", f"{base_docs}/users/{uid_a}/sync_docs/goal:g1", to_fields(valid_sync), tok_a)
        assert st == 200, f"Expected 200 for valid sync doc write, got {st}: {resp}"

        valid_shop_sync = {
            "uid": uid_a,
            "entityKey": "shop_inventory:acc_coin_medallion",
            "entityType": "shop_inventory",
            "entityId": "acc_coin_medallion",
            "operation": "UPSERT",
            "payloadJson": "{\"item_id\":\"acc_coin_medallion\"}",
            "payloadHash": "c" * 64,
            "version": 1,
            "updatedAtMs": 1700000000150,
        }
        st, resp = http_req("PATCH", f"{base_docs}/users/{uid_a}/sync_docs/shop_inventory:acc_coin_medallion", to_fields(valid_shop_sync), tok_a)
        assert st == 200, f"Expected 200 for valid shop_inventory sync doc write, got {st}: {resp}"
        st, _ = http_req("PATCH", f"{base_docs}/users/{uid_a}/sync_docs/shop_inventory:acc_coin_medallion", to_fields(valid_shop_sync), tok_b)
        assert st == 403, f"Expected 403 for cross-user shop_inventory sync write, got {st}"

        for entity_type, entity_id in [
            ("mission_claim", "intro_first_step:lifetime:0"),
            ("gamification_action", "lesson_completed:emergency_buffer"),
            ("collectible_unlock", "col_compass_charm"),
        ]:
            key = f"{entity_type}:{entity_id}"
            doc = {
                "uid": uid_a,
                "entityKey": key,
                "entityType": entity_type,
                "entityId": entity_id,
                "operation": "UPSERT",
                "payloadJson": f"{{\"id\":\"{entity_id}\"}}",
                "payloadHash": "d" * 64,
                "version": 1,
                "updatedAtMs": 1700000000180,
            }
            st, resp = http_req("PATCH", f"{base_docs}/users/{uid_a}/sync_docs/{key}", to_fields(doc), tok_a)
            assert st == 200, f"Expected 200 for valid {entity_type} sync doc write, got {st}: {resp}"
            st, _ = http_req("PATCH", f"{base_docs}/users/{uid_a}/sync_docs/{key}", to_fields(doc), tok_b)
            assert st == 403, f"Expected 403 for cross-user {entity_type} sync write, got {st}"

        # 10. Sync document cross-user write/read -> 403
        st, _ = http_req("GET", f"{base_docs}/users/{uid_a}/sync_docs/goal:g1", token=tok_b)
        assert st == 403, f"Expected 403 for cross-user sync read, got {st}"
        st, _ = http_req("PATCH", f"{base_docs}/users/{uid_a}/sync_docs/goal:g1", to_fields(valid_sync), tok_b)
        assert st == 403, f"Expected 403 for cross-user sync write, got {st}"

        # 11. Sync document version downgrade -> 403
        st, resp = http_req("PATCH", f"{base_docs}/users/{uid_a}/sync_docs/goal:g1", to_fields(dict(valid_sync, version=2)), tok_a)
        assert st == 200, f"Expected 200 for version=2 upgrade, got {st}: {resp}"
        st, _ = http_req("PATCH", f"{base_docs}/users/{uid_a}/sync_docs/goal:g1", to_fields(dict(valid_sync, version=1)), tok_a)
        assert st == 403, f"Expected 403 for version downgrade 2->1, got {st}"

        # 12. Sync document malformed entityType / unauthenticated -> 403
        st, _ = http_req("PATCH", f"{base_docs}/users/{uid_a}/sync_docs/bad:1", to_fields(dict(valid_sync, entityKey="bad:1", entityType="unknown_table")), tok_a)
        assert st == 403, f"Expected 403 for unknown entityType, got {st}"
        st, _ = http_req("GET", f"{base_docs}/users/{uid_a}/sync_docs/goal:g1")
        assert st == 403, f"Expected 403 for unauth sync read, got {st}"

        # 13. Arbitrary collection deny -> 403
        st, _ = http_req("GET", f"{base_docs}/users/{uid_a}/secrets/s1", token=tok_a)
        assert st == 403, f"Expected 403 for unknown subcollection read, got {st}"

        # 14. Owner delete backup -> 200, cross-user delete -> 403
        st, _ = http_req("DELETE", f"{base_docs}/users/{uid_a}/backups/bkp_0001", token=tok_b)
        assert st == 403, f"Expected 403 for cross-user backup delete, got {st}"
        st, _ = http_req("DELETE", f"{base_docs}/users/{uid_a}/backups/bkp_0001", token=tok_a)
        assert st == 200, f"Expected 200 for owner backup delete, got {st}"

        # 15. Entitlement read isolation: owner allowed (404 when absent), cross-user & unauth denied (403)
        st, _ = http_req("GET", f"{base_docs}/users/{uid_a}/entitlement/status")
        assert st == 403, f"Expected 403 for unauth entitlement read, got {st}"
        st, _ = http_req("GET", f"{base_docs}/users/{uid_a}/entitlement/status", token=tok_b)
        assert st == 403, f"Expected 403 for cross-user entitlement read, got {st}"
        st, _ = http_req("GET", f"{base_docs}/users/{uid_a}/entitlement/status", token=tok_a)
        assert st in (200, 404), f"Expected 200/404 for owner entitlement read, got {st}"

        # 16. Entitlement client write/create/delete protection (allow write: if false) -> 403 even for owner & cross-user
        entitlement_payload = {"active": True, "tier": "full_unlock", "grantedAtMs": 1700000000000}
        st, _ = http_req("PATCH", f"{base_docs}/users/{uid_a}/entitlement/status", to_fields(entitlement_payload), tok_a)
        assert st == 403, f"Expected 403 for owner entitlement write, got {st}"
        st, _ = http_req("POST", f"{base_docs}/users/{uid_a}/entitlement?documentId=status", to_fields(entitlement_payload), tok_a)
        assert st == 403, f"Expected 403 for owner entitlement create, got {st}"
        st, _ = http_req("PATCH", f"{base_docs}/users/{uid_a}/entitlement/custom", to_fields(entitlement_payload), tok_a)
        assert st == 403, f"Expected 403 for owner arbitrary entitlement doc write, got {st}"
        st, _ = http_req("PATCH", f"{base_docs}/users/{uid_a}/entitlement/status", to_fields(entitlement_payload), tok_b)
        assert st == 403, f"Expected 403 for cross-user entitlement write, got {st}"
        st, _ = http_req("DELETE", f"{base_docs}/users/{uid_a}/entitlement/status", token=tok_a)
        assert st == 403, f"Expected 403 for owner entitlement delete, got {st}"

        print("ALL FIRESTORE SECURITY RULES CHECKS PASSED (16/16 assertions).")
    finally:
        proc.send_signal(signal.SIGTERM)
        try:
            proc.wait(timeout=5)
        except subprocess.TimeoutExpired:
            proc.kill()


if __name__ == "__main__":
    main()
