# Mod compatibility implementation and qualification

## Source-bound qualification checkpoints

The current review and complete-matrix result are tracked on
[PR 260](https://github.com/anjo7778/Hunters-and-Gates/pull/260). Every runtime
receipt retains the actual commit that ran it; a later packaging, documentation
or fixture change does not rewrite that source identity.

The native contributed-claim correction is now runtime verified. At
`8fa2ba28965050e853576e16cc58cff5cb3f5394` (tree
`717711b13c831ea4a1b5a03a249f699af8892fb0`), all three complete native
baseline/candidate comparisons passed their original gates. Each of the six
addon invocations contains **1,031 passing records / 1,022 distinct identities**,
and each of the six original Wukong invocations passed **5/5**. The complete JVM
suite passed **1,063 tests**, with no failures, errors or skips. The
[native source receipt](verification/slr-native-8fa2ba28.json) identifies the
original artifacts and exact evidence. Endurance completed its original ninety
combat seconds and three real waves after actual chunk readiness preparation;
Earth passed its unchanged target-hit assertions with diagnostics only.

Both original focused Monarch profiles and both System routes passed at
`8fa2ba28`. They also passed again at packaging source
`fc9333a8560594d2522bcd8008a7941ce0ef2992` (tree
`73e8d764ac80d39ac1bf42aa09058bc1f41eb991`) in
[run 47848579939](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47848579939).
Each Monarch profile completed **78 checks / four captures**, including actual
saved-world reopening, preserved native claim and UUID, silent AUTO configuration
refresh and complete fixture restoration. Each System profile completed
**76 checks / four captures**, including actual save/rejoin. The unchanged
strict verifiers passed in CI and independently against the original artifacts.
These are focused scopes, not complete rendered acceptance or earned progression.

The packaging follow-up changes only the archive validator, its controls and
CI. Production and runtime-test files are byte-identical between `8fa2ba28` and
`fc9333a8`. The build exposed four optional mixin configurations absent from the
release validator's closed inventory. The correction admits only those exact
reviewed definitions, native-provider conditions and owned classes. **38 archive
controls** cover valid content and rejection of missing classes, altered hooks,
wrong conditions, duplicate JSON keys and unknown paths. The workflow now runs
**156 Python controls** and retains the inspected production JAR, bundled Wukong
runtime/source companion, exact source and SHA-256 receipt. This does not publish
a release or activate a pack.

Full rendered qualification exposed two additional test-fixture problems at
`8fa2ba28`: an equipment cleanup reused the cosmetic fixture's already-cleared
saved camera, and the sole real Soul Levitation draw could occur during the
capture's original three-frame camera-settling period. The corrected fixture uses
independent equipment state and waits for the original camera readiness before
sending native input. It retains the original pixel thresholds, native action,
effect lifetime, source-draw requirements and full verifiers. Those corrections
require their own complete-matrix result, linked from PR 260; the earlier focused
and native passes do not stand in for it.

### Additional observations at fc9333a8

The later packaging-source run kept the successful focused gates and complete
HunterLife/combined native comparisons, but the Auras native candidate exposed
one buried-annex fixture stall among 1,031 records. Five original tickets were
entity-ready while only four became entity-ticking, so the unchanged fixture
never admitted its real boss-death sequence. The follow-up prepares the existing
ticket footprint's FULL prerequisites and records per-chunk readiness; it does
not replace the boss fights, extend the original 30,000-tick deadline or weaken
the entity-ticking gate.

The combined full rendered profile separately failed the original Eye
`combat_only_on` cumulative-opacity window. Its first sample had an actual native
layer call but no cue, despite an observed steady-enabled wire; 27 of 3,594
sampled frames had no submitted eye geometry. The receipt does not establish
whether the corresponding native cache entry was accepted, invalidated or stale.
The follow-up adds bounded passive cache/clock/owner observations. It preserves
the complete continuous window and opacity threshold; a correct-frame wait is
not substituted for diagnosing an observed native-state loss. The other three
full rendered profiles encountered the same equipment camera cleanup exception
addressed above. These failed outcomes remain attached to `fc9333a8`.

### Native dimension startup diagnosis at 071986f3

At `071986f3448902b56cd16ebc60ca4b9e2b2a0e76`, the complete Auras native
comparison passed, but the HunterLife candidate again timed out in the buried
annex. The new observations establish that every original ticket remained
forced and entity-loaded with all 25 radius-two chunks FULL. The non-ticking
chunk `(1501, 1500)` already had its saved forced flag before fixture acquisition.
Missing chunk generation and removal of that saved flag therefore do not explain
this failure. The original 30,000-tick deadline rejected it before any boss kill.

The temporary native dimension used the actual `ServerLevel` constructor and
load event, but omitted the subsequent forced-ticket restoration normally done
by `MinecraftServer.prepareLevels`. The constructor creates fresh ticket
trackers; `setChunkForced(true)` does not restore a live ticket when the saved
flag is already true. The follow-up mirrors native startup on the newly created
disposable-level path: read existing `ForcedChunksSavedData`, restore its saved
keys with `updateChunkForced`, then invoke NeoForge's persistent-owner ticket
restoration. It does not create or toggle saved flags. The existing-level path,
fixture ownership and cleanup, chunk-readiness predicate, deadline, actual boss
deaths and return assertions remain unchanged. Fresh qualification must establish
the corrected startup behavior; the original failed receipt is preserved.

The same `071986f3` source passed the complete HunterLife rendered and Wukong
verifiers with 5,970 root checks / 657 captures and 216 Wukong checks / 29 captures.
The gallery camera/HUD/quality and physical backdrop restored exactly; the real
short Levitation source frame was captured. Passive Eye getters worked without
errors: all 18 observed receives were accepted, no snapshot was removed, and all
15 captured scenario records had no missing-cue span. Five observed game-time
decreases left cached ages positive. This supports those rendered fixes without
proving the cause of the earlier combined Eye failure or overall matrix acceptance.

## Original hosted compatibility run — dda87f8b

The original hosted compatibility run has completed at
`dda87f8b52c15f5410ed842a95d3b958f1af840d` on
[PR 260](https://github.com/anjo7778/Hunters-and-Gates/pull/260).
[Run 47743921875](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47743921875)
finished with **five successful jobs and six failed jobs**. Compatibility was
**not fully accepted at this source**: the completed passes below belong to this exact source,
and the remaining failures require new qualification. The
[exact workflow](https://github.com/anjo7778/Hunters-and-Gates/blob/dda87f8b52c15f5410ed842a95d3b958f1af840d/.github/workflows/slr-gameplay-compatibility.yml)
and [machine-readable original-run receipt](verification/slr-gameplay-dda87f8b.json)
identify all 11 job scopes, their results, and the original artifact SHA-256
hashes. Historical results below retain their original source identities.

| Original job scope | Result at `dda87f8b` | Evidence and remaining limit |
| --- | --- | --- |
| [Native — HunterLife](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47743921875/job/146381265922) | **Pass** | Same-source baseline and candidate each contain 1,029 native records, with five original Wukong tests each. Original Wukong and strict native coverage/archive/policy verifiers passed. |
| [Native — Auras](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47743921875/job/146381265949) | **Fail in baseline** | Endurance stopped at 41/90 combat seconds and 2/3 waves. The candidate invocation and final strict verifier did not run. |
| [Native — both](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47743921875/job/146381265957) | **Fail in baseline** | The Earth grounded-field target-strike assertion failed. The candidate invocation and final strict verifier did not run. |
| [Complete rendered — baseline](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47743921875/job/146381265652) | **Pass** | 5,687 checks and 653 captures; original complete rendered and Wukong verifiers passed. |
| [Complete rendered — HunterLife](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47743921875/job/146381265939) | **Pass** | 5,727 checks and 657 captures; original complete rendered and Wukong verifiers passed. |
| [Complete rendered — Auras](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47743921875/job/146381265912) | **Fail** | 5,501 completed checks and 616 captures. The late cosmetic FX image contained seven warm samples against the unchanged requirement of more than eight. |
| [Complete rendered — both](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47743921875/job/146381266162) | **Fail** | 2,729 completed checks and 281 captures. The actual eight-of-eight firing frame for `sans_blaster_barrage` timed out. |
| [Focused System routing — pinned](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47743921875/job/146381266012) | **Pass** | 76 checks and four captures, including the native System key and an actual saved-world rejoin. |
| [Focused System routing — prefer-SLS](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47743921875/job/146381266023) | **Pass** | 76 checks and four captures under the alternate provider preference, including actual save/rejoin. |
| [Focused Monarch Aura — Auras](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47743921875/job/146381266019) | **Fail after rejoin** | 58 completed checks and three captures. The original unchanged native progression/claim-ledger/registered-identity assertion failed after an actual saved-world rejoin. |
| [Focused Monarch Aura — both](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47743921875/job/146381266040) | **Fail after rejoin** | The same strict rejoin assertion failed after 58 completed checks and three captures. Neither focused profile has a passing final receipt. |

The original Auras native job also completed **1,063 JVM tests**, with no
failures, errors or skips across 248 XML reports. This is a successful step
inside that job, not a twelfth job or a replacement for runtime acceptance. The
1,029-record native suites contain 1,020 distinct test names; record totals
include original repeated invocations and are not a claim of 1,029 unique tests.
The native Auras and combined failures occurred in their baseline invocations,
so they do not establish a regression caused by either candidate graph.

The Wukong companion receipts inside the failed Auras and combined rendered
archives each report 216 checks and 29 captures. Their original CI Wukong
verifier steps were skipped after the full rendered verifier failed. A separate
read-only audit ran the exact-source original Wukong verifier against untouched
copies of those hosted artifacts; both passed, covering four stances, 21
original combos, 29 distinct captures and native Focus 4.0. These companion
successes remain valid in that limited native staff scope. They do not change
the failed full rendered results or grant Sans provider admission.

The focused System passes establish native-key routing to exactly one SLS
`StatusWindow`, prepared Architect authority, preserved native progression,
reopening and actual save/rejoin. They do not establish earned unlock
progression, complete rendered acceptance or approval to activate a profile.

### Findings from the original failures

The original late FX comparison shows all 17 fixture quads submitted, while an
unidentified cyan foreground particle covers 11 sample points that were warm
in the same-source baseline capture. Rain is visible in the Auras image. The
historical particle's owner remains unknown; a visual resemblance to a status
effect is not an identification of native Aura state. These observations
support a test-scene isolation experiment while preserving the original
sampling region and `goldPixels > 8` requirement.

The combined barrage's whole-lifetime render audit contains firing groups of
one through seven nodes, but no eight-node firing group. The same-source
baseline and Auras runs captured an actual eight-of-eight frame at native age
38. The original eight-node formation has a two-tick simultaneous overlap at
ages 38–39, equivalent to 100 ms at ordinary 20 TPS. The original receipt cannot
distinguish a missing synchronized client snapshot from a render scheduling
stall. Its native durations, clock, physics and same-frame eight-node assertion
remain required.

Both focused Monarch runs completed the actual native Soul Warden claim and
pre-save blue-to-red-to-blue captures. Those receipts include native submitted
flame vertices, original smoke draws with positive measured opacity and an
active RED-to-AUTO configuration refresh without an explicit resync, new key
input or config reload event. Both then failed the original unchanged-state
check after real save/rejoin. The original `dda87f8b` receipts contain no
expected/actual field snapshots, so they cannot identify which part of the
progression/whole-ledger/registered-object conjunction changed. Static review
of the exact native SLR bytecode identified a possible contributed-claim loss
in legacy-only login reconciliation; confirmation from a later diagnostic
source must remain attributed to that separate source.

### Initial follow-up diagnosis and qualification boundary

The subsequent test-fixture and diagnostic changes were **not qualified by
this original run**. They include exact-restoration camera and physical-shelter isolation for
the cosmetic FX fixture, bounded server/client/render phase observations for
short beam captures, an **experimental** temporary 60 FPS cap with original-cap
restoration, native Endurance readiness preparation, Earth diagnostics and
expected/actual Monarch rejoin-state diagnostics. The frame cap is an
experiment, not a proven cure. Original pixel thresholds, geometry, materials,
required nodes, native gameplay clocks, physics, combat durations, state
preservation assertions and strict verifiers remain the acceptance gates.

A separate diagnostic at
`07f5b02b012edff6cfadb7d7343f41c374ffaa14`,
[run 47842274493](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47842274493),
confirmed in both profiles that the real saved-world rejoin removed the Soul
Warden claim-ledger entry while the compared progression fields and canonical
registered object identity remained unchanged. Both diagnostic jobs still
failed the original strict assertion; this is a cause diagnosis, not acceptance.
That confirmation belongs to `07f5b02b`, not the original `dda87f8b` receipt.

The reviewed production guard for an already owned canonical contributed
Vessel claim was implemented after this original run, with two additional
native regression cases. Its later native and focused qualification is recorded
in the source-bound checkpoints above. It preserves an existing canonical native claim
at the legacy reconciliation boundary; it does not grant or recreate one.
The guard and other follow-up source need their own exact-source runtime
receipts; no pass from `dda87f8b` transfers to them. Completion still requires
the full native baseline/candidate Auras and combined profiles, both failing
full rendered profiles, and both focused Monarch profiles through successful
actual rejoin.

Soul Warden remains the only contributed Monarch registered in this
compatibility source. The four mappings for `huntersgates:plague`,
`huntersgates:iron_body`, `huntersgates:creation` and `huntersgates:void` remain
dormant until their separate owner implementation registers and awards them.
The focused fixture uses disclosed synthetic prerequisites and does not prove
earned progression. Its pre-save configuration transition does not qualify
identity-change, death or respawn refresh behavior. The original native glow
renderer's shared scoreboard team still limits independently colored
multiplayer outlines. See the
[Aura bridge contract and qualification limits](AURAS_MONARCH_BRIDGE.md).

## Historical qualification checkpoint — 8e30328b

The recorded qualification source is
`8e30328b2ccbe29530409148aaac80bf4f4e8ab0`. It adds targeted city/food population
preservation, native HunterLife handset access, duty arbitration and canonical
companion/rescue handoff. The complete baseline and HunterLife native gates
pass. Local native Auras and rendered baseline attempts ended with exit 137
while the host OOM counter increased. Independent Auras and combined native
qualification, every complete rendered profile, and fresh focused System runs
remain pending on a runner with stable capacity. This is an
isolated development candidate; combined acceptance and pack activation are
not approved. Documentation updates do not change the source of a runtime
receipt.

The new targeted MCA policy preserves ordinary conversion; see
[the population adapter](MCA_OWNED_POPULATION_BRIDGE.md). Native gameplay and the
actual contacts UI are described in [the HunterLife adapter](HUNTERLIFE_GAMEPLAY_BRIDGE.md).

### Recorded qualification results — 8e30328b

| Check | Recorded result | Scope |
| --- | --- | --- |
| JVM suite | 1,055 passed; zero failures, errors or skips | Compiled implementation and existing unit suite |
| Offline Python controls | 98 passed | Preparation and evidence-verifier controls |
| Targeted native diagnostic | 10/10 passed | Eight HunterLife lifecycle/action cases and two population cases; diagnostic coverage only |
| Complete native baseline | 1,029/1,029 and Wukong 5/5 passed; original gates passed | All original 1,016 root cases plus 13 compatibility cases; optional-provider absence paths remain exercised |
| Complete native HunterLife, targeted MCA policy | 1,029/1,029 and Wukong 5/5 passed; strict gates passed | Exact provider graph, same-source case comparison, family evidence, resolved policy and named native gameplay cases |
| Complete native Auras | Incomplete; process exited 137 | Independent comparison remains required; the original verifier rejected missing terminal evidence |
| Complete native combined profile | Pending | Exact Auras/HunterLife graph, targeted policy and original Wukong gate |
| Complete rendered baseline | Incomplete; both attempts exited 137 | Original root and Wukong rendered gates are both required |
| Complete rendered Auras | Pending | Original full rendering, exact provider proof, native aura input/visibility and Wukong |
| Complete rendered HunterLife | Pending | Original full rendering, policy/provider witnesses, native contacts frames and Wukong |
| Complete rendered combined profile | Pending | All preceding applicable rendered requirements together |
| Focused System, pinned presentation | Pending on this source | Native key, original status render, save/rejoin and fixture restoration |
| Focused System, prefer-SLS presentation | Pending on this source | The same focused gate with the isolated alternative presentation setting |

The 13 compatibility cases comprise three revive-reader component cases, eight
HunterLife action/lifecycle cases and two MCA population cases. The successful
targeted diagnostic does not replace either full native run. Likewise, native
acceptance does not establish rendered acceptance. The machine-readable
[source checkpoint](verification/slr-gameplay-8e30328b.json) records passed,
failed and unexecuted scopes separately.

### Recorded rendered baseline attempts — 8e30328b

| Attempt | Observed outcome | Completed checks / captures at the recorded observation |
| --- | --- | ---: |
| 2 GiB | Process exited 137; full rendered acceptance failed | 1,683 / 159 |
| 1,536 MiB with GC logging | Process exited 137 during restoration of the original resource selection; full rendered acceptance failed | 5,655 / 649 |

Each attempt's host-visible OOM counter increased by one. That is a correlated
host observation, not a recorded kernel attribution to this Minecraft process
or a particular mod. Both original failed attempts and verifier rejections are
preserved. The second receipt's current step is named `original resource reload
completed`, but that label denotes the beginning of a wait. Its last completed
check is `disable city packs and restore original selection`; the restoration
reload and subsequent verification did not complete. Wukong did not run after
either root process termination.

The 1,536 MiB run's late GC log records repeated evacuation failures and full
collections retaining 1,131 MiB and 1,004 MiB. A 1 GiB retry would not provide
adequate space for those observed live heaps. The observed process-tree peak
was 4,214,356 KiB; Java heap alone does not describe total process memory.
Bounded review found no missing framebuffer close or overlapping test-queued
resource reload in the inspected harness. That does not identify every provider
allocation or establish the absence of a memory problem.

The independent native Auras attempt also ended with exit 137 after 83.136
seconds, with a process-tree peak of 1,936,800 KiB and another host OOM-counter
increase. It produced no complete native qualification report and did not run
Wukong. Further heavy retries on this shared host were stopped. No gameplay,
capture, physics or acceptance requirement was reduced to obtain a pass.

## Implemented behavior

### Native System routing

`NativeSlsPanelRouting` delegates an original SLR `SystemPanelScreen` opening to
the exact supported native SLS handler before Dungeon Expansion can replace the
screen. SLS still owns eligibility, cancellation, pending requests and native
window behavior. Ordinary players retain their original equipped-abilities
screen, and an explicit Dungeon Expansion screen retains its own route.

The focused probe uses the actual `key.sololeveling.open_panel` input. It checks
native status rendering before and after a disclosed Architect authority
fixture, closing and reopening the window, an actual save/rejoin with the same
player identity, and restoration of the original fixture state. It does not
claim an earned Architect-unlock playthrough or visual-design approval.

### Native Auras boundary

The original optional fixture invokes the registered native SLR Aura key, observes the
provider's on/off visibility and palette in third person, and checks that the
vessel and native progression remain unchanged. It grants no vessel and writes
no upstream aura state. This is native input/visibility coverage, not proof of
every mesh or particle. The continuation adds the exact-pinned native palette
bridge and a separate focused claim/render harness described in the current
completion checkpoint. It uses existing native presets without registering
additional palettes or replacing the native Vessel owner.

### Targeted MCA population preservation

The current isolated `preserve-owned-population` policy sets
`launchIntoDestiny=false` and retains `overwriteOriginalVillagers=true` under
MCA's native version-2 schema. The exact-archive adapter exempts only canonical
HG city and food-business villager bodies backed by their existing saved
owners. Arbitrary or stale tags do not reserve a body. Ordinary villagers still
enter MCA's original conversion queue, and explicit MCA conversion commands
remain unchanged.

Native observation verifies the resolved settings and installed transformation;
the two population cases exercise actual protected bodies and ordinary MCA
conversion. Existing tournament effect rejection and canonical civilian-body
assertions remain intact. The earlier false/false `preserve-hg-owners` policy
disabled conversion throughout its isolated runtime and retains only its
historical qualification. Neither policy has been adopted for the active pack.
See [the policy boundary](HUNTERLIFE_MCA_POLICY.md).

### HunterLife handset, duties and lifecycle

A bound HG handset can open HunterLife's own lock, home and contacts screens
through its real request payload. Native device checks, contacts, affinity,
gifts and help actions retain their existing owners. Native companion command,
goal, squad and help-arrival paths respect current operational state and funded
HG work; they do not cancel paid duties or create a second actor or payment.

Canonical retirement/reconstruction transfers full native companion data
through HunterLife's existing memory. A bounded rescue handoff preserves the
verified original physical UUID and native absolute lifecycle clocks while a
rescue/recovery state is pending. Native admission and death-ledger checks
remain authoritative; failed admission retains the original pending memory,
and terminal death cannot reconstruct it. Normal physical unload remains owned
by entity NBT. See [the implementation and fixture limits](HUNTERLIFE_GAMEPLAY_BRIDGE.md).

### MCA Crime / PlayerRevive read bridge

The optional bridge corrects MCA Crime's downed-state query for the exact
reviewed MCA Crime 0.7.9 and PlayerRevive 2.1.3 archives. It checks for an existing
native bleeding attachment before calling the real native reader, so querying
an untouched player does not create state. It preserves MCA Crime's outer
configuration gate and original diagnostic probe, and writes no health,
bleeding, revival, restraint or custody state.

Three added native component cases cover archive rejection, untouched/absent
provider behavior, and actual native false/true/false bleeding transitions plus
the real restraint consumer at high health. See [the bridge scope](MCA_CRIME_REVIVE_BRIDGE.md).

## Historical verified results — db79c563 and c6c7fab8

The earlier complete native runs used clean source
`db79c563cfb0588522029668bd04794a07f0bcba`. The focused System runs used
`c6c7fab8a235471c70765a1f269168916f7bedd4`; the relevant System implementation,
probe and verifier are unchanged at `db79c563`. Those focused receipts remain
attributed to their actual source.

| Check | Result | Scope |
| --- | --- | --- |
| JVM suite | 1,055 passed; zero failures, errors or skips | Compiled implementation and existing unit suite |
| Offline compatibility controls | 75 passed: 31 SLR and 44 HunterLife | Preparation and evidence-verifier controls |
| Native baseline | 1,019/1,019 passed | All original 1,016 cases plus the three new revive component cases |
| HunterLife with explicit MCA policy | 1,019/1,019 passed | Same-source original coverage with all ten exact provider archives loaded |
| Native Wukong companion | 5/5 passed in the baseline and successful HunterLife invocation | Original isolated companion suite and runtime/source archive gate |
| Focused System, pinned presentation | 76 checks and four original PNGs; verifier passed | Native input, authority fixture, render, save/rejoin and restoration |
| Focused System, prefer-SLS presentation | 76 checks and four original PNGs; verifier passed | Same focused scope under the alternate presentation setting |

The historical strict HunterLife verifier passed the native XML comparison, family evidence,
loaded-provider identities, preparation/config snapshots and one native policy
observation. The ten previously failing tournament/civilian cases pass under
that false/false policy. This does not qualify the original default MCA
configuration, the new targeted policy, or a newer source commit.

The first HunterLife attempt exhausted an explicit 1,536 MiB Java heap during
native chunk serialization and was preserved as incomplete. The unchanged
source completed at 3 GiB. The first failing allocation was an ordinary bounded
chunk-section buffer; that stack does not identify a donor defect or prove the
absence of a broader retention issue. No test thresholds were changed.

### Historical failed rendered attempts — db79c563

| Profile and heap | Observed outcome | Completed checks / captures before stop |
| --- | --- | ---: |
| Baseline, 3 GiB | Process exited 137; receipt remained `running` | 587 / 32 |
| Auras, 3 GiB | Manually interrupted after the baseline failure | 47 / 2 |
| Baseline, 2 GiB | Process exited 137; receipt remained `running` | 3,379 / 364 |
| Auras, 2 GiB | Process exited 137 before checks | 0 / 0 |

The original verifiers rejected the completed failed attempts. These are not
successful rendered runs, and partial captures do not substitute for full
acceptance. The companion rendered tasks did not run after the root failures;
older Wukong files were retained only as stale, unqualified evidence.

The cause of exit 137 is unconfirmed. Independent source review found no
accumulating renderer/window retention or native-state mutation introduced by
the new System probe in ordinary full mode. That narrows the reviewed changes;
it does not diagnose total heap/native memory or unrelated renderers.

Original reports, configuration, logs, captures and failed attempts are retained
in a separately delivered evidence archive. A compact machine-readable record
is [slr-gameplay-db79c563.json](verification/slr-gameplay-db79c563.json).

### Historical baseline diagnostic — 51e4300d

The separate clean-source diagnostic at
`51e4300dfb1ea92739c0e8cd64ea302b1b08764d` ended with a failed root rendered
receipt after 1,616 checks and 150 captures: the second
`weapon_morphing_2` beam capture timed out. The original root verifier rejected
it. Its Wukong verifier passed with 29 original captures, but that component
result did not repair the failed root gate. The observed invocation exited
zero, so process exit alone also did not establish acceptance. The host OOM
counter increased during this diagnostic without an exit-137 failure in the
observed invocation; it does not establish a per-process cause.

## CI and next gates

The current branch-only `slr-gameplay-compatibility.yml` runs separate
Auras, HunterLife and combined native jobs, each with its same-source full baseline.
Its rendered matrix contains baseline, Auras, HunterLife and combined profiles.
Original root and Wukong selectors and verifiers remain required; each
invocation executes its tasks sequentially. Focused pinned/prefer-SLS routing
selects only the root client task. Runtime logs, original captures, resolved
configuration and separate Wukong receipts are retained.

The workflow includes the independent Auras native comparison, uses the
original native-only Auras verifier, and stages HunterLife providers/policy
only for the applicable profiles. The continuation adds the complete JVM suite
and separate focused Monarch Aura jobs for Auras and the combined provider
graph. The focused jobs require new disposable client directories and retain
their native configuration, captures and logs. The updated YAML and all 25
shell blocks pass local syntax checks, and both focused profile argument
selections were checked. The original native, complete rendered and focused
System gates remain required. These local checks do not relabel runtime
receipts from `8e30328b` or qualify the continued source at runtime.

Acceptance requires the native and rendered gates against the final continued
source, every original gate and failure retained, and a source-bound evidence
index. PR 260 links the current complete-matrix run and its exact results.
Historical component results and incomplete renderer receipts cannot fill
pending rows or be relabelled as a later source.

The positive relationship and Architect cases use disclosed prepared fixtures.
The player rescue fixture temporarily enables native single-player bleeding;
the custody case separately witnesses shipped parity behavior before selecting
the documented low-health gate and high downed health. Original values are
restored. These cases do not claim earned unlocks or changed production
defaults. Native contacts navigation allows an empty book, and codec round
trips do not prove nonempty relationship persistence across a saved
server-process restart. Additional custom palette registration is not part of
the native-preset bridge. Managed-pack activation and save migration remain
separate actions.

The original failed HunterLife and provider-isolation runs remain distinct
evidence. The revive-only diagnostic passed; broader providers/crime diagnostics
failed their candidate stages. The MCA-only diagnostic failed its baseline, so
it did not execute a valid MCA-only comparison.

An earlier publication attempt was blocked by automatic approval review because
explicit permission to publish repository content to GitHub had not been
established. That historical block is superseded by the publication recorded
above. Main, the managed/active pack, Test Studio, Dev006 and user saves were
not changed by this compatibility continuation.
