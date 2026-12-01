"""Verify current rendered-client evidence and retain bounded scrubbed diagnostics."""
from pathlib import Path
import argparse
import hashlib
import json
import math
import os
import re
import struct

from compatibility import scrub

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "addon/build/client-test-world"
EVIDENCE = CLIENT / "client-evidence"
LEGACY = {"bone_barrage", "shortcut", "gaster_blaster", "lightning_mantle", "arc_lightning", "spirit_arsenal", "kinetic_release"}
CATALOG=json.loads((ROOT / "addon/src/main/resources/data/huntersgates/powers/catalog.json").read_text(encoding="utf-8"))
CATALOG_SHA=hashlib.sha256((ROOT / "addon/src/main/resources/data/huntersgates/powers/catalog.json").read_bytes()).hexdigest()
GALLERY={a["id"]:a for a in CATALOG["abilities"] if a["id"] not in LEGACY}
BEAMS={key for key,a in GALLERY.items() if any(s["type"]=="beam" for s in a["operators"])}
REQUIRED = LEGACY | {"gaster_beam","reconnected","phase_wall_passage"} | {"family_"+key for key in GALLERY} | {"firing_"+key for key in BEAMS}


def collect(client=CLIENT, evidence=EVIDENCE):
    """Copy just recent log tails and crash text, never worlds/accounts/options."""
    evidence.mkdir(parents=True, exist_ok=True)
    sources = [client / "logs/latest.log"]
    sources += sorted((client / "crash-reports").glob("crash-*.txt"))[-3:]
    for source in sources:
        if not source.is_file():
            continue
        with source.open("rb") as stream:
            stream.seek(max(0, source.stat().st_size - 256 * 1024))
            text = stream.read(256 * 1024).decode("utf-8", errors="replace")
        text = scrub(text)
        text = re.sub(r"(?i)((?:--)?(?:access[_-]?token|refresh[_-]?token)(?:[\s,=:]+))[^\s,]+", r"\1[REDACTED]", text)
        text = text.replace("\r\n", "\n").replace("\r", "\n")
        (evidence / ("diagnostic-" + source.name + ".txt")).write_text(text, encoding="utf-8", newline="\n")


def verify(evidence=EVIDENCE, expected=None):
    expected = expected if expected is not None else os.environ.get("GITHUB_SHA", "local")
    result = json.loads((evidence / "result.json").read_text(encoding="utf-8"))
    if result.get("schema") != 1 or result.get("status") != "passed" or result.get("source_commit") != expected:
        raise ValueError("Rendered client did not pass for the current source commit.")
    if result.get("catalog_sha256")!=CATALOG_SHA:
        raise ValueError("Rendered client tested different kit definitions.")
    if result.get("observed_render_types") != [0, 1, 2, 3, 4] or result.get("world_frames", 0) < 20:
        raise ValueError("Missing actual world-frame evidence for the native and family construct models.")
    screenshots = result.get("screenshots", {})
    if not REQUIRED.issubset(screenshots):
        raise ValueError("Client evidence is missing an ability, beam, or reconnect screenshot.")
    if set(result.get("family_native_casts",[]))!=set(GALLERY):
        raise ValueError("Every family ability must cast through the native skill interface.")
    audit=result.get("family_render_audit",{})
    for key,a in GALLERY.items():
        gameplay=result.get("family_gameplay",{}).get(key,{})
        if not gameplay.get("mana_after",0)<gameplay.get("mana_before",0) or gameplay.get("evolution_eligible") is not True:
            raise ValueError("Native gallery ability had no accepted gameplay effect: "+key)
        if not audit.get(key) or any(not value.startswith(a["family"]+":") for value in audit[key]):
            raise ValueError("Missing the actual production renderer for "+key)
        if key in BEAMS and a["family"]+":beam_firing" not in audit[key] and a["family"]!="sans":
            raise ValueError("Family beam never rendered its firing stage: "+key)
        expected_models={s["entity"] for s in a["operators"] if s["type"]=="summon"}
        if not expected_models.issubset(result.get("family_native_models",{}).get(key,[])):
            raise ValueError("Missing rendered native summon model: "+key)
        scales=[s["scale"] for s in a["operators"] if s["type"]=="transformation" and "scale" in s]
        if scales:
            actual=screenshots["family_"+key].get("client_actor_scale",0)
            baseline=gameplay.get("base_scale",0)
            if not math.isfinite(actual) or baseline<=0 or abs(actual-baseline*scales[0])>.01:
                raise ValueError("Missing synchronized client transformation scale: "+key)
    for name in REQUIRED:
        entry = screenshots[name]
        if entry.get("filename") != name + ".png":
            raise ValueError("Unexpected screenshot path in client evidence.")
        data = (evidence / entry["filename"]).read_bytes()
        if not (1000 <= len(data) <= 4_000_000) or data[:8] != b"\x89PNG\r\n\x1a\n":
            raise ValueError("Missing or invalid client screenshot.")
        if hashlib.sha256(data).hexdigest() != entry.get("sha256"):
            raise ValueError("Client screenshot does not match its recorded hash.")
        width, height = struct.unpack(">II", data[16:24])
        if (width, height) != (entry.get("width"), entry.get("height")) or width < 640 or height < 360 or entry.get("sampled_colors", 0) <= 32:
            raise ValueError("Blank or inconsistent framebuffer capture.")
    required_checks = {
        "unawakened command rejects assignment", "native skills synchronize before System unlock",
        "combat off cannot cast", "survival cast consumes native mana",
        "cooldown repeat does not spend twice", "insufficient mana cannot create a cast",
        "second skill page synchronized", "shortcut moves to supported ground",
        "mantle buffs actual player attributes", "arc damages native-valid target",
        "family change clears mantle", "real damage event credits guard energy",
        "kinetic release damages target and spends charge",
        "family and native progress survive actual reconnect", "clean singleplayer shutdown",
        "phase native movement crosses solid wall", "phase restores native collision and gravity", "phase client collision restores",
    }
    if not required_checks.issubset(result.get("checks", [])):
        raise ValueError("Rendered client evidence is missing a required behavior check.")
    if result.get("compatibility_mods") != {"epicfight": True, "wom": True}:
        raise ValueError("Compatibility evidence requires Epic Fight and Weapons of Miracles loaded together.")
    beam=result.get("observed_beam_geometry", {})
    direction=beam.get("direction", [])
    if (not 0 < beam.get("length", 0) <= 64 or len(direction) != 3
            or any(type(v) not in (int, float) or not math.isfinite(v) for v in direction)
            or abs(sum(v*v for v in direction)-1) > .001):
        raise ValueError("Missing bounded synchronized beam geometry.")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--collect-only", action="store_true")
    args = parser.parse_args()
    collect()
    if not args.collect_only:
        result = verify()
        print(f"Rendered client passed {len(result['checks'])} steps; {len(GALLERY)+len(LEGACY)} abilities and every firing beam have current frame evidence.")


if __name__ == "__main__":
    main()
