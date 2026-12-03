"""Read-only bounded control-flow metadata for the exact pinned donor callbacks.

This does not execute donor code or reproduce whole method bodies. The trace
contains only branch offsets, return sites and selected native member references.
It is diagnostic evidence, never a runtime pass.
"""
from __future__ import annotations

import json
from pathlib import Path
import re
import subprocess
from audit_phase6_native_resources import verify_pin

ROOT = Path(__file__).resolve().parents[1]
TARGETS = {
    1003429: {
        "net.solocraft.dungeon.DatapackDungeonGateHandler": (
            "lambda$teleportEntrants$3", "lambda$currentPreparedEntrants$5",
            "currentPreparedEntrants", "failEntrants", "prepareEntrant",
            "lambda$prepareEntrant$8", "lambda$currentPreparedEntrants$4",
        ),
        "net.solocraft.procedures.IsInDungeonProcedure": ("execute", "lambda$execute$0"),
        "net.solocraft.util.PlayerEntryGenerationGuard": ("isCurrent",),
    },
    1673957: {
        "net.slrforge.block.entity.ManaPylonTileEntity": ("serverTick", "getItemHandler"),
        "net.slrforge.block.entity.AbstractStationTileEntity": ("getItemHandler", "serverTick", "craftOnce"),
        "net.slrforge.util.ManaNetwork": ("pylons", "available", "capacity", "isNetworkBlock"),
    },
}
HEADER = re.compile(r"^  \S.*?\b([\w$]+)\([^;]*\);$")
INSTRUCTION = re.compile(r"^\s*(\d+):\s+([a-z][a-z0-9_]*)\s*(.*)$")


def summarize(disassembly: str, methods: tuple[str, ...]) -> dict:
    if len(disassembly) > 2_000_000:
        raise ValueError("Oversized callback metadata")
    traces: dict[str, list] = {}
    current = None
    for line in disassembly.splitlines():
        if line.startswith("  ") and not line.startswith("   "):
            found = HEADER.match(line)
            current = found.group(1) if found and found.group(1) in methods else None
            if current:
                traces.setdefault(current, [])
        if current is None:
            continue
        instruction = INSTRUCTION.match(line)
        if not instruction:
            continue
        offset, opcode, operands = instruction.groups()
        row = {"offset": int(offset), "opcode": opcode}
        if opcode.startswith(("if", "goto")):
            target = re.match(r"(-?\d+)\b", operands)
            if not target:
                raise ValueError("Unsupported branch metadata")
            row["target"] = int(target.group(1))
        elif opcode.endswith("return") or opcode == "athrow":
            pass
        elif opcode.startswith("invoke") or opcode in ("getfield", "getstatic", "putfield", "putstatic"):
            ref = re.search(r"// (?:InterfaceMethod|Method|Field) (.{1,768})$", operands)
            if not ref:
                continue
            row["reference"] = ref.group(1)
        else:
            continue
        traces[current].append(row)
        if len(traces[current]) > 2048:
            raise ValueError("Oversized callback trace")
    if set(traces) != set(methods) or any(not rows for rows in traces.values()):
        raise ValueError("Exact pinned callback method metadata unavailable")
    return traces


def main() -> None:
    lock = json.loads((ROOT / "pack.lock.json").read_text(encoding="utf-8"))
    pins = {p["projectID"]: p for p in lock["mods"]}
    result = {"scope": "static_control_flow_only", "runtime_verified": False, "dependencies": []}
    for project, classes in TARGETS.items():
        pin = pins[project]
        path = ROOT / "addon/.runtime-libs" / pin["filename"]
        verify_pin(path, pin)
        item = {"project": project, "sha256": pin["sha256"], "classes": {}}
        for cls, methods in classes.items():
            output = subprocess.run(["javap", "-c", "-p", "-classpath", str(path), cls],
                                    check=True, capture_output=True, text=True, timeout=20).stdout
            item["classes"][cls] = summarize(output, methods)
        result["dependencies"].append(item)
    out = ROOT / "test-results/phase6-preflight/donor-callback-metadata.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print("Pinned callback control-flow metadata collected (not gameplay acceptance).")


if __name__ == "__main__":
    main()
