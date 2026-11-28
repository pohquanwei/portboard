"""Inspect PortBoard's internal track in a temporary, uncommitted Play edit."""
import json
import os

import google.auth
from google.auth.transport.requests import AuthorizedSession
from google.oauth2 import service_account

scope = ["https://www.googleapis.com/auth/androidpublisher"]
raw = os.environ.get("PLAY_SERVICE_ACCOUNT_JSON")
if raw:
    credentials = service_account.Credentials.from_service_account_info(json.loads(raw), scopes=scope)
elif os.environ.get("GOOGLE_APPLICATION_CREDENTIALS"):
    credentials, _ = google.auth.default(scopes=scope)
else:
    raise SystemExit("Configure PLAY_SERVICE_ACCOUNT_JSON or GOOGLE_APPLICATION_CREDENTIALS in this runner.")
root = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/xiaoke.portboard/edits"
with AuthorizedSession(credentials) as session:
    edit = session.post(root, json={}, timeout=30)
    edit.raise_for_status()
    url = root + "/" + edit.json()["id"]
    try:
        track = session.get(url + "/tracks/internal", timeout=30)
        track.raise_for_status()
        for release in track.json().get("releases", []):
            print(release.get("status"), release.get("versionCodes", []))
        print("PortBoard internal track accessible.")
    finally:
        session.delete(url, timeout=30).raise_for_status()
