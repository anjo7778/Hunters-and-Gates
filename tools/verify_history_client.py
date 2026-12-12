"""Require the Phase 3.17-specific connected-client and retained framebuffer proof."""
import hashlib
import json
import os
from pathlib import Path
import struct
from hunter_class_contract import MODEL

EVIDENCE = Path(__file__).resolve().parents[1] / "addon/build/client-test-world/client-evidence"
FRAMES = {
    "history_archive_first": (0, "ALL"),
    "history_archive_second": (1, "ALL"),
    "history_archive_hunters": (0, "HUNTERS"),
    "history_archive_rejoined": (0, "ALL"),
    "history_archive_phone_first": (0, "ALL"),
    "history_archive_phone_rejoined": (0, "ALL"),
}
FLAGS = ("initially_absent", "owner_command", "private_excluded", "native_incident_archived",
         "scout_accept_command", "scout_real_survey", "save_rejoin_verified",
         "defense_accept_command", "defense_player_attributed_damage", "defense_native_loss_confirmed",
         "defense_private_archived_once", "defense_rejoin_verified")
CHECKS = {
    "owner enables history through the real command",
    "native history archives publications and excludes private records",
    "survey the real living escaped monster",
    "actual native incident offers eligible defense objective",
    "accept defense through the real command",
    "defeat the original escapee with player attributed damage",
    "native casualty and private defense receipt are committed once",
    "open public history through authenticated News widget",
    "second page retains frozen public prefix",
    "filtered page uses same public prefix",
    "calling News page receives its acknowledged action reply",
    "history publications and private objective survive actual world reopen",
    "rejoined client receives retained public archive",
    "open World History from actual phone first",
    "phone receives authoritative archive first",
    "close archive to original phone first",
    "open World History from actual phone rejoined",
    "phone receives authoritative archive rejoined",
    "close archive to original phone rejoined",
}


def verify(evidence=EVIDENCE, expected=None):
    expected = expected if expected is not None else os.environ.get("GITHUB_SHA", "local")
    result = json.loads((evidence / "result.json").read_text(encoding="utf-8"))
    schema = result.get("schema") if type(result) is dict else None
    # Retained pre-class reports have no model field. Schema 2 requires the
    # current model and full scope; the main reader still selects its schema
    # from the checked-in catalogue.
    known_schema = type(schema) is int and (
        schema == 1 and "character_system" not in result
        or schema == 2 and result.get("character_system") == MODEL and result.get("verification_scope") == "full")
    if (not known_schema or result.get("status") != "passed" or result.get("source_commit") != expected
            or result.get("verification_scope", "full") != "full"):
        raise ValueError("History evidence is not from the current successful rendered client.")
    history = result.get("world_history", {})
    if any(history.get(key) is not True for key in FLAGS) or history.get("publications_archived") != 18:
        raise ValueError("Missing owner opt-in, native publication, real scout, native defense, privacy or rejoin proof.")
    if not CHECKS.issubset(result.get("checks", [])):
        raise ValueError("Missing actual history gameplay or connected UI checks.")
    frames = result.get("screenshots", {})
    for name, (page, group) in FRAMES.items():
        frame = frames.get(name, {})
        if (frame.get("screen") != "huntersgates_history" or frame.get("status") != "READY"
                or frame.get("construct_kind") != -2 or frame.get("page") != page
                or frame.get("filter") != group or frame.get("rows") != 8
                or type(frame.get("total")) is not int or not 18 <= frame["total"] <= 32768
                or type(frame.get("ceiling")) is not int or not frame["total"] <= frame["ceiling"] <= 32768
                or frame.get("filename") != name + ".png"):
            raise ValueError("Incorrect authoritative archive view: " + name)
        data = (evidence / frame["filename"]).read_bytes()
        if (not 1000 <= len(data) <= 4_000_000 or data[:8] != b"\x89PNG\r\n\x1a\n"
                or hashlib.sha256(data).hexdigest() != frame.get("sha256")):
            raise ValueError("Invalid or altered history framebuffer: " + name)
        width, height = struct.unpack(">II", data[16:24])
        if width < 640 or height < 360 or (width, height) != (frame.get("width"), frame.get("height")):
            raise ValueError("Invalid archive frame dimensions: " + name)
        colors, cells, rows, columns = (frame.get(key) for key in ("sampled_colors", "dashboard_contrast_cells",
                                                                  "dashboard_contrast_rows", "dashboard_contrast_columns"))
        if (any(type(v) is not int for v in (colors, cells, rows, columns)) or colors < 5
                or not 6 <= cells <= 48 or not 2 <= rows <= 6 or not 2 <= columns <= 8
                or cells > rows * columns or cells < max(rows, columns)):
            raise ValueError("Missing spatial archive framebuffer contrast: " + name)
    first, second, filtered, rejoined, phone_first, phone_rejoined = (frames[name] for name in FRAMES)
    if (first["total"] != first["ceiling"] or first["total"] != second["total"]
            or first["ceiling"] != second["ceiling"] or first["ceiling"] != filtered["ceiling"]
            or rejoined["total"] < first["total"] or phone_first["total"] < first["total"]
            or phone_rejoined["total"] < phone_first["total"]):
        raise ValueError("Archive paging changed its prefix or lost public records on reopen.")
    return history


if __name__ == "__main__":
    verify()
    print("Phase 3.17 connected-client history, scout, native defense and save/rejoin verification passed.")
