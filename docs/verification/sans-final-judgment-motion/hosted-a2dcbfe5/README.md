# Final Judgment: complete hosted client evidence on A2

The actual full baseline client passed on source **`a2dcbfe57025a5c52b9469aef58b3a371ed273ec`** with **5,578 checks, 650 screenshots, 26,033 rendered frames and 25,756 world frames**. Independent replay of the full client verifier and both Sans validators accepted the downloaded report and original image bytes. The unchanged four-root Authority requirements and their ten mandatory frames passed together with ten additional mobile-victim frames.

| Provenance | Value |
| --- | --- |
| Workflow | [47244141766](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47244141766) |
| Actual client job | [144742989918](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47244141766/job/144742989918) |
| Full client artifact | [15794333339](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47244141766/artifacts/15794333339) |
| Full archive SHA-256 | `f123bd7cb64860cc1f311f74312a23ba4501a409422a386d051c67ffaa735b4f` |
| Retained original report | [result.json.gz](result.json.gz) |
| Actual client job log | [client-job.log.gz](client-job.log.gz) |
| Acceptance and visual-review scope | [acceptance.json](acceptance.json) |
| Artifact and retained-file provenance | [artifact-manifest.json](artifact-manifest.json) |

The report and log are compressed originals. The twenty PNGs below retain their original bytes. This directory is a targeted Sans evidence subset of the full 650-screenshot artifact.

## Native movement observed

| Case | Ordinary source history | Movement, landing and retirement |
| --- | --- | --- |
| Clear space | 242 consecutive samples, ages 0–241 | Opening rise 2.4 blocks; first resisted LEFT travel 4.8 blocks; native bone damage at age 49; ordinary landing at age 22; natural source retirement at age 241 |
| Static ceiling | 31 consecutive samples, ages 0–30 | Roof-limited rise 1.029926757812504 blocks; ordinary landing at age 19; cancellation after landing at age 30 |

Each fresh owner completes a real native qualification/claim transaction and pays once: 4,125 mana with a 2,400-tick opening cooldown. Both receipts retain payment and cooldown, return native claim count 0 → 1 → 0 without changing capacity, release native control, restore AI/gravity, retire fall credit, remove all owned actors on server/client, restore terrain, and preserve the observer's state and view. Prior qualification prerequisites and removal of voluntary walking goals are disclosed fixture inputs.

The motion frames record both ordinary server positions and actual client body draws after `SkinnedMesh.draw`, with exact source/victim identities and fixed camera matrices. Native damage supplies the victim's hurt reaction. Shared resistance remains authoritative; six full-strength throws are not required or promised.

## Original Authority frames

These are the ten mandatory captures from `verify_client_smoke.SANS_AUTHORITY_CAPTURES`; all four original paid roots remain required.

| Root | Original PNG |
| --- | --- |
| Absolute Dominion | [Active](probe_sans_absolute_dominion_earned_active.png) |
| Final Judgment | [Left command](probe_sans_final_judgment_earned_command_left.png) |
| Final Judgment | [Bones](probe_sans_final_judgment_earned_bones.png) |
| Final Judgment | [Right command](probe_sans_final_judgment_earned_command_right.png) |
| Final Judgment | [Up command](probe_sans_final_judgment_earned_command_up.png) |
| Final Judgment | [Down command](probe_sans_final_judgment_earned_command_down.png) |
| Final Judgment | [Firing](probe_sans_final_judgment_earned_firing.png) |
| Infinite Corridor | [Apertures](probe_sans_infinite_corridor_earned_apertures.png) |
| Gaster Armageddon | [Warning](probe_sans_gaster_armageddon_earned_warning.png) |
| Gaster Armageddon | [Firing](probe_sans_gaster_armageddon_earned_firing.png) |

## Actual mobile-victim frames

| Case | Original PNG |
| --- | --- |
| Clear space | [Grounded](probe_sans_final_judgment_mobile_clear_grounded.png) |
| Clear space | [Lift](probe_sans_final_judgment_mobile_clear_lift.png) |
| Clear space | [Landed](probe_sans_final_judgment_mobile_clear_landed.png) |
| Clear space | [First LEFT](probe_sans_final_judgment_mobile_clear_left.png) |
| Clear space | [Native impact](probe_sans_final_judgment_mobile_clear_impact.png) |
| Clear space | [Source cleanup](probe_sans_final_judgment_mobile_clear_cleanup.png) |
| Static ceiling | [Grounded](probe_sans_final_judgment_mobile_ceiling_grounded.png) |
| Static ceiling | [Lift](probe_sans_final_judgment_mobile_ceiling_lift.png) |
| Static ceiling | [Landed](probe_sans_final_judgment_mobile_ceiling_landed.png) |
| Static ceiling | [Source cleanup](probe_sans_final_judgment_mobile_ceiling_cleanup.png) |

