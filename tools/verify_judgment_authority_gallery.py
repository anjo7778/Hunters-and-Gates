"""Verify the focused Judgment Authority gallery; never accept a complete client run."""
import argparse
import hashlib
import json
from pathlib import Path
import re

from judgment_authority_evidence import CAPTURES, verify_judgment_authority
from verify_client_smoke import CATALOG_SHA
from verify_monarch_gallery import _verify_frame_image


SELECTION = ["sans_gaster_constellation"]
RESULT_LIMIT = 8 * 1024 * 1024
PNG_LIMIT = 4_000_000


def _bounded_file(path, limit):
    if not path.is_file() or path.is_symlink() or not 0 < path.stat().st_size <= limit:
        raise ValueError("Focused Judgment Authority evidence is missing, linked or exceeds its bound: " + path.name)
    return path.read_bytes()


def verify(evidence: Path, expected: str):
    if not isinstance(expected, str) or re.fullmatch(r"[0-9a-f]{40}", expected) is None:
        raise ValueError("Focused Judgment Authority verification requires the exact source commit SHA.")
    raw = _bounded_file(evidence / "result.json", RESULT_LIMIT)
    result = json.loads(raw)
    if (type(result) is not dict or type(result.get("schema")) is not int or result["schema"] != 1
            or result.get("status") != "focused_passed" or result.get("verification_scope") != "focused_gallery"
            or result.get("source_commit") != expected or result.get("catalog_sha256") != CATALOG_SHA
            or result.get("gallery_selection") != SELECTION or result.get("error") is not None):
        raise ValueError("Focused Judgment Authority evidence must match its exact selection, source, catalog and successful scope.")

    summary = verify_judgment_authority(result)
    images = {}
    for name in CAPTURES:
        frame = result["screenshots"][name]
        image = evidence / (name + ".png")
        _bounded_file(image, PNG_LIMIT)
        # Keep the same actual PNG hash, dimensions and nonblank-frame checks
        # used by the existing focused Monarch gallery verifier.
        _verify_frame_image(evidence, name, frame)
        images[image.name] = {"sha256": frame["sha256"], "bytes": image.stat().st_size,
                              "width": frame["width"], "height": frame["height"]}
    return {"schema": 1, "status": "pass", "scope": "focused_judgment_authority_gallery",
            "source_commit": expected, "catalog_sha256": CATALOG_SHA, "gallery_selection": SELECTION,
            **summary, "verified_pngs": len(images), "images": images,
            "source_receipt_sha256": hashlib.sha256(raw).hexdigest(),
            "complete_client_acceptance": False, "human_visual_acceptance": False}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, required=True)
    parser.add_argument("--source", required=True)
    parser.add_argument("--output", type=Path, help="Directory for the focused verification result.json.")
    args = parser.parse_args()
    result = json.dumps(verify(args.evidence, args.source), indent=2) + "\n"
    if args.output is not None:
        if args.output.resolve() == args.evidence.resolve():
            raise ValueError("Verification output must preserve the original rendered result.json.")
        args.output.mkdir(parents=True, exist_ok=True)
        (args.output / "result.json").write_text(result, encoding="utf-8")
    print(result, end="")


if __name__ == "__main__":
    main()
