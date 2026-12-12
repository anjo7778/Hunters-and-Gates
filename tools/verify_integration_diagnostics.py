"""Verify the additive real diagnostic UI proof; original full-client gates still apply."""
from pathlib import Path
import argparse
import hashlib
import json
import os
from hunter_class_contract import MODEL
from verify_native_gui_text import verify_diagnostic_pixels

ROOT = Path(__file__).resolve().parents[1]
FRAMES = {
    "integration_diagnostics_wide": ("ALL", 0, False, 1),
    "integration_diagnostics_compact": ("ALL", 0, False, 2),
    "integration_diagnostics_page2": ("ALL", 1, False, 2),
    "integration_diagnostics_transport": ("TRANSPORT", 0, False, 2),
    "integration_diagnostics_saves": ("SAVES", 0, False, 2),
    "integration_diagnostics_controls": ("CONTROLS", 0, False, 2),
    "integration_diagnostics_issues": ("ALL", 0, True, 2),
    "integration_diagnostics_refreshed": ("ALL", 0, False, 2),
    "integration_diagnostics_rejoined": ("ALL", 0, False, 2),
}
CHECKS = (
    "request diagnostics through actual native command",
    "diagnostics receive authenticated owner observations",
    "check native diagnostics are read only and non pausing",
    "show diagnostics at desktop GUI scale",
    "integration_diagnostics_wide native screen captured",
    "show diagnostics at ordinary GUI scale",
    "integration_diagnostics_compact native screen captured",
    "page actual native diagnostic rows",
    "integration_diagnostics_page2 native screen captured",
    "return to first native diagnostic page",
    "select native transport diagnostics",
    "integration_diagnostics_transport native screen captured",
    "select native saved state observations",
    "integration_diagnostics_saves native screen captured",
    "select actual native key conflicts",
    "integration_diagnostics_controls native screen captured",
    "filter actual diagnostic issues",
    "integration_diagnostics_issues native screen captured",
    "refresh diagnostics through production correlated payload",
    "current diagnostic reply replaces retained snapshot",
    "verify real refresh and rejected stale handler identity",
    "integration_diagnostics_refreshed native screen captured",
    "open native key editor from diagnostics without edits",
    "restore diagnostic viewport and original bindings",
    "save and disconnect actual singleplayer session",
    "world fully disconnected",
    "reopen saved test world",
    "saved singleplayer rejoins",
    "request diagnostics through actual rejoined connection",
    "rejoined diagnostics receive current owner observations",
    "show rejoined diagnostics at ordinary GUI scale",
    "integration_diagnostics_rejoined native screen captured",
    "restore rejoined diagnostics view without edits",
)
FLAGS = ("command_opened", "non_pausing", "next_page", "previous_page", "issue_filter",
         "wrong_request_handler_rejected", "payload_refreshed", "native_editor_returned",
         "bindings_unchanged", "first_view_restored", "old_connection_handler_rejected",
         "actual_rejoin", "rejoined_command_opened", "rejoined_view_restored")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def verify_records(result, expected):
    schema = result.get("schema") if type(result) is dict else None
    # Retained pre-class reports have no model field. Schema 2 requires the
    # current model and full scope; the main reader still selects its schema
    # from the checked-in catalogue.
    known_schema = type(schema) is int and (
        schema == 1 and "character_system" not in result
        or schema == 2 and result.get("character_system") == MODEL and result.get("verification_scope") == "full")
    require(known_schema and result.get("status") == "passed"
            and result.get("verification_scope", "full") == "full" and result.get("source_commit") == expected,
            "Diagnostic UI proof must belong to the current successful full-client source")
    checks = result.get("checks", [])
    require(type(checks) is list and all(checks.count(name) == 1 for name in CHECKS),
            "Missing or duplicated real diagnostic UI/rejoin steps")
    positions = [checks.index(name) for name in CHECKS]
    require(positions == sorted(positions), "Diagnostic UI and actual rejoin steps are out of order")
    proof = result.get("integration_diagnostics", {})
    require(type(proof) is dict and all(proof.get(key) is True for key in FLAGS),
            "Missing actual diagnostic command, payload, widget or connection rejection observations")
    require(type(proof.get("mapping_count")) is int and 1 <= proof["mapping_count"] <= 2048
            and type(proof.get("refresh_request")) is int and 1 <= proof["refresh_request"] <= 2**63 - 1,
            "Diagnostic proof lacks bounded actual mappings or a positive correlated request")
    times = [proof.get(key) for key in ("first_tick", "refresh_tick", "rejoin_tick")]
    require(all(type(value) is int and value >= 0 for value in times) and times == sorted(times)
            and times[0] < times[1] < times[2], "Diagnostic refresh/rejoin lacks independent native observations")
    frames = result.get("screenshots", {})
    require(type(frames) is dict, "Missing original diagnostic PNG inventory")
    rendered = []
    hashes = []
    for name, (section, page, issues, scale) in FRAMES.items():
        row = frames.get(name, {})
        require(type(row) is dict and row.get("screen") == "huntersgates_integration_diagnostics"
                and row.get("construct_kind") == -2 and row.get("section") == section
                and type(row.get("page")) is int and row["page"] == page
                and row.get("issues_only") is issues and row.get("gui_scale") == scale
                and row.get("pending") is False and row.get("fits") is True,
                "Incorrect actual native diagnostic screen/page/filter: " + name)
        require(type(row.get("pages")) is int and page < row["pages"] <= 1024
                and type(row.get("observed_rows")) is int and 20 <= row["observed_rows"] <= 225
                and type(row.get("filtered_rows")) is int and 1 <= row["filtered_rows"] <= row["observed_rows"]
                and type(row.get("render_frame")) is int and row["render_frame"] > 0,
                "Unbounded or empty native diagnostic frame: " + name)
        require(row.get("snapshot_tick") == (times[2] if name.endswith("rejoined") else times[1] if name.endswith("refreshed") else times[0]),
                "Diagnostic frame does not retain its actual received snapshot: " + name)
        require(row.get("filename") == name + ".png" and type(row.get("sha256")) is str
                and len(row["sha256"]) == 64 and all(c in "0123456789abcdef" for c in row["sha256"]),
                "Diagnostic frame lacks its original bounded PNG identity")
        rendered.append(row["render_frame"]); hashes.append(row["sha256"])
    require(rendered == sorted(set(rendered)) and len(set(hashes)) == len(FRAMES),
            "Diagnostic views require distinct ordered actual framebuffers")
    return {name: frames[name] for name in FRAMES}


def verify(directory, expected):
    directory = Path(directory)
    result_file = directory / "result.json"
    require(not result_file.is_symlink() and result_file.is_file() and result_file.stat().st_size <= 16 * 1024 * 1024,
            "Missing bounded original full-client receipt")
    frames = verify_records(json.loads(result_file.read_text(encoding="utf-8")), expected)
    metrics = {}
    for name, row in frames.items():
        file = directory / row["filename"]
        require(not file.is_symlink() and file.is_file() and 1000 <= file.stat().st_size <= 4_000_000,
                "Missing original diagnostic framebuffer: " + name)
        data = file.read_bytes()
        require(hashlib.sha256(data).hexdigest() == row["sha256"], "Diagnostic PNG bytes changed: " + name)
        metrics[name] = verify_diagnostic_pixels(data, row)
    return metrics


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, default=ROOT / "addon/build/client-test-world/client-evidence")
    args = parser.parse_args()
    metrics = verify(args.evidence, os.environ.get("GITHUB_SHA", "local"))
    print(json.dumps({"status": "passed", "scope": "additive actual diagnostic UI; original full-client verification remains required",
                      "screens": len(metrics), "text_bands": sum(map(len, metrics.values()))}, indent=2))


if __name__ == "__main__":
    main()