An assistant inspected all ten mobile PNGs. They visibly show supported bodies, actual rise and lateral displacement, the native hurt pose, ceiling clearance and grounded cleanup. The remaining bottom/right native HUD does not obscure the bodies or the collision surfaces. **`human_visual_acceptance: not_claimed`**.

The clear cleanup image retains a red outline and sparse red flecks with unidentified effect ownership. Do not interpret acceptance as removal of every visible effect. The cleanup images show a released, living victim after source retirement; complete actor removal and terrain restoration are recorded afterward in the final receipts.

## Replay the evidence

These commands validate recorded evidence; they do not launch Minecraft or repeat the gameplay. Run them from a repository checkout containing the A2 verifier sources. The separate proof-documentation branch preserves those tested source files.

### Complete client acceptance: original full artifact required

Download artifact `15794333339`, compare the original ZIP's SHA-256 with the value above, and extract it. Supply the directory containing the original `result.json` and all 650 PNGs:

```sh
sha256sum /path/to/original-client-artifact.zip
PYTHONPATH=tools python3 - /path/to/extracted-client-evidence <<'PY'
import sys
from pathlib import Path
from verify_client_smoke import verify

report = verify(Path(sys.argv[1]), expected="a2dcbfe57025a5c52b9469aef58b3a371ed273ec")
print(f"Full client accepted: {len(report['checks'])} checks, {len(report['screenshots'])} screenshots")
PY
```

The retained twenty-image subset is insufficient for this complete-client replay.

### Targeted Sans acceptance: retained report and twenty PNGs

The following checks both Sans contracts and the hashes/dimensions of their retained images. It does not revalidate the other 630 screenshots or the rest of the complete client suite.

```sh
PYTHONPATH=tools python3 - <<'PY'
import gzip
import hashlib
import json
import struct
from pathlib import Path
from verify_client_smoke import SANS_AUTHORITY_CAPTURES
from sans_authority_evidence import verify_sans_authority
from sans_victim_motion_evidence import CAPTURES, verify_sans_victim_motion

directory = Path("docs/verification/sans-final-judgment-motion/hosted-a2dcbfe5")
with gzip.open(directory / "result.json.gz", "rt", encoding="utf-8") as stream:
    report = json.load(stream)
assert report["source_commit"] == "a2dcbfe57025a5c52b9469aef58b3a371ed273ec"
assert report["status"] == "passed" and report["verification_scope"] == "full"
verify_sans_authority(report)
verify_sans_victim_motion(report)
names = set(SANS_AUTHORITY_CAPTURES) | set(CAPTURES)
assert len(names) == 20
for name in sorted(names):
    entry = report["screenshots"][name]
    data = (directory / entry["filename"]).read_bytes()
    assert hashlib.sha256(data).hexdigest() == entry["sha256"], name
    assert data[:8] == b"\x89PNG\r\n\x1a\n" and data[12:16] == b"IHDR", name
    assert struct.unpack(">II", data[16:24]) == (entry["width"], entry["height"]), name
print("Targeted Sans accepted: both contracts and 20 original PNGs; full-client replay requires the full artifact")
PY
```

## Revision and integration scope

This evidence accepts the exact A2 client source and is retained on the separate `verification/sans-final-judgment-a2dcbfe5` documentation branch. It does not change the feature source or declare an installed release, natural progression playthrough, complete Motion Lab parity, human visual approval, or experimental shader acceptance.

At evidence collection, the other reported push jobs had succeeded while rendered cities was queued. Separate PR merge source `26d0c5e8fadb121aeea079c677bde6375d74b3ba` incorporates the later Authority base `e0115e0efe2bd53c6899655f4cf84148a2888292` and additional changes; it has a different tree from this accepted A2 source, and its failures are under review. Consult the linked [workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47244141766) and [current PR #201](https://github.com/anjo7778/Hunters-and-Gates/pull/201) for current integration and merge status.
