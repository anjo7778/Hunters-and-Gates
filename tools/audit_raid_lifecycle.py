"""Focused, bounded symbol evidence for native raid actor and exit contracts."""
from __future__ import annotations

from pathlib import Path
import re
import subprocess
import zipfile

# Exact simple class names already identified by the pinned content audit.
REQUIRED = {
    "DatapackDungeonGateHandler", "DungeonExpansionCompatibility", "GateEntryManager",
    "GateWorldRuntime", "IndependentHunterWorldRuntime", "ProceduralGateRunSavedData",
    "DungeonInstanceSavedData", "DungeonInstanceSavedData$Instance",
    "ProceduralGateRunSavedData$ExitDecision", "ProceduralGateRunSavedData$ReturnRequest",
    # Actual downstream call edges confirmed by the successful focused audit.
    "DungeonRuntimeGenerator", "DungeonRuntimeGenerator$GenerationResult",
    "DungeonEncounterRuntime", "DungeonArrival", "PlayerEntryGenerationGuard",
    "ProceduralDungeonCompletionHandler",
}
LIFECYCLE = re.compile(r"enter|entry|exit|return|leave|participant|entrant|teleport|spawn|cleanup|clear|complete|finish|resolve|raid|instance|transfer|remove|admit|record|generat|restore|arrive|begin|validat|prune|choose|run|binding|start|cancel|reset", re.I)
DECLARATION = re.compile(r"^  \S.*\([^;]*\).*;\s*$")
REFERENCE = re.compile(r"// (?:Method|InterfaceMethod|Field) (\S+)$")
MAX_METHODS = 160
MAX_EDGES_PER_METHOD = 160


def select_classes(paths: dict[int, Path]) -> dict[int, list[str]]:
    """Refuse missing or ambiguous identities instead of guessing an upstream package."""
    found = {name: [] for name in REQUIRED}
    for project, path in sorted(paths.items()):
        with zipfile.ZipFile(path) as jar:
            for entry in jar.namelist():
                if not entry.endswith(".class") or entry.startswith("META-INF/"):
                    continue
                name = entry[:-6].replace("/", ".")
                simple = name.rsplit(".", 1)[-1]
                if simple in found:
                    found[simple].append((project, name))
    bad = sorted(name for name, matches in found.items() if len(matches) != 1)
    if bad:
        raise ValueError("Missing or ambiguous pinned lifecycle classes: " + ", ".join(bad))
    result = {project: [] for project in paths}
    for matches in found.values():
        project, name = matches[0]
        result[project].append(name)
    return {project: sorted(names) for project, names in sorted(result.items())}


def lifecycle_symbols(output: str) -> list[str]:
    """Capture declarations, descriptors and symbol edges; no instructions or literals.

    Each selected method has its own budget: an early entry method cannot consume
    a later return, cleanup or settlement method's reference allowance.
    """
    result: list[str] = []
    active = False
    seen: set[str] = set()
    methods = 0
    omitted_methods = 0
    omitted_edges = 0

    def flush() -> None:
        nonlocal omitted_edges
        if omitted_edges:
            result.append(f"[omitted {omitted_edges} additional method symbol edges]")
        omitted_edges = 0

    for line in output.splitlines():
        if line.startswith("  ") and not line.startswith("   ") and line.strip().endswith(";"):
            flush()
            active = False
            seen.clear()
            if not DECLARATION.fullmatch(line):
                continue
            declaration = line.strip()
            # Inspect the method name, not a class name in a return/parameter type.
            name = declaration.split("(", 1)[0].rsplit(" ", 1)[-1].rsplit(".", 1)[-1]
            if not LIFECYCLE.search(name):
                continue
            if methods >= MAX_METHODS:
                omitted_methods += 1
                continue
            methods += 1
            active = True
            result.append("method: " + declaration)
        elif active and line.strip().startswith("descriptor:"):
            result.append(line.strip())
        elif active:
            match = REFERENCE.search(line.strip())
            if match and match[1] not in seen:
                seen.add(match[1])
                if len(seen) <= MAX_EDGES_PER_METHOD:
                    result.append("ref: " + match[1])
                else:
                    omitted_edges += 1
    flush()
    if omitted_methods:
        result.append(f"[omitted {omitted_methods} additional lifecycle methods]")
    if not methods:
        result.append("[no lifecycle method declarations matched]")
    return result


def audit_lifecycle(paths: dict[int, Path], classpath: str) -> list[str]:
    selected = select_classes(paths)
    report = ["\n## Focused actor/exit lifecycle inventory",
              "Descriptors and symbolic references only. This is not evidence of valid NPC admission, permission, or runtime settlement."]
    for project, names in selected.items():
        for name in names:
            output = subprocess.run(["javap", "-classpath", classpath, "-p", "-s", "-c", name],
                                    check=True, capture_output=True, text=True, timeout=30).stdout
            report.append(f"\n### {paths[project].name}: {name}")
            report.extend(lifecycle_symbols(output))
    return report
