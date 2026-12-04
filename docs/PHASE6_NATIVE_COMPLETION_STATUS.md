# Phase 6 native completion candidate

## Qualification checkpoint — 2026-12-03

**Release target: 0.6.0-alpha.2.** This document records the component
qualification assembled before final-source acceptance, publication and pack
activation. Those are separate gates; a passing result below applies only to
its named source. [PR #190](https://github.com/anjo7778/Hunters-and-Gates/pull/190)
tracks the exact combined-source runs and merge decision. Main has now activated
`0.6.0-alpha.1`; this alpha.2 source candidate preserves that active release pin.

### Integration with current main

Main first advanced to `8d43d919c9f83d5b3a85f720662f972ffb258e42`, tree
`c50a84cfc5e4bc3730104c6736010f43488a3c72`, through the completed Sans
combat/progression merge in PR #165. The next candidate preserves both that
history and Phase 6 checkpoint `8886c0e50f217ad7e5ecb8ec52532835d829b5bf`,
tree `645292ddc8bc92c65da64f5e56e74d8aecc25896`. The PR API's earlier base
snapshot was stale: the actual branch ref introduced twenty conflicts, so no
final acceptance workflow ran for `8886c0e5`. It then advanced to
`afc794a1a461afb365ed6c3cde3124da83328d0f`, tree
`2fbffb18aacb056eb1d95c7788e9f0949c0ebff7`, through PR #197. The combined
candidate also retains that three-file native fixture update: tournament and
Colossus preparation completes the existing arena's native FULL dependencies
before timed callbacks, while actual entity-ticking admission, combat and
objective assertions remain required. No client file changed in that update.

The reconciliation retains both native and rendered suites, exact resource
provenance, funded execution boundaries, and all existing workshop and journey
bounds. Dimension changes remain within one client session; the actual saved
rejoin still requires a new connection, integrated server and player. Laboratory
experiments from funded/profile plans are recorded only after their existing
successful payment and commit boundary. The combined powers graph requires
twelve leaves: the original eleven plus the incoming native-staff qualification.
Both workshop workflows remain additional mandatory gates. Focused Python and
static merge reviews do not replace execution against the final combined tree.

The separate alpha.1 publication attempts at `8d43d919` failed. A later
[alpha.1 release from `afc794a1`](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.6.0-alpha.1)
was published on 2026-12-03 at 21:56:26 UTC. Main then advanced to
`c5a29912ba7190cb4eb03986d059df53b72979d3`, tree
`bb162edc02df4445e04131cab0ede4f01f7d3a3c`, through activation PR #198.
That merge changes only `manifest.json` and `pack.lock.json`: the active addon
is 16,887,087 bytes with SHA256
`1064e5b51f9d24802aff22de978d3caead88fbbd330b979e4e3a1012ca19ab02`.
The next Phase 6 candidate retains both files byte-for-byte from that main,
including its unchanged ten third-party pins and six overrides. The source
and all other paths are unchanged by this activation. The earlier alpha.7 pack
checks remain historical alpha.7 evidence. Alpha.2 publication and activation
remain pending until their own exact-source and released-pack checks pass.

Main subsequently advanced through documentation PR #199 to
`d720e76bd64d4cbbfe2e4fda9c7fdd85fd1d8cee`, tree
`7d05caedcfde32e04515f19fdc3d712788eb218e`. Its thirteen changed paths contain
five documentation files, one source-bound Sans verification receipt and seven
original release-source screenshots. No runtime or active-pin bytes change.
The Phase 6 candidate retains that release material and the exact active pin,
with Phase 6 still identified as the pending current task. Those Sans results
do not substitute for this candidate's acceptance.

The initial combined trial used head
`2978b98cfd25ae67502e6a6187fcdcc910671f3a`. Its executed merge
`f9182fa891d68eddec50366dff4e50169483ae5e` has the identical tree
`8d513c2ae5ea43ff0ee097f210125e3af34fdb73`. Main was independently checked at
`e0acb790c8fb7a35e0bcaa21a1b3b491ce120b28` after that trial completed.

The separate correction branch retains the qualified NPC/provider changes,
bounded native funds observations and runtime isolation. Checkpoint
`38c96bb8f139f5c4ef0a94b7ea2cda49cc7f8d2b` additionally preserves original
Sanctuary reconnect and both failed full-journey evidence bundles. The reviewed five-file Sanctuary code port is recorded at
`2d872f3461ad443f6bc21b4ea691657ec0e13124`. These checkpoints do not promote
any component result into acceptance of a later combined source.
The NPC/provider checkpoint passed 584 Python tests; the subsequent publisher
status-link update passed its 25 existing tests. Native and rendered gates
remain separate from those tooling results.

## Combined trial at `0ca29a8f`

The reconciled head `0ca29a8f901945f7ba469fc7372ccdae5398b4ac` and actual
GitHub merge checkout `0ecd167e156963dcc1243e7fac1c369b27d8baa6` share tree
`2c8e1003b5e841fc1f5bc4dff749a7c0280d696a`. This trial is not accepted.
Its [powers run 47210930214](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47210930214)
and [workshop preflight run 47210930402](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47210930402)
finished with seventeen passing and four failed execution leaves out of the
required twenty-one. The failures include:

- Windows compilation retained 97 Wukong Java sources instead of the approved
  61. Windows relative paths use backslashes, so the slash-only exclusions did
  not remove 36 spell, clone and armor sources; the compiler reported 129
  errors. The reviewed correction at `5104bac256f1be819b15b711eafb3b8a7960bb83`
  canonicalizes source paths before the unchanged exclusions and migration
  receipts. The exact source inventory and all upstream/runtime/resource pins
  remain unchanged. Focused preparation/provider/bundle/path checks passed
  36/36, including the actual matcher against Windows and POSIX paths. The
  [original failure and independent reviews](evidence/phase6-windows-source-paths-0ca29a8f/README.md)
  do not substitute for corrected Windows execution.
- Core passed 951 ordinary Java records, 1,011 general native records and the
  separate genuine player acquisition, with zero failures, errors or skips in
  those stages. Its separate NPC acquisition then failed on the first empty
  27-position altar approach search, after 80 real attacks, 71 native hits and
  80 player altar strikes. The original helper remained alive and loaded.
  The earlier melee wait had genuinely recovered after 13 unavailable
  observations. The failing altar observation did not retain rejection
  buckets, so neither the precise obstruction nor whether it would clear is
  established. The later Society-absence stage was skipped after this failure.

The [original core reports and source binding](evidence/phase6-npc-altar-failure-0ca29a8f/README.md)
retain the failed case, missing final custody inputs and original diagnostic log.

The full-profile Linux preflight passed all 55 workshop cases and separate
genuine player/NPC acquisitions on these same source bytes. Both providers
also passed all six actual workshop restart boundaries in
[run 47210930217](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47210930217).
The ordinary rendered client, rendered city, coastal ferry and native-staff
jobs passed. Both city seeds, both modern seeds and the city-disabled control
also passed. These results remain source-specific; every final candidate gate
still requires its own outcome.
The compatibility and Windows delivery jobs tested the existing alpha.7 pack.

The same trial's native-modern job then failed two of 1,111 native cases:
`native_landmark_waits_and_finishes_with_its_original_ticket` and
`family_npc_gate_of_babylon`. The other 1,109 records passed, with no errors or
skips. The former reached its unchanged 2,300-observation assertion without
construction; the latter did not satisfy its combined native-hit/target-health
assertion after the original 85-tick observation. Neither failed report records
enough state to identify its cause. The same Babylon fixture passed in the core
profile, and the modern player Babylon case passed. All implicated source files
are unchanged from the reviewed main parent. Later modern Society-absence and
isolation stages were skipped. These failures remain blocking; neither a
production repair nor a complete native-modern pass is claimed.

The [exact modern artifact and reviews](evidence/phase6-modern-native-failure-0ca29a8f/README.md)
preserve both failures. The next source adds only failure-bound observations to
these cases: landmark state is read after the original 2,300 bound is reached,
and Babylon's combined damage result is frozen before its terminal snapshot.
Neither observation can turn a failed predicate into a pass. Published node
views are labeled as presentation state; a controller removed at the existing
85-tick check may have reached its ordinary 80-tick lifetime. No cause is inferred
from terminal removal alone.

The [original full journey report and failure](evidence/phase6-modern-journeys-0ecd167e/README.md)
retain the runtime's completed 1,376 checks and 58 original captures,
including the paid charter, personally owned aircraft and actual world reopen.
Its strict verification nevertheless failed: the earlier public flight's
aircraft `-5771424180040760284` was absent from the later saved fleet. The
unchanged local verifier reproduces that failure on the original artifact.
The aircraft remains bound to all 33 original movement samples through arrival
at tick 45,720, remains present later, and disappears between observations at
ticks 48,694 and 48,795. The save checkpoint occurs at tick 58,882. Saved and
reopened fleets contain the same five other native identities, and all five
arrived passenger tickets survive with zero duplicates. This is a failed strict
gate, not a full journey acceptance or a 75-minute runtime timeout.

The [pinned lifecycle review](evidence/phase6-public-fleet-lifecycle-0ecd167e/README.md)
shows that the native engine can retire an extra off-route aircraft when a finite
circuit returns to its depot. The observed timing is consistent with the
original 297,662 ms circuit, but no removal callback was captured. The evidence
therefore establishes disappearance before saving, without claiming the exact
removal branch executed. Public flights and paid one-flight charters do not
confer permanent title to a public fleet body. The reviewed verifier correction
binds each flight to its actual boarding fleet and live native body at
arrival, using the original forced terminal observation as well as movement
samples and actual alighting. The separate current-fleet save/reopen equality, paid-ticket retention,
and exact purchased-road and personally owned aircraft identities remain
required. No native vehicle, motion, lifecycle or acceptance clock is changed.
Final review also identified the existing finite-final-stop arrival branch,
where all current/next route and platform display IDs are zero. A valid arrival
then requires the original previous platform and exact completed/outgoing path
boundary evidence. The reviewed five-file change covers that production
predicate as well as ordinary current-platform arrivals. Its 27 added
client-fixture lines read only two existing immutable native path entries on a
forced AIR arrival with zero display metadata; they cannot change native travel
or authorization. The first ordinary-stop-only review and its subsequent
scope correction remain preserved. All 64 focused AIR/journey/foundation Python
tests passed on the final files, with no failures, errors or skips. A separate
root review rejects seven mutations of the actual original report. Synthetic
finite-stop inputs do not establish native execution of that branch. The
[source, controls and independent reviews](evidence/phase6-air-temporal-verifier-0ecd167e/README.md)
remain separate from the required fresh hosted combined-source gate.

The next fixture correction rechecks the same 27 positions around the first
live original altar on later ordinary eligible ticks. An unavailable search
issues no movement or strike. All room, reach, collision, ray and immediate
native interaction checks remain required, as do the original 10,000 combat
ticks, 400 attacks, 16,000 total GameTest ticks, 240-second wall bound and
sixteen-ticket cap. A persistent obstruction still fails those bounds. Bounded
first-unavailable rejection counts and original-body observations disclose
what occurs; a later complete pass must independently verify them.

The [source and collector reviews](evidence/phase6-npc-altar-recheck-5104bac2/README.md)
bind the exact altar fixture and strict receipt validator. All 826 assembled
[Python regression tests passed](evidence/phase6-python-after-5104bac2/README.md)
before the later Babylon observation and documentation/evidence ports. This is
tooling evidence, separate from native execution on the final combined source.

## Initial combined trial

The original [powers run 47162755180](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47162755180)
finished with four failed leaf jobs. The failures remain failed.

| Exact combined scope | Observed outcome | Retained evidence or original run |
| --- | --- | --- |
| Core build/native | Native 747/747, without-Society 413/413 and separate genuine acquisition checks passed. Packaging rejected 812 unit cases with zero failures and one OS-specific skip. | [Original powers run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47162755180) |
| Native modern | One of 846 cases failed the compound Tanker mace proceeds/gold assertion; the original report lacks values identifying its cause. | [Original failure and bounded replay](evidence/phase6-native-weapon-funds-36cd006/README.md) |
| Rendered client | Stopped at 3,483 checks/398 captures during the actual inside-Sanctuary reconnect. The original exit branch is unproved. | [Original failed client](evidence/phase6-client-f9182fa8/README.md) |
| City and generation controls | Rendered cities, both city seeds, both modern seeds and city-disabled control passed. | [Original powers run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47162755180) |
| Coastal ferry | Passed 179 checks/nine original frames, actual paid outbound and return travel, native clock pause and reopen. Cold endpoint exploration used 186.100/240 seconds. | [Original ferry report, frames and review](evidence/phase6-ferry-f9182fa8/README.md) |
| Full modern journey | Failed the original 75-minute total deadline after 993 checks/46 captures and recorded train, return-train, two metro-leg and public-flight arrivals. Only 45.569 seconds of charter waiting had completed; charter/reload acceptance was not reached. | [Original full-journey failure](evidence/phase6-rail-f9182fa8/README.md) |
| Two-provider workshop preflight | Both providers passed 55 required native cases. Windows completed its provider and genuine NPC checks; Linux failed genuine NPC acquisition when one finite melee approach search had no candidate. | [Original preflight run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47162755338) |
| Two-provider workshop restart | Both Linux/ext4 and Windows/NTFS passed all six actual interruption/reopen pairs with exact original custody and non-replay. | [Original restart run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47162755263) |

History, Curios, optional-currency and the existing published-pack server and
Windows delivery jobs also passed. The pack jobs tested the active alpha.7 pin;
they provide no alpha.2 release or activation evidence.

## Qualified corrections and separate replays

| Exact source | Observed result and boundary | Evidence |
| --- | --- | --- |
| `9ee4d686` | Actual Linux and Windows providers each passed nine cases with zero skips. Windows exercised real delete-sharing denial/retry; Linux proved its native unsupported-option and open-handle replacement behavior. The strict publisher still rejects skipped cases. | [Provider originals](evidence/phase6-save-provider-9ee4d686/README.md) |
| `ec6a1507` | Genuine NPC-first Aegis acquisition, both complete Society reloads, original custody/use/resale and a genuinely injured return passed. The original injury lasted exactly three controlled native recovery cycles. Zero unavailable approach searches occurred in this pass, so the new bounded wait branch is not claimed as observed. | [Original NPC proof and limits](evidence/phase6-npc-ec6a1507/README.md) |
| `36cd0064` | All 846 native cases passed with 21 bounded wallet/escrow observations: NPC 980 gold, original 20-gold payable, then actual seller claim to 20. The earlier failure did not reproduce; no economy repair is claimed. | [Failed and successful originals](evidence/phase6-native-weapon-funds-36cd006/README.md) |
| `5981936` | Actual full → Society-absent → full compilation/linking passed 161 → 102 → 161 holders. The helper and excluded Society holders were explicitly absent from the reduced output. Minecraft was not launched in this isolation check. | [Original compilation sequence](evidence/phase6-native-funds-isolation-5981936/README.md) |
| Workflow blob `f495fd78` | Nine focused local checks executed the exact embedded funds collector, preserving all 21 original observation lines and enforcing missing-source, line, byte and 128 MiB scan boundaries. This is local tooling proof, separate from native/hosted acceptance and the earlier 18/584 counts. | [Exact collector, harness and derived receipt](evidence/phase6-native-funds-collector-f495fd78/README.md) |
| `a009c70b` | The original client and all three strict verifiers passed 3,528 checks/400 captures with a read-only reconnect observer. The new valid owner had 0/4 signature chunks at tick 1, 1/4 at ticks 2–3 and 4/4 by tick 4; its first guard poll was tick 5. This proves an unavailable window, not the earlier failed Post branch. | [Original report, observations and frames](evidence/phase6-sanctuary-rejoin-a009c70b/README.md) |
| `96c10f1` and `8f5c572` | The separate Sanctuary production correction passed two full client replays, each with 3,528 checks/400 captures and all three strict verifiers. Their focused native failures remain preserved. | [First replay](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47178919826), [second replay](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47181320004) |
| `10b5bd0c` | Both actual native profiles passed exactly 2/2 expected Sanctuary cases with no failures, skips, missing or duplicate cases. Source hashes and strict verifier outputs match their originals. Each reported three real registered gallery bodies in HIDDEN sections and zero query-visible bodies; original ownership/section membership and exact cleanup were asserted independently. The full client also passed 3,528 checks/400 captures and all three direct verifiers on this same source. | [Complete source-specific originals and limits](evidence/phase6-sanctuary-signature-10b5bd0c/README.md) |

The separate Sanctuary candidate distinguishes `MATCH`, `UNAVAILABLE` and
`MISMATCH` using only already loaded native chunks. Missing chunks preserve an
otherwise valid owner's checkpoint while facilities remain closed. Any loaded
wrong owner marker wins over missing chunks and retains the original scheduled
exit. Original authority checks and out-of-plot recovery still run. The candidate
acquires no chunks and extends no timeout. The focused controls explicitly use
controlled native chunks and manual due/non-due guard calls; they do not claim
natural reconnect timing. Ordinary native travel and the original rendered
reconnect assertions remain separate. The exact reviewed five-file port is now
in the correction candidate; its final combined-source gates remain required.

## Current combined correction replay

The exact native-only wrapper `aec2cf708859576dfc4e46733d5f4bac5488fa8b`
retains all 3,963 original entries from canonical correction checkpoint
`7d2602b8eb7800b7226f89d3e9e0d9c203000618` and copies the entire existing
native job without changing its commands or bounds. Its
[original run 47191698485](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47191698485)
**failed one of 846 cases**: the original landmark did not finish before its
2,300-observation assertion. Both Sanctuary cases and the Tanker mace case
passed. All 21 original money observations end with the real seller claim to
20 gold and the original NPC at 980. The later city-only, Society-absent and
restored-full steps were skipped, not accepted. The
[original artifact, complete hosted log and independent reviews](evidence/phase6-combined-native-aec2cf70/README.md)
preserve that failure and its source binding.

The earlier `36cd0064` landmark pass used 2,248 observations. The pinned native
GameTest server has no normal 50 ms pacing. The failed XML records 0.391 seconds,
while the prior passing XML records 0.758 seconds; neither report identifies
which chunk or pending task remained unavailable at the failed assertion.
Source `f106179c` in
[run 47197210369](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47197210369)
adds bounded, read-only holder, future and original-ticket observations before
the unchanged assertion. That instrumented replay passed **846/846 full-runtime
cases and 498/498 cases without Society**, with no failures, errors or skips;
both runtime isolation steps also passed. The landmark completed after 1,206
and 469 observations respectively. Both terminal snapshots show one native
build, all 25 chunks available through `getChunkNow`, cleared pending state and
release of the original ticket. Separate holder full-access futures remained
pending in 14 and ten cells, so those fields are not equated with generation
`FULL` completion. Measured snapshot capture totals were 4.370192 and 5.028896
milliseconds, excluding dispatch and final serialization/output overhead.
The [complete original artifact and independent reviews](evidence/phase6-combined-native-f106179c/README.md)
retain these distinctions and the unavailable full-log retrieval. The original
2,300-observation assertion, 2,400-tick timeout and 35-minute job are unchanged.
The earlier AEC cause remains unidentified; no landmark production repair or
uninstrumented final-source pass is claimed by this replay.

The complete Python suite on canonical `7d2602b` separately passed **584/584**
tests in 84.173 seconds. Its [source-bound receipt](evidence/phase6-python-7d2602/receipt.json)
and [original output](evidence/phase6-python-7d2602/original.log) are retained.
This tooling result does not replace native, rendered or final-source gates.

## Remaining transport and final-source gates

The isolated `0b7851a` journey also failed the unchanged 75-minute total deadline,
after recorded paid native arrivals but only 146.440 seconds of charter waiting.
Its [complete compact failure bundle](evidence/phase6-rail-0b7851a/README.md)
retains the original result, watchdog, diagnostic log and five arrival images.
Both this run and the combined f918 run have empty reload results. Selected
metro/return images have disclosed interior occlusion; actual alighting is
supported by the original runtime receipts, not inferred from those stills.

The combined flight's 44 original observations span 987.252685 seconds of wall
time for 2,664 server ticks/133.2 native seconds. The existing HEAD/RETURN cost
probe excludes outer event-loop work. These observations do not identify the
expensive call path. The read-only stack observer at `701f13f`, in
[run 47180204992](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47180204992),
also failed the original 75-minute total deadline: 993 checks/46 captures,
empty reload and 1,051.985 seconds of charter waiting. Its
[original report, bounded logs and all 32 stack samples](evidence/phase6-rail-701f13f/README.md)
are retained. All samples have active, unchanged heartbeat boundaries; 31 show
ordinary player movement waiting for native FULL chunk admission and one shows
a native Society dry-spawn read waiting for FULL. These instantaneous consumer
stacks do not identify the delayed producer or prove a continuous whole-gap
stack.

The original observer omitted pinned native development task names: active
mailboxes and noise tasks temporarily replace their numbered worker names.
That selection limitation is explicit in the evidence. Source `a9898336`, in
[run 47196296582](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47196296582),
corrects only the fixed task-name selection and bounded category counts. It
retains the original full journey, seed, native motion/clock, 8 GiB heap, display
settings and 75/78/90-minute fixture/shell/job limits. That diagnostic also
failed its original 75-minute deadline after 993 checks and 46 captures, with
empty reload evidence and 436.064 seconds of private-charter waiting. Its
[original reports, bounded samples and independent reviews](evidence/phase6-rail-a9898336/README.md)
retain 25 complete active-session records: 23 ordinary movement FULL waits and
two native dry-spawn FULL waits, alongside selected RUNNABLE generation work.
The 30 producer-thread observations include six SLR utility height-query
observations, nine depth-limited density/spline observations and other native
generation work. These are point samples, not duration shares or distinct task
counts. Worker 57 accumulated 33.973042098 seconds of CPU over 35.204260882
seconds between samples 1 and 8 across several operations. Exact awaited
future/task identities, repeated query keys and whole-flight attribution remain
unobserved; 165 later capture opportunities were dropped by the original
payload bound. The root rederived the summary byte-for-byte from its original
inputs. No performance repair or complete journey pass is claimed. This older
source also predates the public-service classification correction below.

A separate public-service classification correction is qualified at source
`88275d79c8d4fda3ed1c30e97b1f2c65145c74ea`. Generated MTR services retain
`PROVISIONED` after their actual native network becomes ready, while the shared
public-passenger predicate previously demanded `READY` before charter fleet
inspection. The correction admits only the six native passenger modes with one
`mtr/` link and its exact `/0` or `/1` route identity. It preserves each original
status, unfinished-road denial, private/rescue exclusions, current route and
endpoint readiness, closures, border policy, actual aircraft/door/occupancy
checks, payment and exclusive boarding custody.

The [focused original run and independent reviews](evidence/phase6-public-service-88275d79/README.md)
passed **815 ordinary unit tests and exactly two native saved-reservation
controls**, with zero failures, skips, missing or duplicate cases. The original
`READY` control and added `PROVISIONED` control retain their 100-tick limits,
native NBT, guest/foreign/wrong-aircraft denials, cancellation and refund checks.
Nine source hashes match the reviewed commit; the original hosted receipt also
retains three compiled-class and fifteen runtime JAR hash/size records. Only
the three reviewed canonical source/test files are ported, without the focused
diagnostic workflow. These controls do not establish actual charter offers,
rendered boarding, movement, phone travel or full-journey save/reopen. Those
behaviors remain in the unchanged final combined-source gates.

All final-source build/native/optional-absence, genuine player and NPC,
two-provider workshop, rendered client/city/modern travel and independent
world-generation gates must pass before merge. The two workshop workflows
remain explicit release gates even though they are not direct publisher needs.
After source acceptance, publish alpha.2 through the existing immutable release
procedure while main's complete tree stays frozen. Then activate the actual
published JAR pin in a separate change and qualify its real released-pack server
and Windows install/update/rollback/resync/repair paths. Preserve the ten active
CurseForge records and six overrides. The intended schema-3 runtime has 13 CF,
two reviewed external and one first-party archive. Published Studio 0.5.2 already
contains the matching delivery library.

See [release policy](RELEASING.md), [runtime delivery](PACK_RUNTIME_DELIVERY.md),
[workshop qualification](PHASE6_NATIVE_WORKSHOP_SCHEDULER_ACCEPTANCE.md) and
[modern fixture history](PHASE6_MODERN_FIXTURE_REPAIRS.md).

## Preserved earlier qualification and recovery provenance

Earlier source-specific positives remain available: [default-on workshops at
149a7e4c](evidence/phase6-workshop-default-149a7e4c/receipt.json), [client at
80a9b81f](evidence/phase6-client-80a9b81f/receipt.json), [native roads](evidence/phase6-road-native-101069/receipt.json),
[native shrine reservation](evidence/phase6-shrine-native-407ecd30/receipt.json),
[ferry at 1691583](evidence/phase6-ferry-1691583/receipt.json), [healthy NPC return
at 4719a744](evidence/phase6-npc-4719a744/receipt.json), and the [failed 779595
integration trial](evidence/phase6-integration-trial-779595/receipt.json).

The initial summary and seven missing derived receipts were reconstructed after
the execution environment reset. Original evidence was restored through
`61f9a8aa850899b1bca3b346394b35ce9f839cc2`, tree
`8c5d4635eb9b7777bbb2ef7275b0a8a854e2f855`, against the retained
[recovery manifest](https://github.com/anjo7778/Hunters-and-Gates/blob/55d183a/tools/phase6_evidence_recovery_manifest.json).
Those reconstructed receipts disclose their prior missing summary hashes and do
not impersonate lost bytes or alter original reports. The history below remains
unchanged; its present-tense claims belong to its recorded sources.

## Historical records preserved from the restored checkpoint

The sections below retain the earlier implementation and acceptance history.
Their present-tense status, older version numbers, default-off policy and
remaining-gate descriptions apply to those recorded sources; the current
status above supersedes them without changing their original evidence.

### Phase 6 native completion candidate

Work is on `integration/phase6-native-completion-20261203`, reviewed through
[draft PR #183](https://github.com/anjo7778/Hunters-and-Gates/pull/183). The
candidate preserves the reviewed history integration and Phase 6 stack.
Phase 6 is still in acceptance: the active pack, published releases and other
workspaces have not been changed by this candidate.

#### Implemented behavior

- **Native gates and progression:** authenticated bounded entry preparation
  survives the original biome poll. New worlds use the native unlimited player
  level setting; explicit saved caps remain intact. Advanced admission,
  original generation and native return owners remain authoritative.
- **Private System services:** owner-scoped archive, original-item vault,
  residence, movement course, nonlethal native combat practice, trophy gallery
  and a physical laboratory. Paid material research uses the held original
  sample, real coal, native gold and the existing specialist commission owner.
  Its discovery goes into the existing private archive after verified work and
  ordered existing-owner checkpoints. Cancellation, file failure, recipe
  changes, privacy and replay controls preserve custody.
- **Independent exceptional entities:** conserved elites persist their own
  observed-threat and recovery objectives inside the existing ecology owner.
  Native navigation, actual accepted attacks and confirmed deaths produce
  personal progress and the original disaster consequences. A completed
  objective may enter bounded history when a legitimate next decision begins;
  the original completion and casualty cannot duplicate.
- **Equipment and commerce:** reviewed original melee equipment can enter
  bounded tournaments and paid native NPC selection. Exact original wear,
  ownership, unsupported-role denial, crafting, refining and market settlement
  remain covered. There is no new player XP, mana, rank or stat owner.
- **Native workshop persistence:** strict compressed NBT writing rejects the
  convenience writer's lossy oversized-string fallback. Successful ordinary
  scheduler/machine ticks and original-file reopening are exercised. The
  coordinator remains explicitly default-off until actual interrupted native
  server recovery is qualified; its activation is not counted as delivered yet.
- **Compatibility repairs:** reviewed native landmark tickets, original AIR
  departures/passenger handling, optional-mod boundaries and bounded native
  client observations are integrated without replacing unrelated registrations.

#### Completed evidence

Local diagnostics preserve their original XML/logs and exact compiled artifacts.
They identify their own tested source snapshot; they do not certify a later
commit or a release. The full profiles below are distinct from filtered tests.

| Scope | Completed result | Original evidence |
| --- | --- | --- |
| Complete native core profile, with Society and without city/transport runtime | **732/732 passed**, zero failures/errors/skips, exit 0 | [Core v18](evidence/phase6-full-core-v18/receipt.json) |
| Complete native profile without optional Hunter Society | **410/410 passed**, zero failures/errors/skips, exit 0; ten verified dependency jars and 76 isolated holders | [Absence v17](evidence/phase6-optional-absence-v17/receipt.json) |
| Combined mandatory preflight plus research, sanctuary, red-gate and material fixes | **58/58 passed**, including all then-required 51 methods and the three new paid-research cases | [Research/preflight v15](evidence/phase6-paid-material-research-v15/receipt.json) |
| Original AIR behavior and passive observation | **3/3 passed**; both original sidings completed two real round trips, both previews matched actual arrivals, and the passenger negative control passed | [AIR v16](evidence/phase6-native-air-v16/receipt.json) |
| Genuine God acquisition | One dedicated fresh-world case passed through original boss combat/death/drop, one original core pickup, native file reload and replay denial; independent crystal and treasure rolls legitimately returned NONE | [God v11](evidence/phase6-native-god-acquisition-v11/result.json) |
| Automatic paid NPC selection and ordinary tournament admission | **23/23 required native cases passed** | [Admission v7](evidence/phase6-native-melee-admission-v7.json) |
| Java unit suite | **754 total: 753 passed**, zero failures/errors, one explicit Windows-only skip on Linux | [Combined build v15](evidence/phase6-paid-material-research-v15/receipt.json) |
| Python acceptance/tooling suite | **511/511 passed**; later focused restart and generation-order controls are recorded separately | [Tooling v16](evidence/phase6-tooling-v16/receipt.json) |
| Actual Windows provider/restart and native qualification at commit `d2f3155f` | **9/9 checkpoint units and 51/51 required native cases passed**; actual NTFS sharing-lock denial/recovery and both exact Unicode child paths verified | [Windows checkpoint](evidence/phase6-windows-save-restart-d2f3155f/receipt.json) |
| Diagnostic assembled JAR | Strict packaging inspection passed for the recorded v15 bytes; this artifact was not published | [Packaging inspection](evidence/phase6-tooling-v16/receipt.json) |

The current mandatory preflight now includes the three verified research
methods: **54 exact names**, with a 2,946-byte selector under the unchanged
4,096-byte limit. Old 50- and 51-case receipts remain evidence for their own
source, not proof that the newer 54-case gate executed.

Research fixtures drive the original commission work processor with controlled
day arguments. They establish transaction/work-processing and persistence
behavior, not spontaneous passage of live server days. See the detailed
[research scope](PHASE6_PAID_MATERIAL_RESEARCH.md).

#### Preserved failures and subsequent repairs

The earlier hosted Windows child failed before saving because its Unicode
filename did not reach the worker correctly. Explicit ASCII Base64 transport,
UTF-8 decoding and exact canonical-path receipts repaired that harness; the
later actual Windows qualification above passed. Production native-format and
real file-lock assertions stayed intact.

The hosted client first reached the sanctuary and made the actual worn-item
vault deposit, but rejected the native chest screen at capture. The narrow
screen/menu/owner/original-item guard repair passed in the later hosted run.
That run reached **2,670 checks and 302 captures**, then timed out at trophy
readiness. Its original image shows visible overlapping captions whose native
zero-sized displays retained a stale culling box. Finite native bounds and
smaller captions now pass the actual native sanctuary test; the full rendered
rerun remains required. No withdrawal or reconnect result is inferred from
this incomplete run. [Original client evidence](evidence/phase6-sanctuary-client-d2f3155f/receipt.json).

The red-gate fixture had treated the native clear-marker work queue as a
permanent ledger. It now observes exactly one marker immediately after the
real portal interaction, then requires the original gate's removal and marker
consumption alongside all player/session/instance return checks. Core and
combined native runs passed this actual lifecycle. The exceptional-objective
fixture similarly now checks the exact original completion in current or
bounded history, without forbidding a legitimate next objective.

Original AIR fixture identity reuse and observation errors are retained. The
correction gives each fixture its own native IDs and ordered cleanup, recognizes
actual finite-route final stops through the existing native arrival observer,
and reads original immutable-path route metadata for a first pickup preview.
The original aircraft model, capacity, motion, clock and 64,000-tick assertion
bound stayed unchanged. Both positive cases and the negative control passed.

The original hosted ferry and seed-29 ordering failures are preserved separately.
A later old-source replay completed the actual paid ferry journeys and reload;
its strict report failed because a ferry profile also emitted an unrelated AIR
calibration key. Profile-specific calibration now preserves the unchanged
three-key ferry verifier. Seed 29 also passed a later old-source replay,
confirming its earlier heap failure was workload-sensitive. Bounded native
endpoint futures and explicit tick/unload/other-owner observations address the
observed synchronous-load and save-retention risks. These latest client fixture
changes still need hosted execution. [Modern fixture record](PHASE6_MODERN_FIXTURE_REPAIRS.md).

The complete local 825-case combined attempt exhausted its 1,200 MiB heap while
serializing native chunks after 281 partial pass markers. It produced no final
XML and was stopped; it is **not acceptance evidence**. Full combined acceptance
must come from the larger canonical hosted runner. The two local rendered
attempts likewise ended with host memory termination and were never counted
as passes. [Original combined failure](evidence/phase6-full-combined-v16-incomplete/receipt.json).

#### Remaining completion gates

1. Execute all six actual workshop interruption/reopen pairs on the same native
   saved worlds, including exact owner/body/item identity, mana, payment,
   held-versus-available custody and replay controls. Qualify both selected
   providers through the dedicated workflow before deciding the production
   default; preserve safe quarantine where an original transaction is ambiguous.
2. Complete the full rendered client with original sanctuary captures, vault
   withdrawal, combat/movement practice, safe return and both genuine reconnect
   sequences. Require all strict client/appearance/history verifiers and inspect
   the original captures.
3. Require current-source full core, combined city/transport, 54-case Windows
   qualification and required rendered journey/order compatibility gates. Earlier
   diagnostics or a successful old-source replay cannot replace these results.
4. Only after the final source passes its gates, reconcile current repository
   refs and follow the existing version/publication/activation policy. Version
   `0.6.0-alpha.1` was unused at the recorded audit and needs a fresh collision
   check before any release ref is created. No release or active-pack change
   follows merely from committing this draft.
