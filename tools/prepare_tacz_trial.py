"""Fetch the single selected optional test release, not a managed-pack dependency.

The fixed Modrinth version and exact primary filename identify the candidate.
Require publisher SHA-512, SHA-1 and byte size before computing a trial SHA-256.
No downloaded binary is redistributed by this project.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import tempfile
import urllib.parse
import urllib.request

PROJECT = "SzzJttH8"
VERSION = "tJiZL0He"
FILENAME = "tacz-neoforge-1.21.1-1.2.0-hotfix.jar"
METADATA = f"https://api.modrinth.com/v2/version/{VERSION}"
ARTIFACT = f"https://cdn.modrinth.com/data/{PROJECT}/versions/{VERSION}/{FILENAME}"
MAX_BYTES = 128 * 1024 * 1024
# Independently recorded from the successful exact native trial, Dec 2, 2026.
PINNED_SIZE = 68558038
PINNED_SHA512 = "cd14c1a2711164353c400e620459ca82f3f890e641789e79fa3710eea727973b36a09ec7330652fd52cf92664c7bd867e3df49fadb390da052df0c136b658349"
PINNED_SHA1 = "760cfbbd52783213567d4d7b167caafd1654854b"
PINNED_SHA256 = "f07dc9cab8c3baa27bbbb740e38c30512cae38972d5d4792a3c0d21bc82ad601"
USER_AGENT = "HuntersAndGates/isolated-compatibility-trial (github.com/anjo7778/Hunters-and-Gates)"


def selected_file(document):
    if (document.get("id") != VERSION or document.get("project_id") != PROJECT
            or document.get("version_number") != "1.2.0-hotfix"
            or document.get("version_type") != "release"
            or "1.21.1" not in document.get("game_versions", [])
            or "neoforge" not in document.get("loaders", [])):
        raise ValueError("Wrong TaCZ publisher version or platform")
    candidates = [item for item in document.get("files", [])
                  if item.get("filename") == FILENAME and item.get("primary") is True]
    if len(candidates) != 1:
        raise ValueError("Expected exactly the selected primary TaCZ file")
    item = candidates[0]
    hashes = item.get("hashes", {})
    if (item.get("url") != ARTIFACT or type(item.get("size")) is not int
            or not 0 < item["size"] <= MAX_BYTES
            or not isinstance(hashes.get("sha512"), str)
            or not re.fullmatch(r"[0-9a-f]{128}", hashes["sha512"])
            or not isinstance(hashes.get("sha1"), str)
            or not re.fullmatch(r"[0-9a-f]{40}", hashes["sha1"])):
        raise ValueError("Invalid publisher file identity, size, or digest")
    if (item["size"] != PINNED_SIZE or hashes["sha512"] != PINNED_SHA512
            or hashes["sha1"] != PINNED_SHA1):
        raise ValueError("The previously verified immutable TaCZ candidate changed")
    return item


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        raise ValueError("Unexpected redirect in pinned trial download")


def prepare(destination: Path):
    destination.mkdir(parents=True, exist_ok=True)
    opener = urllib.request.build_opener(NoRedirect())
    def request(url):
        return opener.open(urllib.request.Request(url, headers={"User-Agent": USER_AGENT}), timeout=90)
    with request(METADATA) as response:
        document = json.loads(response.read(1024 * 1024 + 1))
    item = selected_file(document)
    checks = {name: hashlib.new(name) for name in ("sha512", "sha1", "sha256")}
    size = 0
    temp = None
    try:
        with tempfile.NamedTemporaryFile(dir=destination, delete=False) as output:
            temp = Path(output.name)
            with request(ARTIFACT) as response:
                while chunk := response.read(65536):
                    size += len(chunk)
                    if size > item["size"]:
                        raise ValueError("TaCZ download exceeds publisher size")
                    for h in checks.values():
                        h.update(chunk)
                    output.write(chunk)
        if (size != item["size"] or checks["sha256"].hexdigest() != PINNED_SHA256
                or any(checks[name].hexdigest() != item["hashes"][name]
                       for name in ("sha512", "sha1"))):
            raise ValueError("TaCZ publisher artifact verification failed")
        artifact = destination / FILENAME
        temp.replace(artifact)
        return {"project": PROJECT, "version": VERSION, "filename": FILENAME,
                "size": size, "sha512": checks["sha512"].hexdigest(),
                "sha1": checks["sha1"].hexdigest(), "sha256": checks["sha256"].hexdigest(),
                "url": ARTIFACT}
    finally:
        if temp is not None:
            temp.unlink(missing_ok=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("destination", type=Path)
    parser.add_argument("--receipt", type=Path, required=True)
    args = parser.parse_args()
    receipt = prepare(args.destination)
    args.receipt.parent.mkdir(parents=True, exist_ok=True)
    args.receipt.write_text(json.dumps(receipt, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(receipt, indent=2))
