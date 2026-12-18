#!/usr/bin/env python3
"""Upload a signed Android App Bundle (.aab) to Google Play Console via androidpublisher v3.

Requires a Google Cloud Service Account JSON key with Play Console access
('Release to testing tracks' / 'Release apps to production') saved at:
  ~/.playconsole/clubpoker_play.json   (or pass --key / PLAY_SERVICE_ACCOUNT_JSON)
"""
from __future__ import annotations

import argparse
import base64
import json
import os
import subprocess
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request

PACKAGE_NAME = "com.shekhardokania.clubpoker"
DEFAULT_KEY_PATH = os.path.expanduser("~/.playconsole/clubpoker_play.json")
SCOPE = "https://www.googleapis.com/auth/androidpublisher"


def b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def get_access_token(sa: dict) -> str:
    now = int(time.time())
    header = b64url(json.dumps({"alg": "RS256", "typ": "JWT"}).encode())
    claim = b64url(
        json.dumps(
            {
                "iss": sa["client_email"],
                "scope": SCOPE,
                "aud": sa.get("token_uri", "https://oauth2.googleapis.com/token"),
                "iat": now,
                "exp": now + 3600,
            }
        ).encode()
    )
    signing_input = f"{header}.{claim}".encode("ascii")
    with tempfile.NamedTemporaryFile("w", delete=False) as kf:
        kf.write(sa["private_key"])
        key_file = kf.name
    try:
        sig = subprocess.check_output(
            ["openssl", "dgst", "-sha256", "-sign", key_file],
            input=signing_input,
        )
    finally:
        os.unlink(key_file)

    jwt_assertion = f"{header}.{claim}.{b64url(sig)}"
    body = urllib.parse.urlencode(
        {
            "grant_type": "urn:ietf:params:oauth:grant-type:jwt-bearer",
            "assertion": jwt_assertion,
        }
    ).encode()
    req = urllib.request.Request(
        sa.get("token_uri", "https://oauth2.googleapis.com/token"),
        data=body,
        headers={"Content-Type": "application/x-www-form-urlencoded"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.loads(resp.read())["access_token"]


def api_json(method: str, url: str, token: str, body: dict | None = None) -> dict:
    data = json.dumps(body).encode() if body is not None else None
    headers = {"Authorization": f"Bearer {token}", "Content-Type": "application/json"}
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=60) as resp:
            raw = resp.read()
            return json.loads(raw) if raw else {}
    except urllib.error.HTTPError as e:
        raise RuntimeError(f"Play API {method} {url} failed ({e.code}): {e.read().decode(errors='replace')}")


def upload_bundle(url: str, token: str, aab_path: str) -> dict:
    with open(aab_path, "rb") as f:
        data = f.read()
    headers = {
        "Authorization": f"Bearer {token}",
        "Content-Type": "application/octet-stream",
        "Content-Length": str(len(data)),
    }
    req = urllib.request.Request(url, data=data, headers=headers, method="POST")
    try:
        with urllib.request.urlopen(req, timeout=300) as resp:
            return json.loads(resp.read())
    except urllib.error.HTTPError as e:
        raise RuntimeError(f"Bundle upload failed ({e.code}): {e.read().decode(errors='replace')}")


def main():
    parser = argparse.ArgumentParser(description="Upload an .aab to Google Play Console.")
    parser.add_argument("aab", help="Path to signed .aab file")
    parser.add_argument("--package", default=PACKAGE_NAME, help="Android applicationId")
    parser.add_argument("--track", default="alpha", help="Play track: alpha (Closed Testing), internal, beta, production")
    parser.add_argument("--status", default="completed", help="Release status: completed or draft")
    parser.add_argument("--key", default=os.environ.get("PLAY_SERVICE_ACCOUNT_JSON", DEFAULT_KEY_PATH))
    args = parser.parse_args()

    if not os.path.exists(args.aab):
        raise SystemExit(f"AAB not found: {args.aab}")
    if not os.path.exists(args.key):
        raise SystemExit(
            f"Service account JSON not found at {args.key}.\n"
            "Create a GCP service account with Play Android Developer API enabled, "
            "invite it in Play Console -> Users and permissions, and save its JSON key there."
        )

    with open(args.key, "r", encoding="utf-8") as f:
        sa = json.load(f)

    token = get_access_token(sa)
    base = f"https://androidpublisher.googleapis.com/androidpublisher/v3/applications/{args.package}"
    upload_base = f"https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/{args.package}"

    edit = api_json("POST", f"{base}/edits", token, {})
    edit_id = edit["id"]
    print(f"Created Play edit {edit_id} for {args.package}")

    bundle = upload_bundle(f"{upload_base}/edits/{edit_id}/bundles?uploadType=media", token, args.aab)
    version_code = bundle["versionCode"]
    print(f"Uploaded AAB -> versionCode={version_code}")

    api_json(
        "PUT",
        f"{base}/edits/{edit_id}/tracks/{args.track}",
        token,
        {
            "track": args.track,
            "releases": [{"versionCodes": [str(version_code)], "status": args.status}],
        },
    )
    print(f"Assigned versionCode={version_code} to track={args.track} (status={args.status})")

    api_json("POST", f"{base}/edits/{edit_id}:commit", token, {})
    print(f"Committed Play edit {edit_id} successfully!")


if __name__ == "__main__":
    main()
