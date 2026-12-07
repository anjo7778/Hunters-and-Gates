# Mod compatibility continuation — remaining qualification blocked

The current qualification source is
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

## Current qualification results — 8e30328b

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
[current checkpoint](verification/slr-gameplay-8e30328b.json) records passed,
failed and unexecuted scopes separately.

### Current rendered baseline attempts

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

The optional fixture invokes the registered native SLR Aura key, observes the
provider's on/off visibility and palette in third person, and checks that the
vessel and native progression remain unchanged. It grants no vessel and writes
no upstream aura state. This is native input/visibility coverage, not proof of
every mesh or particle. A reviewed safe native route for custom Monarch aura
registration remains unavailable.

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

The workflow now includes the independent Auras native comparison, uses the
original native-only Auras verifier, and stages HunterLife providers/policy
only for the applicable profiles. Its YAML, all 20 shell blocks, and the three
profile argument/verifier selections were validated locally. This workflow and
documentation follow-up does not relabel any runtime receipt from `8e30328b`.

Complete the pending rows in the current-source table, retain every original
gate and failure, and then add the final source-bound evidence index. There is
no current combined acceptance receipt. Historical component results and
incomplete renderer receipts cannot fill pending rows. The concrete next step
is to publish this isolated branch and run the complete prepared workflow after
explicit publication authorization; no hosted result has been claimed.

The positive relationship and Architect cases use disclosed prepared fixtures.
The player rescue fixture temporarily enables native single-player bleeding;
the custody case separately witnesses shipped parity behavior before selecting
the documented low-health gate and high downed health. Original values are
restored. These cases do not claim earned unlocks or changed production
defaults. Native contacts navigation allows an empty book, and codec round
trips do not prove nonempty relationship persistence across a saved
server-process restart. Custom Monarch palettes remain unsupported. Publication,
managed-pack activation and save migration are separate actions.

The original failed HunterLife and provider-isolation runs remain distinct
evidence. The revive-only diagnostic passed; broader providers/crime diagnostics
failed their candidate stages. The MCA-only diagnostic failed its baseline, so
it did not execute a valid MCA-only comparison.

Publication was blocked by automatic approval review because explicit permission
to publish repository content to GitHub had not been established. The branch is
local; no pull request was created. Main, the managed/active pack, Test Studio,
Dev006 and user saves were not changed.
