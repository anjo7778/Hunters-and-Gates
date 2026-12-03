"""Branch-only review of exact pinned native classes; never starts Minecraft."""
from pathlib import Path
import hashlib
import json
import os
import re
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]
ADDON = ROOT / "addon"
OUT = ADDON / "build" / "phase6-rail-review"
INIT = ADDON / "build" / "phase6-rail-review.init.gradle"
CP = OUT / "classpath.txt"

def sha256(path):
    return hashlib.file_digest(path.open("rb"), "sha256").hexdigest()

def selected_methods(source, names):
    lines = source.splitlines()
    starts = [i for i, line in enumerate(lines)
              if re.match(r"  (public|protected|private).*\(", line)]
    starts.append(len(lines))
    result = []
    for begin, end in zip(starts, starts[1:]):
        if any(re.search(r"\b" + re.escape(name) + r"\(", lines[begin]) for name in names):
            result.extend(lines[begin:end])
    return "\n".join(result)

if "--prepare" in sys.argv:
    OUT.mkdir(parents=True, exist_ok=True)
    INIT.write_text("""gradle.projectsEvaluated {
    rootProject.tasks.register('phase6RailClasspath') {
        doLast {
            rootProject.file('build/phase6-rail-review/classpath.txt').text =
                rootProject.sourceSets.clientTest.compileClasspath.asPath
        }
    }
}
""")
    print("HG_RAIL_REVIEW_PREPARED: source inspection and compilation only")
elif "--inspect" in sys.argv:
    assert CP.is_file(), "Compilation classpath receipt missing"
    cp = CP.read_text()
    entries = [Path(p) for p in cp.split(os.pathsep) if Path(p).is_file()]
    lock = json.loads((ADDON / "dependencies.lock.json").read_text())
    mtr = next(m for m in lock["mods"] if m["projectID"] == 266707)
    native = ADDON / ".runtime-libs" / mtr["filename"]
    assert native.stat().st_size == mtr["size"] and sha256(native) == mtr["sha256"]
    targets = {
        "net.minecraft.world.entity.player.Player": ["maybeBackOffFromEdge", "isStayingOnGroundSurface", "isAboveGround"],
        "net.minecraft.client.player.LocalPlayer": ["isStayingOnGroundSurface", "isShiftKeyDown"],
        "net.minecraft.client.player.KeyboardInput": ["tick"],
        "net.minecraft.client.ToggleKeyMapping": ["setDown"],
        "org.mtr.client.VehicleRidingMovement": ["tick", "startRiding", "isRiding"],
    }
    manifest = {"source": os.environ.get("GITHUB_SHA"), "scope": "No Minecraft JVM or simulation", "classes": []}
    for cls, names in targets.items():
        member = cls.replace(".", "/") + ".class"
        owners = []
        for path in entries:
            if not zipfile.is_zipfile(path):
                continue
            with zipfile.ZipFile(path) as archive:
                if member in archive.namelist():
                    owners.append(path)
        assert owners, f"Missing pinned native class: {cls}"
        path = owners[0]
        output = subprocess.check_output(["javap", "-p", "-c", "-classpath", cp, cls], text=True)
        full = OUT / (cls.replace(".", "_") + ".txt")
        full.write_text(output)
        focused = selected_methods(output, names)
        assert focused and len(focused) < 100_000, f"Unbounded/missing method review: {cls}"
        row = {"class": cls, "jar": path.name, "jar_sha256": sha256(path),
               "bytecode_sha256": hashlib.sha256(output.encode()).hexdigest(),
               "methods": names}
        manifest["classes"].append(row)
        print("HG_RAIL_NATIVE_CLASS " + json.dumps(row, sort_keys=True))
        print("HG_RAIL_NATIVE_METHODS_BEGIN " + cls)
        print(focused)
        print("HG_RAIL_NATIVE_METHODS_END " + cls)
    (OUT / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n")
else:
    raise SystemExit("Select --prepare or --inspect")
