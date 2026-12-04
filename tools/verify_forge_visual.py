"""Verify the explicitly isolated forge diagnostic; never certify the full client gate."""
from pathlib import Path
import argparse
import hashlib
import json
import struct

from verify_client_smoke import FORGE_FRAMES, ROOT, verify_forge_visual


def verify(directory: Path, expected_commit: str) -> dict:
    result = json.loads((directory / "result.json").read_text(encoding="utf-8"))
    if (result.get("status") != "passed" or result.get("source_commit") != expected_commit
            or result.get("diagnostic_scope") != "forge_visual_only"):
        raise ValueError("Missing successful current-source isolated forge diagnostic.")
    frames = result.get("screenshots", {})
    verify_forge_visual(result, frames)
    for name in FORGE_FRAMES:
        frame = frames[name]
        path = directory / (name + ".png")
        data = path.read_bytes()
        if (frame.get("filename") != path.name or len(data) < 2000
                or not data.startswith(b"\x89PNG\r\n\x1a\n") or data[12:16] != b"IHDR"
                or hashlib.sha256(data).hexdigest() != frame.get("sha256")):
            raise ValueError("Missing original forge framebuffer bytes: " + name)
        width, height = struct.unpack(">II", data[16:24])
        if width < 640 or height < 360 or width > 8192 or height > 8192:
            raise ValueError("Invalid forge framebuffer dimensions: " + name)
    return {"scope": "forge_visual_only", "frames": len(FORGE_FRAMES),
            "source_commit": expected_commit, "strike": result["phase7_forge_visual"]["completed_strike_uuid"]}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, default=ROOT / "addon/build/forge-client-test-world/client-evidence")
    parser.add_argument("--commit", required=True)
    args = parser.parse_args()
    print(json.dumps(verify(args.evidence, args.commit), sort_keys=True))
