from pathlib import Path
import shutil
import json
def retain_weapon_funds(source, destination):
    limits = {"scan_bytes": 128 * 1024 * 1024, "line_bytes": 32768,
              "retained_bytes": 256 * 1024, "retained_lines": 64}
    report = {"source": str(source), "source_present": source.is_file(),
              "limits": limits, "source_bytes": 0, "scanned_bytes": 0,
              "matched_lines": 0, "retained_lines": 0, "retained_bytes": 0,
              "oversized_matches_dropped": 0, "capacity_matches_dropped": 0,
              "partial_line_dropped": False, "scan_limit_reached": False}
    if not source.is_file():
        return report
    report["source_bytes"] = source.stat().st_size
    retained = []
    with source.open("rb") as stream:
        while report["scanned_bytes"] < min(report["source_bytes"], limits["scan_bytes"]):
            size = min(limits["line_bytes"] + 1, limits["scan_bytes"] - report["scanned_bytes"])
            line = stream.readline(size)
            if not line:
                break
            report["scanned_bytes"] += len(line)
            matched = b"HG_NATIVE_WEAPON_FUNDS " in line or b"HG_NATIVE_WEAPON_FUNDS_UNAVAILABLE " in line
            oversized = len(line) > limits["line_bytes"]
            complete = line.endswith(b"\n") or report["scanned_bytes"] >= report["source_bytes"]
            while not complete and report["scanned_bytes"] < limits["scan_bytes"]:
                size = min(limits["line_bytes"] + 1, limits["scan_bytes"] - report["scanned_bytes"])
                rest = stream.readline(size)
                if not rest:
                    complete = True
                    break
                oversized = True
                report["scanned_bytes"] += len(rest)
                complete = rest.endswith(b"\n") or report["scanned_bytes"] >= report["source_bytes"]
            if not complete:
                report["partial_line_dropped"] = True
                break
            if not matched:
                continue
            report["matched_lines"] += 1
            if oversized:
                report["oversized_matches_dropped"] += 1
            elif (report["retained_lines"] >= limits["retained_lines"]
                  or report["retained_bytes"] + len(line) > limits["retained_bytes"]):
                report["capacity_matches_dropped"] += 1
            else:
                retained.append(line)
                report["retained_lines"] += 1
                report["retained_bytes"] += len(line)
    report["scan_limit_reached"] = report["scanned_bytes"] < report["source_bytes"]
    if retained:
        destination.write_bytes(b"".join(retained))
    return report

destination = Path('addon/build/modern-native-evidence')
funds_retention = {}
for profile, folder in (('full', 'gametest-world'), ('without-society', 'gametest-without-society')):
    for name in ('terrain-cost.json', 'coarse-survey-cost.json'):
        source = Path('addon/build') / folder / 'road-evidence' / name
        if source.is_file():
            shutil.copyfile(source, destination / (profile + '-' + name))
    funds_retention[profile] = retain_weapon_funds(
        Path('addon/build') / folder / 'logs/latest.log',
        destination / (profile + '-weapon-funds-observations.log'))
(destination / 'weapon-funds-retention.json').write_text(json.dumps({
    'kind': 'bounded_native_weapon_funds_log_retention_v1',
    'scope': 'Observability only; native test, ownership and gold assertions remain authoritative',
    'profiles': funds_retention}, indent=2) + '\n')
