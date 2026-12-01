# Equipment visual delivery candidate

## Exact scope

Six independently selectable resource packs, 56 non-overlapping resource
addresses. The previous four-pack and managed nine-pack indices are left
unchanged. The combined candidate index describes exact resources, hashes,
dependencies, order and opt-in status, not installation or release approval.

| Pack | Resources |
| --- | ---: |
| HG-Equipment-Pilot.zip | 21 |
| HG-Equipment-Glow-Pilot.zip | 6 |
| HG-Weapon-Glow-Pilot.zip | 9 |
| HG-EpicFight-Weapon-Trails.zip | 6 |
| HG-WoM-Weapon-Trails-Pilot.zip | 8 |
| HG-WoM-Signature-Trails-Pilot.zip | 6 |

Base equipment includes the actual iron, diamond and netherite gear.
The armor glow pack additionally needs the matching addon build with
the native and Epic Fight skinned armor bridge. It is not sufficient
to copy that ZIP into a profile with an older addon.

The WoM packs retain seven reviewed native item skins; the four native
attack capture cases are netherite greataxe, Satsujin, Moonless and
Antitheus. Their animation-specific special effects are out of scope.

## Verification

Parents are the corrected animated equipment shader source 80e1c529
and native WoM source 6522d718 (successful run 46706732360).
The latter's original pack generators and reviewed donor pins are
retained. The six-pack acceptance is stricter than separate passing
runs: keep all four core equipment packs and both WoM packs selected
during the actual four WoM attack captures, require at least four
local animated armor base and glow layers at each capture, restore
the two WoM packs to their exact prior state, then restore the rest
of the equipment effects and original armor/hand stacks. Require all
56 resource addresses, native renderer selection and animated particle
receipts, screenshot hashes, and exact opt-out restoration.

Dedicated shader verification tests the unchanged Iris/Sodium pins,
Iris-off, Complementary and Photon under the previously documented
isolated SH Skylight-off profile. Full native regression is separate.
The verification workflow exposes an integrity-indexed six-pack
candidate artifact; it is not a durable release or a modification of
the installed modpack.

## Test Studio handoff

Do not activate this candidate from archive evidence alone. Require
the exact-source combined baseline and shader matrix results first.
The existing managed nine-pack delivery and main gameplay branch
remain unchanged. When approval is available, stage the candidate
addon and optional ZIPs in a disposable Test Studio instance, preserve
the exact current pack selection and original addon, and test both
activation and rollback. Physical input, shader bloom preferences,
human visual quality and every WoM special attack are not established
by these automation checks.

## Photon restoration fixture correction

Run 46709692075 passed Iris-off and Complementary. Photon completed
all 19 captures and native resource restoration, including each WoM
attack and animated armor, but failed the final broad image restoration
threshold (20,725 changed, 5,785 reverted). Inspection of the actual
artifact 15522957482 showed that cloud/sky lighting changed between
captures, while the three equipped models restored. Re-evaluating the
three fixed armor interior regions produced 999/938, 1719/1536 and
2052/1903 changed/reverted samples respectively. The comparator now
measures those fixed fixture regions and requires each material to
independently meet the existing thresholds. Retain exact resource
hashes, native render observations and every other pixel/attack test.
The corrected source must rerun; no retroactive green result.
