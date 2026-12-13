# Alpha 2 integration — 2026-12-12

**Development integration; not a completed or accepted Alpha 2 release.**

The active integration branch is `feature/alpha2-monarch-integration-20261211`,
based on `release/alpha2-age-of-monarchs` at
`6287b78d77c378dc473894d222f329db2fbb6c46`. Merge `63caf510` also retains the
Alpha 1 Hunter experience work at
`b02eee44e120cb34f8cc6eaa67a7c27297578364`: registered-Gate guidance,
assignment information, equipment/economy and the existing native class owners.
The candidate identity remains `0.8.0-alpha.1`. Work is uploaded as
[draft PR #342](https://github.com/anjo7778/Hunters-and-Gates/pull/342). Its first source was
`ddfd49ebe9d5524b31faeb41012c1aedb29861b2`, tree
`5d5a846a35c91c4384dc8dc1afcc2c3630c3f970`. That tree is identical to local
`517cbb8b631fe545870f17d2562d99ce442e6851`; original local receipts retain their
actual commit. The connected GitHub upload changed commit metadata, not content.

The second uploaded source is `0c96e7f54368ba2ded35b2f0187112fac14b9b30`, tree
`40ed9883ca729b268a426dfc5a3b89a9dd0ac0da`, identical to locally tested
`4eaa8bf60e391e6c756f1dd49a3fdf6161bf426b`. Original evidence retains that local
identity. Follow-up fixture corrections are separately checkpointed and require
their own strict native results; a later commit does not inherit a passed result
merely because it contains the earlier source.

## Current checkpoint — client mana projection and bounded retreat guard

The tested combined source is local **`c5b5579f67184d079545f2ca5693d4fa5415504d`**,
tree **`9a7c0dcff638e87098051ffa8d10c7134d847865`**, after published
**`5c3e33dc97932006f9e12316812e2c1d1faabf17`**. It retains the held-key focus fix
and adds two independently reviewed corrections.

**Client mana:** the original rendered fixture recorded a server maximum of
12,100 with effective Intelligence 100 and the Soul Warden job. The pinned native
formula produces 11,000 before Warden's 10% bonus. The old passive applied that
bonus only to `ServerPlayer`; the client recomputes the native formula and also
overwrites its HUD cache from it. The old restoration comparison therefore could
not match that recorded server capacity under the authenticated state. Individual
post-clear client values were not retained, so this does not assert that every
other restoration condition succeeded.

The client now reads the existing server-synchronized `sans_job_stage` health
modifier, accepting only its exact id, operation and known stage amounts.
Warden, Sovereign and Absolute health amounts .10/.20/.30 map to their existing
mana bonuses .10/.20/.25. Server qualification and computation stay with their
original owners. The projection creates no resource pool, cached entitlement or
new packet. Ordinary native attribute replication lag remains; actual rendered
restoration still requires replay.

**Shared retreat:** an original Destruction observation contains a direct step
that moves away from the selected nearest enemy but closer to another original.
The already-existing left tangent improves the same all-original clearance.
The direct branch now checks that clearance before submitting its original .24
step, then falls through to the existing two tangents when refused. All original
movement, collision, timing, roster and single-packet guards remain. Retained
geometry supports the policy correction; it does not prove a surviving route.

The combined clean source passed **4/4 actual Gradle mana-projection JUnit tests**
and compiled production, native-test and client-test sources with **321 GameTest
holders** linked, in 25.431 seconds. The full source/delivery gate passed
**2,178 tests with no failures, errors or skips** in 156.580 seconds. An earlier
launch lacked Java 21 and retained five setup errors; it is kept as failed
environment evidence. The corrected launch reran the full unchanged source.
The separately run four-case mapping inventory is not counted twice. The 34-check
method model uses explicit platform stand-ins, not a native Minecraft client.

Earlier hosted `62ec841` originals remain separate: First Job exercised the new
single-step passage admission with five actual retained inputs, then died later;
Destruction returned all four stages through Complete before dying in Divine at
4/5 lessons and 0/6 defeats. Its full System suite recorded 1,293 passing native
cases and one failed NPC tournament damage observation; 1,889 JVM unit tests
passed. These results do not qualify the new source or complete Alpha 2.

Source hashes, original controls, initial environment failure, corrected build,
retained geometry and durable evidence are bound in
[`alpha2-mana-retreat-continuation-20261212.json`](verification/alpha2-mana-retreat-continuation-20261212.json).
Full rendered, First Job, shared Monarch, Last Judgment and ordinary Survival
acceptance remain open.

## Previous checkpoint — held-key focus correction (`5c3e33d`)

The focus correction is recorded at local source
**`a65b86da4cc35945a472ac1d4b3fe7236a705e63`**, tree
**`214d5ee03a78de50e63ae22b0b36184056e8b0f1`**, directly after the published
**`62ec841f3337ba9839328b4a6e4ad86f202ebcf8`** checkpoint. The connected upload
may assign different commit metadata; the exact tested source tree and original
receipts remain authoritative.

The production client previously supplied a synthetic key-up reading while its
window was unfocused. Repeated updates could clear suppression without an
observed focused release, allowing a held key to emit another press when focus
returned. The input arbiter now receives the explicit focus state, cancels active
gestures while unfocused, and keeps every action suppressed until a focused
release is observed. The existing focused input path, wheel/session cleanup,
server admission owners and bindings remain intact.

Two semantic reproductions using the original arbiter failed on `62ec841`: one
key was held before focus loss, and another was first held while unfocused.
Both pass with the correction. The original 13 arbiter tests are retained, with
five added cases. A real Gradle build on clean `a65b86da` passed **18 arbiter and
16 session JUnit tests**, with no failures, errors or skips, and compiled the
production, native-test and client-test code with **321 GameTest holders** linked.
It completed in 82.523 seconds with unchanged source. The separately invoked
18-test inventory is the same inventory and is not added to that total.

These controls model the logical client update sequence. They do not establish
physical Alt-Tab/GLFW behavior or human visual acceptance. No native campaign
pass is attributed to this correction. The original tests, build XML, logs and
independent review are bound in
[`alpha2-focus-continuation-20261212.json`](verification/alpha2-focus-continuation-20261212.json).

The separate hosted `62ec841` build passed its 2,178-test source gate. Its Alpha 1
native log reports 78/78 original cases and strict verifier success; that is
log-level evidence pending an archive audit. The full rendered log progresses
through the corrected squad preparation, healing, attributed beam kill and loot
capture, then times out while checking tournament limiter removal. The individual
failed condition is not established by that log. First Job, shared Monarch
campaigns, Last Judgment and full rendered acceptance remain open. All older
original failures below retain their own source identities.

## Prior fixture checkpoint — source-equivalent to published `62ec841`

The published predecessor is **`34ed03dc5a947b761a82644190fac7677c1678fa`**,
tree **`a8d5c3e25cb8ccccb31b36122725232cbf01a775`**. It retains the concurrent
controls, Judgment HUD/audio and localization implementation at `cf32744d`.
Its only additional change restores the required word `translations` in two
asset-purpose descriptions. Resource bytes, permission records and dependency
pins are unchanged. The exact source-equivalent local tree passed **2,157 Python
tests with no failures, errors or skips**; both previously failing hosted source
gates subsequently passed.

The combined implementation is **`dba2061d86adf27ba91f7c378ad3170c60ed593a`**,
tree **`390ea2a56702f2eb641aa79699c583c95a090717`**. Its production, native-test
and client-test sources compile, with **321 GameTest holders** linked, in
22.889 seconds. Source remained unchanged. This compile did not rerun JVM unit
tests. The changes below are native test-controller or observation changes;
they do not alter production damage, enemies, costs, cooldowns or progression.

| Implemented follow-up | Evidence and boundary |
| --- | --- |
| First Job recovery scheduling (`0487b888`) | An eligible paid spell could be waiting for mana while the fallback basic input repeatedly reset the native recovery timer. The controller now withholds only that decision's basic input while the existing financial refusal is active. The fresh original replay observed recovery and later paid spells, but still ended in ordinary melee death. |
| Creation Discovery approach (`56c59613`) | The previous original repeatedly aimed into an authored pillar after completing its lessons. After a direct step is refused before packet submission, the controller may try at most two same-sign axes using the existing loaded-terrain, support, collision, liquid and 0.24-step rules. The fresh combined replay returned Discovery, Attunement, Partial and Complete, then died in Divine. Its bounded last-only record retains direct inputs only, so the replay does not prove the axis fallback was exercised. |
| Rendered squad state (`8917bb15`) | Eligibility checks can legitimately materialize earned NPC progression. The fixture now reads the current state after those checks before its existing resource update. The production guard that rejects progression rollback is unchanged. Both `cf32744d` and `34ed03d` original rendered runs failed at the old stale-state write; the correction still needs rendered replay. |
| Last Judgment observation (`effd9158`) | A failed original cast had sufficient mana, no active cooldown and no paid receipt. A bounded diagnostic now observes the existing native action lock at the original cast boundary. Optional attachments are checked without creating them; the diagnostic never blocks or retries the original input. No cast-refusal cause or behavioral repair is claimed yet. |
| Final First Job steering observation (`31d88092`) | The failed original's movement packets were accepted, but its sampled direction history ended before its final alternating steps. A separate last-only record now retains only the already evaluated direction, support and clearance facts and links them to the unchanged packet receipt. It keeps the existing 20-tick sampled history, input decisions and bounds intact. The maximum is one decision, 16 headings, eight evaluated steps per heading and 64 current bodies. |
| Three Last Judgment failure observations (`4e6096f3`) | Separate bounded snapshots now retain original roster lookup/readiness at JOIN, cached Gate state and existing paid-attack counters before Authority cleanup, and the independent persistent-Gaster receipt/debit/feedback. The original inputs, deliberate Final Verdict wheel selection, targets, assertions and deadlines remain. These diagnostics still need their original native replay; they are not behavioral fixes. |
| First Job passage comparison (`dba2061d`) | After a complete 16-heading scan allows only one-step greedy choices, the controller can compare an at-least-two-step passage using the remainder of the original 128-inspection budget. The existing swept support/collision checks, fixed distance requirements, eight-tick expiry and prior-route no-rearm guard remain. A refused comparison keeps the exact original greedy choice. Separate strict evidence identifies this admission honestly. |

The existing focused controls passed: **340** First Job/evidence-reader controls,
**8** shared-journey controls, **5** squad controls and **4** Last Judgment controls.
These are separate focused inventories, not additional native campaign passes.
The final steering observer independently reran the same 340-control group with
all passing; this repeat is not added to the earlier count. The new passage
change retains all those original controls: **356/356** Python reader controls
(340 existing plus 16 new) and **18/18** pure-JDK planner controls (13 existing
plus five new) passed. The combined three Last Judgment observations separately
passed the same four existing host controls. These focused checks do not execute
a native Minecraft campaign.

The complete source/delivery gate on clean `dba2061d` also passed **2,178 tests
with no failures, errors or skips**. The original command completed in 159.181
seconds with unchanged source. Its log digest is retained in the verification
record; this full inventory includes the focused controls above and is not added
to them as a separate test total.

### Exact original results from this continuation

| Original source | Verified result | What remains open |
| --- | --- | --- |
| Local `0487b888`, fresh First Job checkout | Seed and adopted native processes both exited normally. All 3,701 selected source files and 6,453 compiled/resource files were authenticated. Eight supplements retained the genuine original bodies and exact native payments. Mana recovered and funded later spells; the Survival actor died at native tick 2,963. | The first legitimate Job is still not qualified. The old 420-mana recovery loop is not the final failure in this replay. |
| Local `31d88092`, fresh First Job checkout | Both native processes exited normally, without host timeout; the adopted original still failed through actor death with 7,780 mana remaining. The 3,701 source files, 6,453 compiled/resource files and three genuine supplements were authenticated. The final new observation retained all 16 headings and 21 evaluated segments at tick 1,545. Five directions allowed one step; none allowed a longer straight prefix. | The observer worked. A valid longer passage and successful first Job are not established by this failed original. |
| Local `dba2061d`, fresh First Job checkout | Both native processes exited normally, without host timeout. All 3,701 source files, 6,454 compiled/resource files and 11 runtime JARs match the prepared original. The living-Survival assertion failed with 950 mana remaining. The strict passage reader passed for two retained inputs using the older null-greedy admission. | The new single-step passage admission was not observed; no survival improvement or completed first Job is claimed. The ten ranged supplements retained genuine original bodies and exact payments. The last-only history cannot exclude earlier refused comparisons. |
| Local `effd9158`, Creation | Both required cases ran: the native-Job negative passed and the positive journey failed. All 40 bound source hashes and four physical return pairs were authenticated. Complete returned with 4/4 mechanics and 5/5 paid original defeats. Divine ended in death at age 6,028 with 1/5 mechanics and 0/6 defeats. Native exit 1 retained normal save/shutdown and no host timeout. | Complete Authority progress is observed; a returned Divine/God journey is not qualified. The Complete checkpoint has about 1.6 HP, food 13 and no food/healing item; idle waiting alone cannot activate ordinary food regeneration. |
| Hosted `34ed03d`, First Job | The original actor died five ticks after a paid Earth spell, with 1,040 mana remaining. The retained escape moved 0.28 and improved distance from the nearest original enemy. | This separate death does not prove the old mana-loop cause, a collision refusal, or a missing escape route. |
| Hosted `34ed03d`, all seven shared journeys | All 16 exact cases ran: nine negatives passed and all seven positives failed. Frost, Evolution, Plague, Iron Body and Void returned the four stages through Complete, then died in Divine. Creation returned three stages, then died in Complete at 4/4 mechanics and 0/5 defeats. Destruction returned three stages, then its Complete same-Breath/different-target lesson expired at 2/4 while the actor was alive. | No complete journey pass. All 40 bound source hashes per identity, original clock/profile and closed save/shutdown were checked. No construction timeout occurred in this batch; the earlier `cf32744d` Plague construction failure remains valid separate evidence. |
| Hosted `34ed03d`, controlled native and Alpha 1 component originals | Controlled native cases **39/39**, legacy classes **170/170**, and explicit optional-Society absence **10/10** passed. Installed evidence retained two distinct normal processes and same-world save/reopen observations. | Component results do not establish ordinary Survival, physical input, human visual acceptance or a complete Alpha 2 campaign. |

The `34ed03d` hosted Alpha 1 native original passed **78/78** cases and 78 finished
batches, with zero errors or skips. All 65 columns became ready in 317.565 seconds
under the unchanged 360-second preparation bound. Native finish and closed
save/shutdown records are retained. All six hosted Alpha 1 jobs completed
successfully. The original rendered readers also passed independently, retaining
12 baseline frames, 16 attestations and 298 checks, plus 11 navigation frames,
23 attestations, four finite purchases and two native Waystone interactions.
This is automated development-client evidence, not human acceptance.

The `34ed03d` Last Judgment original ran all 32 cases: **29 passed and three
failed**, with no errors or skips and normal save/shutdown. Its long continuation
failed before reaching the explicit unpaid-fatal room after waiting for the
original roster's native tracking. The Partial-authority follow-up reached its
600-tick limit with the actor alive at step 3. The independent persistent-Gaster
Karma control failed its paid-source assertion while deliberately selecting
Verdict on the Authority wheel. Their missing refusal/target facts are separate
diagnostic gaps; the previous `cf32744d` refusal is not assigned as their cause.

The older `dcaba39` Last Judgment inventory passed 32/32, while the subsequent
`cf32744d` original passed 31/32 and failed the first Gaster input in the long
continuation's explicit unpaid-fatal Beyond attempt, after earlier paid stages.
Earlier passing inventories remain historical evidence, not acceptance
for a later source. Similarly, same-tree broad native runs previously disagreed;
one successful run does not establish reproducibility.

### Acceptance still open

The naturally earned first Job, all seven complete shared Authority/God
journeys, reproducible Last Judgment continuation, corrected full rendered
regression, ordinary Survival playthrough and human control/visual acceptance
remain open. This is a draft development integration. The current source-bound
record is [the continuation verification record](verification/alpha2-current-continuation-20261212.json).

## Earlier checkpoint — verified baseline and Last Judgment; full journeys remained open

The latest combined implementation is locally compiled **`3faee90160a1dbef3042712c0805aa00c6ebb616`**,
tree **`51e5122190fb055b48f95e3dd3dfd0cc463b6732`**. Its production, native-test and
client-test compilation tasks passed in **21.625 seconds**, with all **321 GameTest
holders** linked and source unchanged. This compile did not rerun JVM unit tests.
The results below belong to the exact earlier published source **`7571a0a`**;
they are not inherited native acceptance for the new implementation. The
[current source-bound progress record](verification/alpha2-native-progress-20261212.json)
retains the original source identities, audit digests and remaining limits.

### Authenticated original results on `7571a0a`

| Work | Verified outcome | Qualification boundary |
| --- | --- | --- |
| Alpha 1 native inventory | **78/78 passed**, zero failures, errors or skips. All 65 terrain columns prepared in 252.963 seconds within the original 360-second bound. | Actual normal-server component inventory; no natural campaign or human acceptance claim. |
| Alpha 1 rendered baseline and navigation | **Both validators passed.** Baseline: 12 frames and 16 attestations; navigation: 11 frames and 23 attestations. Four native purchases, two Waystone interactions and saved-world reopening are retained. | Automated development client; human visual acceptance remains pending. All six Alpha 1 workflow jobs succeeded. |
| Legacy classes and explicit optional-Society absence | **170/170** and **10/10** passed respectively, with the real absent runtime checked before and after the latter inventory. | Separate original inventories; absence is not proof of NPC behavior with Society installed. |
| Last Judgment | **32/32 passed**, native exit 0. Both Complete paths retain actual territorial movement and paid follow-up damage; the long continuation retains original Beyond and Divine defeats and returns. | Historical starting Job/class/stat fixtures. The naturally earned first Job and complete campaign remain unqualified. |
| JVM and broad native regression with Society | **1,874 JVM tests** and **1,294 native cases** passed. | These remain the exact `7571a0a` inventories, not a total formed by combining different sources. |
| Broader regression without Society | **800/801 passed.** The NPC-only class fixture referenced the missing Society class before its assertions. | The separately authenticated 10-case optional-dependency proof passed. The new presence guard needs native replay. |
| All seven shared Monarch journeys | Every original positive retained Discovery and Attunement returns, then failed PARTIAL construction. Plague also retained a separate negative that died before its intended unpaid-fatal input. | No complete shared Authority/God journey passed on this source. |
| Original first Job | Failed by actual player death. Ten ranged-supplement refusals reached a genuine retained/live Java-body reference mismatch; six stopped earlier at native ownership. | Reference comparison and compiled capture logic are correct. The replacement/removal lifecycle was not recorded, so no behavioral fix is claimed. |
| Full rendered regression | Passed the corrected native level-100 training assertions, then failed the Sans NPC eligibility guard. | The original player-exclusive default remained active. NPC combat and reconnect were not completed. |

The city-only and city-plus-transport inventories separately failed the same
tournament damage assertion: **1,334/1,335** and **1,411/1,412** passed. Those
failures remain in the deferred city lane; this batch makes no city changes.

### Follow-up changes awaiting their original native results

- **Shared journey scheduling:** the test-only shared runner now calls the real
  `MinecraftServer.waitUntilNextTick` for its entire process. Other profiles keep
  their default behavior. Original chamber, campaign and process numerical bounds
  remain 1,200 ticks, 89,000 ticks/35 minutes and 2,400 seconds. At nominal 20 TPS,
  the unchanged wall bound becomes effective before the large tick ceiling.
  Calling the base method also restores its existing native shutdown drain hook;
  a changed save outcome cannot be attributed solely to pacing.
- **Frost cooldown movement:** a separate original local replay of the scheduling
  candidate `45b16ac` returned Discovery, Attunement and PARTIAL, prepared Complete,
  then died at age 4,436 after **4/4 mechanics and 0/5 defeats**. Its last records
  show an inactive manifestation, no new melee input and roughly one-block contact
  with original enemies while health declined. Frost now uses the existing
  supported, collision-checked retreat during that post-objective cooldown gap.
  Active-form melee and the existing paid Domain/guardian routes are unchanged.
  A retreat may still be obstructed; this correction is not a journey pass.
- **First Job lifecycle observation:** the existing bounded mismatch row now
  records the retained and current body's IDs, ticks, removal state, worlds and
  native lookup identity. The original capture, reference guard, ownership checks,
  resources and input decisions remain unchanged.
- **Rendered NPC policy:** the two explicit Sans NPC scenes temporarily opt in
  through the public world-policy owner immediately before their original
  qualification calls. Existing preparation and training assertions are unchanged.
  They retain the policy through the paid native cast and restore the captured
  original after their own profile/claim cleanup. Foreign policy changes are
  refused before writing. Existing failure cleanup and orderly pre-save stopping
  provide restoration paths; this is not a universal crash guarantee. Production
  player-exclusive defaults and the qualification guard are unchanged.
- **Optional-Society fixture:** the NPC-only test now applies the same presence
  guard as its neighbor before resolving optional classes. Its entire Society-
  present body and all six-role assertions are unchanged. Its absent-mod branch
  is inapplicable NPC coverage, not a replacement for the explicit absence proof.

The first local `45b16ac` startup was stopped by the unchanged 4 GiB disk reserve
before any case began. Its fresh retry is separate evidence. At this checkpoint,
the retry's failed XML and three saved returns are retained, while final process
and save closure remain pending; no completed-save claim is made. The older
`9c32a5a` Iron run finalized with a native player death and an interrupted save
at its original host deadline, not a successful shutdown.

### Acceptance still open

All seven complete shared Authority/God journeys, the naturally earned first Job,
the corrected full rendered regression and their combined original-source CI
still need passing results. Ordinary Survival playthrough and human visual
acceptance remain open. This remains a draft integration: no release merge,
publication, activation, installed-pack replacement or existing-world conversion.

## Previous development checkpoint — native cohort and controller corrections

This is still a development integration. The latest combined implementation is
locally compiled source `bcf113db321ff1c8d315a95d402e5e96d29fcd9c`, tree
`afdf185140280a25f8aee4cfd1a5e825017e7d8e`. Production, native-test and rendered-test
sources compile, all **321 GameTest holders** link, and **11 existing shared and
Last Judgment host evidence controls** pass. The compile took 34.047 seconds and
left source unchanged. JVM unit tests were not rerun for this checkpoint; the
earlier `03a4212` build's **1,874 passing tests** retain that earlier source.
See the [source-bound continuation record](verification/alpha2-continuation-cohort-20261212.json).

### Reviewed changes

- **Discovery admission:** the original Frost checkpoint armed at tick 226,
  before the first native guard cohort could activate at its scheduled tick 230.
  The existing readiness loop therefore examined an empty list. Production now
  requires one current eligible cohort from the unchanged bounded selector before
  ARM, then applies the existing native-demand readiness checks to that same list.
  Later rooms and waves remain ordinary captures. A first-cohort native regression
  rejects the original early-ARM sequence without constraining later waves.
- **Native NPC training:** the pinned donor's level-100 rule returns before
  changing XP. The advanced fixture now requires that actual capped result,
  unchanged level and exactly one native training-counter advance. The ordinary
  level-41 fixture still requires real XP 21. No NPC level or production XP cap
  changes in this correction.
- **Last Judgment controller:** the original pilot treated six elapsed ticks as
  proof of paid territorial movement, then killed the targets without the required
  territorial achievement. It now uses ordinary supported movement to create
  separation, retains the original paid Well source and target, and requires actual
  directional motion before the paid Gaster follow-up inside the original bound.
- **Iron Body controller:** after the authored objectives, the inactive-form pilot
  stood beside a surviving enemy during the form's 220-tick cooldown gap. It now
  retreats through the existing loaded, supported, collision-checked movement path.
  Its attacks still require the paid manifestation. Renewed reflection is not used
  as a substitute for the original paid-fatal proof.
- **Original observations:** native evaluator phases are observed on native player
  ticks. Block-input observations retain the client result and matching server
  event, with bounded client-thread publication and existing failure diagnostics.
  Chamber timeout observations retain existing queue and generation-future facts.
  First Job now records bounded reasons for a refused original ranged supplement.
  These observers add no input, retry, ticket, resource, reward or extra deadline.

### Latest original outcomes

The following results belong to published **`1b6e6b1`** unless explicitly marked
otherwise. Results from different commits or attempts are never combined into a
passing suite.

| Work | Original outcome | Meaning and remaining work |
| --- | --- | --- |
| Rare Dodge and native NPC component controls | **4/4 passed**, native and Gradle exit 0, clean source. | Qualifies the supplied collision/airborne and native registration/growth components, not the full first Job. |
| Alpha 1 rendered baseline and navigation | **Both original validators passed; 23 PNGs and 32 referenced-file checks authenticated.** | Real native evaluation, registration, paid shop/crafting, Waystones and save/reopen components passed. Development-client execution; ordinary Survival and human acceptance remain separate. |
| Alpha 1 original native inventory | **Blocked before any of 78 cases began.** | The unchanged six-minute terrain preparation deadline ended at 63/65 ready columns. The last two were still unfinished; this is not 78 failed case assertions. |
| Complete full-pack rendered regression | Failed at the native NPC training fixture. | The corrected level-100 expectation compiles but needs its original full rendered run. |
| Last Judgment inventory | **30/32 passed**, no errors/skips. Both failures are in Complete portfolio progression. | Neither failing continuation reaches Beyond. The territorial controller correction and the separate Gate branch need native replay. |
| Six shared Monarch positive journeys | Discovery and Attunement physically returned; PARTIAL construction timed out. | Creation, Evolution, Plague, Destruction, Iron Body and Void remain unqualified. Pending readiness is observed; a universal scheduler cause is not established. |
| Frost positive journey | Discovery expires at **1/2** objectives, no return. | Both guardians were paid and spawned, but original enemy ticking stayed unavailable until near the second guardian's expiry. The new first-cohort barrier needs native replay. |
| Original first Job | Actual combat death after 110 paid outcomes. | No intended archer supplement was issued. The new bounded refusal observation must establish why; no new successful Job is claimed. |

The local **`9c32a5a`** Iron Body replay separately retained real Discovery,
Attunement and **PARTIAL** returns, then reached Complete with **3/3 objectives**
and **2/5 confirmed defeats** before the actor died. Its terminal subartifacts and
39 prepared source hashes are authenticated; runner finalization was still
pending when this code checkpoint was written. No chamber timeout occurred in
that attempt. The passive diagnostic did not change loading behavior, so this
successful preparation does not resolve the earlier intermittent failures.

Local **`9453357`** rendered evaluation also progressed through the actual native
phases and acceptance, registered the actor and bought real finite shop stock.
That separate run later stopped at workshop-screen readiness. It remains failed;
the new block-input observer supplies missing evidence without assuming a cause.

### Acceptance still open

All seven complete shared Authority/God journeys, the original earned first Job,
ordered Beyond/Divine, the corrected full rendered baseline, and the Alpha 1
78-case native regression still require successful source-bound results. Ordinary
Survival playthrough and human visual acceptance remain open. City-lane failures
retain their separate scope. This draft does not authorize a release merge,
publication, activation, installed-pack replacement or existing-world conversion.

## Prior checkpoints and original evidence

### Earlier 998a690 native replay and uploaded source

Uploaded `998a69030aa12ffe91f436edb3c8a781174d6f5f` has tree
`cb08aab6b82250e0b1a818f2f4d42dcdf290f73c`, identical to local
`b5ad940470b971139b4ae7f0b31c774735a3664b`. Its original local four-case Plague
inventory is **2/4 passed, two failed**, with zero errors or skips. The reentrant
unpaid-fatal negative now passes every original credit assertion after three
native ticks: two exact ordered death notifications, one physical boss death,
one boss-type kill, one general mob kill and **zero confirmed paid defeats**.
The native Job-is-not-Authority guard also passes. Positive and reused-source
journeys still expire at Discovery's original Brood objective with 1/2 goals;
the reused-source fatal control never reaches its intended input. This is not
a returned Authority or God journey pass.

The replay confirms actual native view/simulation distances 10/10, all three
strict ordinary-S admissions, and all 37 prepared/worktree/committed source
hashes. Java exits 2; the Gradle launcher and host exit 1. The new passive Brood
files preserve the original damage/death/removal callbacks without changing
combat or treating summon tags as paid-lease proof. See the
[complete b5 original record](verification/alpha2-plague-b5ad940-original.json).
Its combined build passes in 23 seconds with fresh configured GameTest
compilation and 320 linked holders; the JVM test task is **up to date**. The
15 focused Python controls actually run and pass. See the
[b5 build record](verification/alpha2-build-b5ad940-original.json).

The `998a690` foundation CI initially fails one of 168 Python controls because
an old assertion expects six source files after four bootstrap-support files
were added. Native selection stops at the same prerequisite before it runs.
The narrow correction now requires the exact expanded source sets; its separate
pinned-JDK local replay passes **168/168**. An earlier local attempt ran 154
controls but could not set up 14 JDK controls because Java was absent from PATH;
that attempt remains a separate result. See the
[original CI and correction record](verification/alpha2-foundation-source-inventory-998a690.json).

All seven original `998a690` shared positive journeys still fail in Discovery,
with zero returned checkpoints. Destruction and Iron Body expire at their
mechanic objectives. Frost, Evolution, Creation and Void lose the original
Survival actor. Plague expires at 1/2 objectives. CI's Plague inventory is also
**2/4**, but passes the reused-source negative and stops the reentrant negative
before its fatal input. This differs from the local b5 run; their component
passes must not be combined into an invented complete run. All seven original
inventories and their 37 source hashes are retained in the
[complete shared CI record](verification/alpha2-shared-998a690-original.json).

The complete original `998a690` Last Judgment inventory is **30/32 passed,
two failed**, with zero errors or skips and all 25 prepared source hashes
verified. Standalone paid Partial and its returned Authority controls now pass.
Both longer continuations fail Gate coordination; no Complete, Beyond or Divine
campaign is qualified. See the
[complete current Last Judgment record](verification/alpha2-last-judgment-998a690-original.json).

The current Last Judgment pilot candidate requests the two-target Gate
achievement before territorial practice. Original `998a690` observations show
both guards already dead in phase 2, leaving only the boss for the distinct-target
Gate requirement in phase 3. The narrow change swaps those two pilot stages;
production requirements, original bodies, output, costs, cooldowns and timing
bounds remain. Native acceptance is pending. See the
[source-bound candidate and original obstruction](verification/alpha2-last-judgment-gate-order-candidate-20261212.json).

### Earlier confirmed native settings and baseline

The original Plague replay on local `a84b3ae89b6d065834c9559cf66ae848ad730f7a`,
tree `93baf6009aeb10243826216c53f103ca7581b1cf`, confirms configured and actual
native view/simulation distances **10/10**. The original neighboring guards
now tick. The distinct-source negative clears them, reaches the original
Cerberus body and performs its intended unpaid fatal input at driver age 1,760.
Its bounded observation confirms one nested physical death followed by a second
native notification when the outer hurt resumes on the already-dead body.
The old fixture overwrites the original nested event and incorrectly requires
one notification. That assertion still fails before its original no-credit
checks, so no paid-fatal negative pass is claimed.

The complete inventory remains **1/4 passed, three failed**, zero errors/skips;
Java exits 3 and Gradle exits 1. Positive and reused-source cases both still
expire at age 662 with only the infection objective, without the required
same-target Brood assist. All 37 source hashes match the clean tested source.
All three original S admissions pass the new strict schema-2 host validation,
with actual native ranks, conserved finite points and unchanged resources.
See the [complete a84 original record](verification/alpha2-plague-a84b3ae-original.json).
The combined build on that source passes in 22 seconds with 320 holders and
fresh configured GameTest compilation; its JVM task is **up to date**, not a
new 1,868-case execution. The 15 focused host/evidence checks actually run and
pass. See the [build record](verification/alpha2-build-a84b3ae-original.json).

At uploaded `19a8cf7`, the full native-class regression is **1,290/1,291 passed**;
Frost now passes in that full run, while native NPC tournament damage fails.
The separate powers configuration has the same 1,291 case identities but fails
Wind instead; legacy-wallet configuration is **1,410/1,411**, also failing Wind.
These are separate outcomes. Alpha 1's 170 focused legacy class cases pass,
while its normal native component inventory is **77/78**, with a 500-tick
civilian-walking timeout. Rendered and installed Alpha 1 jobs pass. See the
[configuration-specific original baseline](verification/alpha2-baseline-19a8cf7-original.json).

The completed `19a8cf7` Sans workflow passes eight of nine jobs. Its actual first
Job journey still fails: the native actor dies with 7,700 MP retained and 45
original enemies alive in the final periodic observation. The new movement
trace records that all 16 sampled straight prefixes reached the clearance-gain
stop at one sampled moment. Those finite samples do not prove that no supported
escape route exists. No replacement planner or completed Job claim follows
from this diagnosis. See the [current original First Job record](verification/alpha2-first-job-19a8cf7-original.json).

### Pre-correction native evidence

Uploaded `19a8cf7342aacaa112defaa7c7b28eeac18b3b3c` has tree
`a8b8b7e05b97ef8df60f8241612a93eff1533588`, identical to local `b1d81e7`.
Its Alpha 2 foundation, controlled progression/Authority and native Monarch
selection jobs pass. All seven original shared journeys still fail. The
complete Last Judgment inventory is **29/32 passed, three failed**, with no
errors or skips. Home relogin and the prior Partial-prerequisite JOIN failure
now pass, but the standalone paid Partial case fails at its original 6,000-tick
limit with its boss still alive. The longer continuation stops at returned
Authority probe step 3; the other Complete case stops at Gate coordination in
phase 3. Neither reaches the earlier phase-5 stall, so this run does not resolve
that older failure. A separate continuation records a real paid fatal and saved
Partial return; it does not substitute for the failing standalone case. See the
[complete original Last Judgment record](verification/alpha2-last-judgment-19a8cf7-original.json).

The same uploaded Plague inventory is **1/4 passed, three failed**. Its
reused-source negative encounters a legitimate public A estimate of an actual
native S gate, while the distinct-source negative reaches the boss and then
fails its original native-death event guard. Frost is **1/2 passed** and its
positive still expires at the original encounter bound. These original results
are retained in the [Plague/Frost CI record](verification/alpha2-shared-19a8cf7-plague-frost-original.json).

The complete diagnostic replay at local `6a8891361dcee2e79316939a3957f4a2dd74489e`,
tree `6d78e0d9c7ee22a80c1e79e27d0b7aecd224f7c1`, is also **1/4 passed, three
failed**, with every original case present, Java exit 3 and Gradle launcher
exit 1. All 33 prepared source hashes match the clean worktree and committed
blobs. Its new read-only observations establish an actual bootstrap defect:
the native test server reports view and simulation distances **0**, and original
nearby guards in adjoining chunks remain loaded and tracked but do not tick.
In the reentrant negative, the last guard's body counter stays at 654 and its
hurt/immunity timers remain 10/20 while the actor advances to 18,027 ticks.
The original 18,000-tick encounter then expires. Both other expedition cases
fail same-target brood assistance at 1/2 goals. The positive infected target
itself does tick, so the frozen-neighbor observation does not establish the
cause of every failed brood interaction. See the
[complete diagnostic record](verification/alpha2-plague-6a88913-retry-original.json).

The earlier attempt on that same `6a88913` source exited Java 137 before the
first batch and produced no XML or actor observations. Its cause is not proved;
it remains an inconclusive process termination, separate from the completed
retry. See the [original termination record](verification/alpha2-plague-6a88913-137-original.json).

The continued admission corrections now distinguish authoritative native gate
rank from the deliberately provisional public estimate for S and GOD entry.
The raw display is retained, with the original native power, licence, finite
point bank, resource and input requirements. The S evidence schema rejects a
counterfeit actual A/public S gate. A separate bounded death-sequence diagnostic
retains the original negative assertions while recording nested and outer
native notifications. None of these changes establishes a new earned journey.
The next bootstrap correction applies the existing native server properties
before levels are created; it must receive its own original native replay.

### Earlier local build verification

Local `505cf8d6c3d8acc85c62c65bacb5a1a48c5a1ef2`, tree
`8738a9b9004118513e66cb0a62561d82a5532344`, passed the combined production,
client and configured GameTest build with 320 linked holders. Its JVM test
task actually ran: 392 XML suites contain **1,868 passed tests**, with zero
failures, errors or skips. The complete earlier Python run on `736de51`
passed **2,094 checks**; that result retains its earlier source identity.
See the [505 build summary](verification/alpha2-build-505cf8d-summary.json)
and [736 build and host record](verification/alpha2-build-host-736de51-original.json).

The complete original Plague replay on that `505cf8d` source is **one pass and
three failures**, with all four cases present. All three expedition actors
now have observed native connection ticking, full attack recharge after the
original warmup, and eight actual conserved S-entry inputs. No custody-refusal
diagnostic appears. The positive instead fails Discovery's same-target
**brood assistance** objective at driver age 662: 1/2 goals, three paid casts
and 5,130 MP spent. Infection spread belongs to a later sequence and is not
the failed Discovery objective. Both fatal-source negatives reach 2/2 goals,
then expire at the original 18,000-tick encounter bound before their intended
fault injection. The native-job admission negative passes. There is no
returned Discovery, earned Authority or God continuation. The original Java
process exits 3; the Gradle launcher exits 1. All 33 recorded source files
match the unchanged clean source and committed blobs. See the
[complete 505 original record](verification/alpha2-plague-505cf8d-original.json).

The focused original Frost/tournament replay on local `736de51` passed **2/2**,
with zero failed, erroneous or skipped cases and unchanged source and original
evidence. This verifies the stationary Frost fixture correction in the selected
run. Tournament damage has passed in isolation before and still failed in a
full run, so the full 1,291-case regression remains unqualified. See the
[original two-case record](verification/alpha2-frost-tournament-736de51-original.json).

The earlier complete original Plague replay on `c4bba877` is **one pass and three
failures**, with all four cases present. The native Java process exits 3;
the Gradle launcher exits 1. Its original source files remained unchanged.
The distinct gallery sites resolve the prior overlap. The positive performs
the eight actual S-entry Strength inputs, completes 2/2 personal mechanics,
then times out at the unchanged encounter bound with an ordinary guard alive,
11 paid casts, 18,810 MP spent and 190 MP remaining. It earns no returned
Discovery or God progress. The reused-source negative loses its currently
loaded chunk three ticks after ARM while the other recorded custody facts
still match. The distinct-source negative instead receives legitimate native
National recognition during setup and fails the original pre-recognition
S-entry assertion. Neither reaches its intended adversarial fatal input.
The native-job admission negative passes. See the
[complete original Plague record](verification/alpha2-plague-c4bba87-original.json).

The earlier `736de51` replay remains a stopped run: one completed failed case
and three unqualified cases. Its positive failed before combat with an
unresolved custody predicate; a subsequent negative had overlapping original
destination geometry. The later observed chunk failure does not retroactively
prove the earlier positive's cause. See the
[original stopped record](verification/alpha2-plague-736de51-stopped-original.json).

The uploaded `61e9fb3` foundation also passes its actual installed build,
two separate native JVMs saving/reopening the same new world, and all three
mismatched-profile refusal controls. Its original 392 JVM XML files contain
1,868 tests with zero failures, errors or skips. This does not qualify natural
Survival, rendered play or the advanced campaign. See the
[original installed foundation record](verification/alpha2-foundation-61e9fb3-original.json).

### Earlier original replays and continued candidates

The uploaded checkpoint `61e9fb3e4ac7fc2b885c8ca689019c01987d5a70` has tree
`80e4ee81bb058da5fabaa1c9be68cc6b80c0dd8d`, identical to local
`011c998037258a9abdfec9386b41f839f15cb948`. CI's actual PR merge
`4f76d01a61d0a142ad77ca391a4c929d7379a80e` has that same tree. Its complete
original native regression is **1,289/1,291 passed, two failed**, no errors or
skips. The Sans menu, preserved research warnings and Wind case pass in this
full run. Autonomous tournament damage and earned Frost progression fail;
neither is hidden by the separate seven-case diagnostic pass. See the
[original full regression](verification/alpha2-class-61e9fb3-original.json) and
[seven-case original subset](verification/alpha2-regression-diagnostic-20261211.json).

The complete `61e9fb3` Last Judgment inventory is **28/32 passed, four failed**,
with zero errors or skips. The actual paid Last Judge defeat and durable
return granting Partial pass again. Eye, exposed charge, the earlier unpaid
fatal control and absent-player Home now pass in this full run. Both long
completion cases still stop in phase 5 before the qualifying dungeon clear;
the relogin Home setup times out, and the Partial-prerequisite negative fails
before combat. No Complete/Beyond/Divine campaign is qualified. See the
[latest original 32-case record](verification/alpha2-last-judgment-61e9fb3-original.json).
The earlier [25/32 record](verification/alpha2-last-judgment-eef920d-original.json)
remains historical evidence and is not replaced with isolated subset passes.

The next candidates prepare the Home fixture's already-declared FULL terrain,
wait for both original child cooldowns before deploying a finite Judgment Gate,
and steer the test pilot around actually published charge corridors. Original
Eye refusal packets and bounded tournament decision state are retained for
diagnosis. These candidates do not establish new native passes.

The continued shared-Monarch source also binds the five previously unsupported
player Manifestations to their own actual paid mana receipts, preserving the
existing Frost/Iron owners. The original shared test actor now opts into the
server's native connection loop so ordinary player ticks and attack recharge
can run. The combat pilot is unchanged. Entry waits for native entity-ticking
readiness before its first ARM, and a bounded delay before actor construction
isolates the original ordinary-S entry check from legitimate periodic National
recognition. The `505cf8d` replay above observes the actual native player loop
and ordinary-S admission, but still fails the journey and both fatal controls.
No correction supplies a completed journey or changes the original enemies,
resources, combat guards or deadlines. Bounded Last Judgment refusal observations use a
pure saved-deadline read rather than an observational native getter that also
removes expired metadata.

The following Last Judgment fixture correction also enrolls its connected
original body and distinct Home relogin body in the native connection loop,
while retaining deliberate absent-player intervals and original cleanup. It
does not establish the cause or resolution of the prior phase-5, Home or JOIN
failures and requires its own original native inventory replay.

The later GOD power assessment is conditional: actual native National
recognition requires 139,500 power, versus 189,000 without that recognition.
The original continuation permits legitimate National recognition. The earlier
unconditional 189,000 assessment was incorrect. Neither the eventual surviving
Divine actor's power nor successful GOD entry has been observed. See the
[corrected source-bound development assessment](alpha2/shared-monarch-god-readiness-development.md).

The first Job replay at local 011c998 **still fails**. Its native seed passes;
the adopted actor dies at player tick 2,775 with 1,640 MP and 27 original enemies
alive. It performs 116 native basic inputs, 13 paid projectiles, nine paid domains
and 152 useful paid outcomes totaling 1,137.795996 damage. The corrected planner
produces a collision-checked first connector from its actual position, but that
is not a quest victory, six-chamber completion or reopened pass. See the
[original failed replay](verification/alpha2-first-job-011c998-original.json).

The Plague replay on that same source completes all four original cases:
**one passed, three failed**. The admission negative passes; the three S-route
cases stop at the original S solo requirement, with power 40,910 against 42,000
and the declared 390 points unspent. No fight or returned Authority is completed.
The bounded failure checkpoint is preserved in the
[original Plague record](verification/alpha2-plague-011c998-original.json).
The next controller spends only that existing bank through normal native
Strength-button inputs, stopping at the first actual qualifying snapshot.
The later 736de51 replay above verifies those actual inputs but still fails
the expedition; the much larger later God-readiness gap remains.

### Continued implementation and original native observations

The completed local utility replay at
`aa526bf50822957cb76219101c6f573963300a3f` passes **all five original selected
cases together**, zero failures/skips, native process exit 0. Eye pays 100 MP,
observes five windows over 100 native ticks and a real 13.5-damage paid Gaster
hit; dismissal and free Mana Sense preserve payment/cooldown ownership.
Break-Free pays both original 200-MP costs while preserving the independently
replaced 440-MP control. Copied/unfunded input refusal and the actual fresh
Alpha 2 profile also pass. This is a controlled utility subset, not the full
32-case inventory or an earned campaign. See the
[original five-case result](verification/alpha2-utility-aa526bf-original.json).

The eef920d CI full native class regression completed **1,287/1,291 passed**,
with four failures and zero missing original cases. Twenty of the previous
22 failures now pass. Three remaining issues have narrow new candidates:
the 73-root menu roster, preserved research warnings below the active Job
threshold, and ordinary gravity in the autonomous tournament fixture.
The Wind family fixture's missing native movement token is being diagnosed;
its production movement/cast gates are unchanged. These new candidates still
need their own native replay. The exact 170-case class component and all 22
configured Monarch selection components pass on eef920d.

Shared Frost CI on eef920d instead crashed on a fixture assertion before XML:
real native login had restored Creative mode before the negative actor's
protected selection. Its candidate explicitly restores the declared paying
Survival actor and preserves original assertions as failed GameTests so a
failure cannot erase the rest of the native inventory. Production selection,
claims, starting resources and earned Authority are unchanged.

The startup/packaging correction is uploaded as
`eef920de6cd64a2dee6a3aa27c4891e1daf0b337`, tree
`fac82cf96bb543877b91f0d8141241183e24a924`, identical to local
`d9524f6d71dd5044ab959e1dc98cbd421845658e`. The combined production/client/
GameTest build and strict inspection of the actual `0.8.0-alpha.1` JAR pass.
The candidate remains **prepared, not accepted**. The subsequent full Python
replay at `bc43a1a138cd1716297e16e2e71010153f251c07` passes all **2,051**
tests in 134.144 seconds; this does not relabel the earlier three-error run.

On eef920d, CI's controlled progression/Authority component passes. Its
focused rendered class job passes 127 checks and eight frames, including native
class screens and save/rejoin. The latter ran PR merge source
`e5915b48a8b88c2c7d10bca3928dab91f97d8f2b`; its tree exactly matches eef920d.
These narrower results do not certify the pending full regression/campaign.

The third local five-case utility diagnosis at bc43a1a was terminated with
native Java exit 137 before producing XML or a completed case result. Its
host fails for missing XML. It is inconclusive about Eye and Break-Free;
no result from an earlier source substitutes for this missing run. Original
logs/runtime are retained. A retry uses a smaller explicit local heap after
removing only clean, recreatable temporary code checkouts.

The continued source was uploaded as `2b41c662073b10b8d32fcc8715e95fa2738c58d4`,
tree `234190aa06e84a6afefb82794f8e49c59260b774`, identical to local
`fbab9aef86fde44087871bd4ad9bc1a21cfe664d`. Its combined local build passed
production, client and GameTest compilation and 1,868 JVM tests in 392 classes,
with zero failures/errors/skips. Hosted foundation build also passed, then
candidate preparation failed because the common mixin resource was 4,118 bytes,
above the original 4,096-byte limit. Formatting alone now reduces it to 3,662
bytes, preserving ordered JSON identity and all original size/content guards.

The first local shared Plague run on that exact tree failed before any native
case: Frost's compatibility hook required a debug local name absent from the
production class. Type-based original-body capture replaces that name without
weakening its mandatory injection or source checks. The following source
`8b08366bbdacd794d569ab5986d408ca11890038` starts the native server and completes
the first Job seed stage successfully. Its actual first Job combat still
**fails**: the actor dies at player tick 2,565 with 4,790 MP, after eight paid
projectiles, nine domains, 98 basics and 113 useful paid outcomes totaling
806.246 damage. No Igris victory, ranged chambers or reopened pass is claimed.
See the [startup record](verification/alpha2-fbab9ae-shared-startup-original.json)
and [subsequent first Job record](verification/alpha2-first-job-8b08366-original.json).

Independent review also found that the declared level-150 shared component
does not yet establish native God-gate strength. Earned Divine and ordinary
native entry readiness remain separate requirements. No seeded upgrade,
permit or relaxed admission substitutes for that missing progression proof.

The continued source adds the shared earned endgame for Destruction, Frost,
Evolution, Plague, Iron Body, Creation and Void. Their native jobs, resources,
research and claims retain their existing owners. The new route observes an
actual solo S-rank expedition, reserves one matching physical Fragment after
the original boss defeat and saved return, consumes that same Fragment for
attunement, and records exact-parent Partial, Complete and Divine trials.
Shadow and Judgment retain their own progression. This implementation still
requires its seven positive native journeys; source integration does not
certify their completion.

Earned Divine compatibility is scoped to actual original native attacks and
paid Monarch sources against the donor's protected God body. It neither grants
Shadow identity nor supplies a maximum-health damage floor. The planned native
continuations must prove real ward-preserving damage, paid-source custody and
replay refusal; that narrower combat proof cannot be reported as a God victory.

The continuation also repairs boss tracking admission after native insertion,
the returned Partial check during dimension travel, manual Reflex's separate
Intermediate qualification, retained NPC mastery-cap admission, and several
native fixtures that observed the wrong class, item or preparation state.
These changes require combined current-source regression results.

The earlier completed first Job replay at
`5aca41476f043088dff287cf8260a598c70c78fa` **failed**. The actual seed process
passed; the adopted Survival actor died before Igris and the six ranged
chambers. It retained 7,650 MP after 101 native basic inputs, one paid class
projectile and ten paid domains. Its 106 observed paid useful outcomes caused
766.418 damage; 30 original enemies remained in the final observation. No
reopened stage ran. Prior seed resources remain an explicit controlled start,
not earned ordinary-play evidence.

The two earlier separate five-case utility diagnostics each finished **4 passed,
1 failed, zero skipped**. At `695998b0`, awakened Eye passed its five real paid
samples and native Gaster hit, while break-free exposed an incorrectly zeroed
native mana capacity in its opponent fixture. At `3becb85d`, the corrected
break-free case passed both actual 200-MP releases and the stale-control
protection; Eye instead failed its first scene-dependent visible-hostile
sample. Bounded observations were added for the next Eye replay. These runs
cannot be combined into a passing suite or a 32-case Last Judgment acceptance.
The [original continuation record](verification/alpha2-continuation-original-20261211.json)
retains actual source identities, cases, process results and evidence hashes.

The original 32-case Last Judgment run at `aed34723` was interrupted before its
final XML/result. Its partial observations include successful original paid
Partial/return and home/relogin cases, but are not a completed inventory.
Current full Last Judgment, first Job, shared Monarch journeys, native class
regressions, rendered controls and ordinary Survival acceptance remain open.

The earlier original uploaded CI source
`5200da5fe8c46d05ffef12bbc21da7585e6a705e`, tree
`7296be45e43e92269932ff0f42250df84a28a44d` (identical to local
`e2ae4b21d87885bcde431e04f2c34b7b33ed60f4`). It passes all 39 controlled
progression/Authority components, all 22 configured native Monarch acquisition
cases, the foundation job, all 46 original Sans components, and the beginner,
advanced, gravity, lifecycle and post-Job learning journeys. Its Last Judge,
first Job and melee jobs fail. Original failures are preserved in
[the source-bound evidence record](verification/alpha2-ci-5200-original.json).

The uploaded continuation `c4f34a8416551eb38521ca7337ff51aec7b8bddc`, tree
`17ea5477f9a2ee0fe2bcbeb6b2a4905e5bc0fc22`, is identical to local
`59423874ddc961aa582625fe3ffef15dfab303de`. Its foundation, all 22 configured
Monarch acquisition cases, all 39 controlled progression/Authority cases, all
46 original Sans components and the melee, beginner, advanced, gravity,
lifecycle and post-Job learning journeys pass. The actual first Job and Last
Judgment jobs fail. The original Last Judgment inventory is **20/25 passed,
five failed, zero skipped, native process exit 1**. All three dedicated Flight
cases pass. Its evasion, Partial and Complete holders fail before real combat
at the original combined observation/permit gate; two home cases time out.
Original artifact, XML and console hashes are retained in the
[source-bound c4f record](verification/alpha2-ci-c4f-original.json).
It adds genuine Complete-achievement ownership, Karma/Final Verdict, bounded
home custody, Manifestation action benefits, paid personal Flight, presence
preferences and original visible mana-sense input. It declares 25 native cases,
including three dedicated Flight cases; those three did not run in the earlier
22-case source below.

The earlier local checkpoint `03667ce67b652adc37cda3745104b90b8bc8e18a`
compiles production, client and configured GameTest sources and passes 1,810 JVM
cases with no failures/errors/skips. Its original native run finished **19/22
passed, three failed, zero skipped, process exit 1**. The original source-bound
[record and hashes](verification/alpha2-native-03667ce6-original.json) are retained.
Both actual boss damage/evasion cases, all four Low Manifestation benefits,
both Karma controls and the unloaded-home/relogin return case pass. The Complete
holder genuinely defeats Last Judge and returns with Partial, but then its
prerequisite Domain probe is below the original world boundary and is legally
refused. Complete achievements and Final Verdict have therefore not been
exercised by that run. The separate paid-victory case fails during initial
observation admission before combat; the other home case times out before its
own setup/admission. None of these failures is recast as a passed encounter.

The local checkpoint `2fceccdd8d23e29371c01d96baec7160a30eb6d9`, tree
`02dbf1ba5ef5830379f51509218a587443172794`, compiles production, client and
configured GameTest sources and passes **1,846 JVM tests, zero
failures/errors/skips**. Its original native run finished **21/25 passed,
four failed, zero skipped, native process exit 1**; the
[source-bound original record](verification/alpha2-native-2fceccdd-original.json)
retains every case and hash. It adds the actual Beyond the Sovereign and Divine
coordinators, fixed original opponents, immutable exact-parent history, useful
paid technique/evasion/fatal evidence and durable native return receipts. Only
those returned descendants project Transcendent/Divine capacity and display
titles over the unchanged native Soul Warden identity. Those coordinators have
not yet completed an actual native campaign. Three dedicated later-trial cases
and four paid-utility cases now extend the required inventory to 32, retaining
all 25 original case identities and the independent 46-case Sans inventory.
Two disposable
probe corrections/diagnostics preserve the original admission and assertions;
no native enemy, resource, deadline or custody predicate is relaxed.

At 2fce, the same Complete holder genuinely defeats Last Judge, returns with
Partial and passes the paid Medium/Domain/Gate checks, then the original C-Rank
dungeon refuses entry because its historical registration is E and it has no
credits. The prepared component start explicitly obtains its historical C
license through the pinned native owner before any Last Judge admission;
ordinary solo/permit admission and exact no-debit checks remain. The separate
Partial holder performs real paid combat but exceeds its unchanged 6,000-tick
test deadline. The evasion holder's original subscription opens, then its
post-join BossPermit gate refuses; current diagnostics preserve that guard.
The home/relogin case passes with two existing saved chunks loaded, zero new
generation and no retained home tickets. The other home case completes its
original return and releases its tickets, then waits on ordinary unload. Its
prepared test-client correction supplies the missing normal movement packet
after its existing teleport acknowledgement so native player tracking follows
the actual body; the original unload assertion and deadline remain unchanged.

Complete uses the original returned Partial parent, three distinct useful paid
techniques in an actual native dungeon, an original paid fatal boss outcome,
actual native clear and matching player/world save receipts. Final Verdict
consumes genuine bounded Karma once, pays the original positive high cost,
charges 12 native ticks and retains its native 2,400-tick cooldown. These are
implemented candidates; the full positive Complete→Verdict native sequence is
not yet accepted. Native flight uses the original movement attribute/inputs,
prepaid speed and one real upkeep debit per 20 ticks; its speed/height bounds are
provisional. The c4f original dedicated movement/upkeep/cleanup cases pass;
rendered controls and ordinary campaign balance remain unqualified.

Last Judge at 5200 is 7/12 passed and 5 failed, zero skipped, native process exit 1.
The current configured-world dimension/profile assertion passes. The positive
fight and both boss-combat checks time out; two lifecycle/death controls fail
return assertions. Read-only phase/body/resource traces now distinguish the
unchanged initialization refusals before another original-source replay. No
boss behavior or deadline was weakened in response to these failures.

The actual first Job pilot at 5200 dies near native tick 1,870. It has 101 observed
paid useful outcomes totaling about 868.43 damage, 14 native recorded kills and
110 MP remaining. It has not defeated Igris or entered/completed the six ranged
chambers. The original 0/50 advancement counter starts after Igris; it does not
mean the actor killed no enemies. The next input candidate reserves an actual
ready domain quote before optional projectiles and retains a safe walking
heading across waypoints. This is a pilot strategy change, not an established
production bug fix. In the melee journey both original paid dodges and disabled
defense controls pass; reopen fails a later ordinary Bone/mastery-hit proof.
That input now selects the unlocked WHITE/BARRAGE settings and records the
actual primitive, preserving damage, movement, payment and mastery assertions.
All 210 existing Python journey controls remain, with 28 new controls passing
in c4f's source. Its actual melee journey now passes.

The c4f first Job still dies at native tick 2,707. Its retained doorway-mining
input continues while an exact original hostile is visible 1.023 blocks away
at tick 2,688, suppressing combat until death. The prepared input correction
sends the normal `ABORT_DESTROY_BLOCK` packet and releases only that stale
mining/path state. The abort requires unchanged block, position, health and
mana. It changes no native cost, resource, enemy, deadline or quest assertion.
The three journey files pass 258 Python evidence controls, including all 238
previous cases and 20 added controls; a completed first Job remains unproven.

The c4f broader rendered client reaches the public NPC presentation fixture
but times out. The original screenshot contains four actual rendered hunters
and their new public `Trained Fighter` labels. Its fixture still expects the
older exact label suffix and pre-adoption growth record. The correction must
wait for actual native policy adoption and verify the exact current public
label, skin and full saved growth; it cannot seed adoption or relax equality.

Beyond the Sovereign and earned Divine have an unqualified implementation
candidate. Paid awakened Eye and break-free compile and each has an original
individual native pass, but their current combined utility inventory still
requires a completed passing replay. Wider nine-Monarch
balance and full rendered/ordinary Survival acceptance remain qualification
work. The current
presence preference changes only the existing visible mana signal; it neither
hides physical attacks nor erases an actual witness or native identity record.
No merge, public release, installation activation or user-save conversion is
performed by these development checkpoints.

## Current utility build and shared endgame gaps

The subsequent local source `65d7b2427ed408f80495ec2ccc985f2ad658792e`
compiles production, client and all configured GameTest holders and passes
**1,857 JVM tests, zero failures/errors/skips**. This includes the two new paid
utilities and original 32-case inventory; the focused native startup diagnostic
is not a full-inventory acceptance run. The first combined Python run preserved
three failures: an incomplete design inventory and two legacy-gallery
classification expectations. The correction retains all original 160 native
player admissions, 156 paid rendered cases and 176 retired denials, and adds two
mandatory real legacy-mode denials for the adopted-only utilities. Its 181
focused parser/content controls pass. Its Java collectors require a new
current-source build and native/rendered run.

A separate breadth audit found the implementation gap described below. Seven
non-Shadow, non-Judgment player Monarchs have core kits and outcome-based
specializations, but that audited source had no playable attunement or
later-trial writer. Its distinct earned God qualification was also absent.
Native Shadow retains its original progression; Judgment uses the separate
returned history implemented here. The donor God combat boundary remains
Shadow-specific and cannot be widened by granting Shadow identity, heart flags,
invulnerability or a percentage-of-maximum-health damage floor. A scoped
compatibility owner and shared native trial implementation are now integrated
as described above; they are not qualified by those older test results.

The existing exceptional matching-fragment roll alone is not a practical
pre-God progression route. The selected implementation direction is one matching
first fragment from a genuine native S-rank expedition with useful paid kit
outcomes, original boss death, completed instance and durable return. This must
remain once-per-original-holder and replay-safe; the existing additional-loot
roll and physical custody/trade rules remain separate. This is an implementation
decision under the Alpha 2 task, not a claimed earlier user-specified reward rule.
The new path now has the implementation above; native acceptance remains open.

New NPC Monarch acquisition remains explicitly closed in Alpha 2, and the new
wheel still adapts only Judgment. Existing native skills, Sovereigns and original
NPC careers remain present. Broader army development, shared controls, the
remaining player campaigns, equal-development balance and ordinary Survival
acceptance must not be described as complete by the selector or JVM passes.

## Authoritative design and selected source

The newer [consolidated ranged specification](SANS_RANGED_REDESIGN_SPEC.md),
from `development/sans-ranged-redesign-20261210` at
`af2f6ca6f898b97c5daee42a0d31050cc422ebbf`, supersedes the older ten-group
Sans V2 proposal where they differ. It does not authorize a second character,
XP, mana, inventory or claim owner. Sans is Judgment within the nine Monarchs.

The four major trials are the six-chamber Job Change, The Last Judgment,
Beyond the Sovereign and earned God qualification. The Last Judgment grants
initial/Partial Authority. Complete Authority follows legitimate later
achievements, before Beyond the Sovereign; it is not a fifth major trial.
The original full design and its 71-root compatibility inventory are retained,
including requirements that are not implemented yet.

| Reviewed source | Selected integration |
| --- | --- |
| Ranged redesign `af2f6ca6f898b97c5daee42a0d31050cc422ebbf` | Shared numerical progression, native resource guards, ranged controllers, controls/rendering, versioned custody and original component evidence. |
| Monarch progression PR #318, `ab30223574cd3e65a75ed85fa056beb618b764ce` | Physical Authority Fragment discovery, custody, original-finder disclosure and durable transaction records, adapted to current owners. |
| Earlier PR #196, `e0115e0efe2bd53c6899655f4cf84148a2888292` | Reviewed; the older God journal and incompatible stage order are not activated. |
| Earlier PR #205, `74dc3791872db3564f1394d2f32d61771326c15b` | Reviewed; not wholesale merged over the newer ranged design or current native classes. |

## Implemented components and their limits

| Area | Current implementation | Acceptance still required |
| --- | --- | --- |
| Alpha 2 world identity | Exact new-world-only profile, same-profile reopen, cross-profile refusal and original saved-data ownership. Installed production evidence at `0c96e7f5` proves fresh schema 2/shared 1/ranged 1, unchanged policy bytes after restart, and refusal under Alpha 1/legacy/unknown profiles. Missing metadata in existing worlds cannot silently adopt the redesign. | Ordinary campaign and client acceptance; the installed foundation does not prove advanced gameplay. |
| Advanced numerical progression | Bounded native level batching, exact raw stat ownership, projected native outputs and checked mana payments. Legacy behavior remains gated separately. All 31 native progression cases pass in the controlled component run. | Campaign-level resource/balance comparisons. Numerical stress tests alone do not qualify endgame gameplay. |
| Ranged core | Paid Gaster and Bone controllers, four gravity actions, Shortcut/evasion, shared capacity/work/resource planning, preferences and input transport. All 46 declared native components pass; advanced combat, gravity and lifecycle journeys also pass on the second uploaded source. Corrected beginner combat passes at `aacffa31`; learning and actual melee pass at `bcf48ec7`. Historical roots and current class admission are retained. | Combined latest-source qualification, rendered controls and ordinary play. |
| Job Change | Private, body/arena/journal-scoped five-root loan adapts the ranged trial to current native classes. Original skill/slot custody is retained; original selection and one-use claim remain authoritative. | Prove the original Igris prerequisites, all six actual chambers, legitimate final claim and return/restart custody. The strict native-job journey is restored to CI; implementation is not a passed journey. |
| Authority Fragments | Native exceptional-boss discovery is Alpha 2-only; original finder, physical item, player/NPC Commerce custody, save/readback, replay recovery and privacy-aware public disclosure are integrated. All eight controlled custody/profile cases pass. | Natural discovery and an earned trial owner. The controlled custody cases explicitly use synthetic starting provenance. |
| Authority/God progression | The actual Last Judge coordinator, fixed vulnerable boss, finite paid attack reserve, private original-body evidence and durable player/world return journal are implemented. Only a qualifying paid fatal hit and completed original return can expose Partial Authority. | Native encounter and home-return qualification; real Complete portfolio/clear/receipt qualification. Beyond the Sovereign and Divine have compiled original-owner coordinators and still require actual campaign qualification. |
| Manifestation/domain/ultimates | Paid adaptive Low/Medium/Full rules, non-stacking damage/capacity/gravity/control resistance, anchored radius16 Partial Domain, radius32 finite Gate invoking the original paid Gaster/Bone roots. Real returned Partial permits Medium/Domain/Gate; Full remains inaccessible without real Complete qualification. Due upkeep runs before dependent world entities. No additional regeneration is added. | The expanded actual-Alpha2 encounter inventory must pass, including original paid territory/child damage, Complete→Verdict, Karma, Manifestation action benefits and return custody. Later trials, the prepared paid awakened Eye/break-free and rendered/balance evidence remain unqualified. |
| Nine Monarchs | The development candidate now admits all nine through their original guarded native selection/claim owners. Seven original selectors plus existing-owner and Shadow controls pass in the isolated22-case candidate at85f0be72. Judgment retains its earned returned Job-certificate gate. Existing historical owners are preserved. | Combined latest-source qualification, strict Judgment campaign acceptance, Authority/endgame integration and equal-development comparisons. New NPC ascension remains closed. The controlled selection starts are not naturally earned campaigns. |

## Evidence boundaries

The local integrated production, GameTest and client fixtures compile. The
corrected complete JVM suite passed **1,732 tests, zero failures/errors/skips**.
The complete Python suite passed **1,872 tests** after the exact first-party
Fragment asset inventory was extended and the required JDK was selected.
The initial strict civic size expectation was updated by exactly `4096 * 144`
bytes for the new bounded disclosure receipts; the existing 64 MiB limit remains
unchanged. After resolving the initial launcher-dependency connection failure,
the complete `:build` succeeded, including the original isolated linkage check
for 277 GameTest holders. This is build evidence, not native gameplay execution.

The original numerical probes completed 46,129 progression-rule checks,
621,132 stat-channel checks and 56,038 level-batch checks. These remain pure
component results. Local original logs are retained outside the repository;
the workflows retain original source-bound XML, console logs and native receipts.
Use the actual workflow source SHA and artifact hashes for acceptance.

The first local source passed all **39 native progression/Authority cases**.
Its original Sans component run passed 36 of 40, and its post-Job melee journey
failed the exact learned-list preservation assertion before combat. Those
failures are retained. The continuation restores the missing native regeneration
observer and adapts unlawful historical fixture assignments to actual native
classes without changing their cleanup, payment or ownership assertions.

The Sans workflow separates components, post-Job migration and the actual native
Job journey. It retains all original **40** case identities plus **six** declared
loan/Manifestation/journal-bound cases in `docs/alpha2/sans-native-inventory.json`. Its
controlled post-Job learning scenario cannot replace a completed native Job
campaign. The old independent-family pre-Job `learning` dispatcher remains
refused; the current native class owner and temporary Job kit determine actual
admission. The adapted `native-job` dispatcher requires original quest combat,
all six chambers and the native claim; it is not accepted until those pass.
Original Python evidence controls remain required.

The continuation's full build, production/GameTest/client compilation and
280-holder linkage check passed; its **1,739 JVM cases** passed with no
failures/errors/skips. Forty packaging regression cases also passed. The actual
22,389,429-byte development JAR passed the production archive/provider inspector.
The archive cap changed from 21 to a bounded 22 MiB to accommodate owned Alpha 2
code, and the exact new `Monarch-Original.txt` notice is admitted. The independent
100 MiB expanded-size, 10,000-entry, 4 KiB mixin and original provider/content
checks remain unchanged. This corrects the first uploaded source's candidate
packaging failure; it is not a waiver of gameplay checks.

The first uploaded broader native suite retained every old case and reported
1,274 cases / 29 failures, versus 1,196 / 23 at the Alpha 1 overhaul baseline.
Twenty-two baseline failures recurred. New failures included the four fixture/
recovery issues above and a real legacy Last Breath regression: qualification
incorrectly required `isAlive` inside the actual lethal event. The continuation
adds a terminal-event-only qualification path that retains policy, native class,
mastery, suppression, retirement and session checks, then the existing exact
payment/cooldown guard. Its original native regression and the original monster
cue-learning case pass in focused runs at `4eaa`. The wind NPC case fails both
`4eaa` and the unchanged Alpha 1 `b02eee44` baseline with the same native cast
window assertion; this focused failure is preexisting. Full-source and rendered
acceptance remain separate from those focused results.

### Second uploaded source results

The [Sans run at `0c96e7f5`](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48824503262)
passes all 46 native components, JVM controls, and the advanced combat, gravity
and lifecycle journeys. The ordinary beginner combat, post-Job learning, melee
and actual native Job journeys fail. Original failed artifacts are retained;
passing matrix cells do not make this workflow successful overall.

The [Alpha 2 foundation run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48824503272)
passes the current 39 progression/Authority native cases and the candidate
build/archive inspection. Its installed-world observer also passes fresh
initialization, restart and cross-profile refusal. The actual production JAR is
22,390,890 bytes, SHA-256
`967d7df3a1b756d4c7f4537b9065970fe94645fbb5218c588a84a3263b44aa43`.
The original artifact is `16544159977`, ZIP SHA-256
`fda1fdceb647023985d4d7dd5bdb524fd372e1a8a67b6e8bf236dd647f3dfc07`.
Both actual saved world-policy files report schema 2/shared 1/ranged 1/revision 0,
with identical 991-byte SHA-256
`734e9b3757ba4e8942d43b1cf997cfb8f9e68361b2d5534d76052a2ac56a612a`.
Those same policy bytes and the release marker remain unchanged in all three
refusal controls. This establishes the production save/profile boundary, not
earned combat or Windows/client acceptance.

All six [Alpha 1 compatibility jobs at the same uploaded source](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48824503270)
pass: source/build, native components, rendered components including registered-
Gate navigation, installed candidate save/reopen, original class regressions,
and optional-Society absence. The broader powers suite is a different gate:
its completed core native report has 1,280 cases and 21 failures, all of whose
identities also failed at the 1,196-case / 23-failure Alpha 1 baseline. This is
not a green broader suite or proof that every preexisting failure is harmless.
The original core artifact is `16545377980`, ZIP SHA-256
`846cf18d2bfc5eee5452dac4c745af862dedce89398fa3e44010802a3bde42a9`.

Concrete follow-up corrections preserve existing combat and custody requirements:

- The actual melee fixture initially placed the player behind the Husk's 135°
  native field of view. Default head direction could therefore keep attack/chase
  goals inactive until random-look exposed the player. Checkpoint `fe63e14e`
  initializes the new body's facing once and records native visibility, with no
  later AI/heading override or relaxed attack/no-hit deadline. The first corrected
  run failed while serializing the original idle animation's non-finite elapsed
  diagnostic. After preserving that value as the explicit string `NaN`, the
  complete three-process melee journey passes at `bcf48ec7`: both adopted and
  reopened phases spend 40 MP, move 2.5 blocks and lose no HP to the actual
  `epicfight:zombie/attack1`; disabled defense then takes 2.5 HP damage without a
  debit. The same original opponent's later paid damage updates existing mastery.
  This qualifies that actual attack and lifecycle, not every animation or render.
- The beginner collision fixture used `NoAI`/`NoGravity`: it retained actual
  knockback velocity while its body stayed stationary. Automatic blue-bone
  selection therefore could not produce damage under the correct actual-motion
  condition. Checkpoint `aacffa31` uses the existing normal-physics fixture and
  the same bounded natural settling check already required for Advanced. The
  strict beginner journey now passes all three native processes at `aacffa31`,
  including paid Bone damage, source cleanup, save/reopen and real death/recovery.
- The learning report captured its list before normal native class learning,
  although the seed saved the later settled list. `aacffa31` records that actual
  settled migration input, preserves the pre-periodic list separately, and keeps
  exact unrelated-skill/reopen and no-pregranted-root checks. Its 152 Python
  evidence rejection controls pass, followed by the full three-process native
  learning journey at `bcf48ec7`. Attempting
  that second journey in the same checkout was correctly refused by the original
  prepared-source preservation guard; the successful replay uses a separate
  checkout and preserves that original failed preparation.
- The first-Job `4eaa` actor remained alive but failed the original 5,000-tick
  quest challenge with zero earned points. Its fixture-created `mana_refresh`
  cooldown suppressed native recovery; casts were requested at occluded targets;
  and independently retargeted mining left mismatched doorway cells. The
  correction retains original regeneration, uses bounded loaded-cell walking and
  one original two-high doorway mined through ordinary inputs, and requests Mage
  casts only with clear current rays. The replay at `56dcd697` actually opens
  that doorway and receives original native mana recovery, but dies near tick
  1,966 with zero earned advancement points: 24 real arrow hits and three melee
  paths are retained. Its immediate-distance retreat oscillated in one corner,
  and simultaneous class projectiles overlapped the original damage-immunity
  window. Checkpoint `e857ad7e` retains a short, supported lateral walking route
  and spaces single paid projectiles using the observed original hurt window.
  It excludes the native encounter-spawner entity from offensive targets and
  records two-phase enemy history in a separate finite 256-identity budget;
  the original 64 live-mob scan remains unchanged. The 106-identity positive
  control is a synthetic recording-bound test, not earned quest evidence.
  Its 161 Python evidence controls pass; the new strict native replay remains
  required. There are no grants of mana, health, quest points, enemy defeat or
  trial completion, or changes to enemy AI, actor stats or the challenge deadline.
- The release allowlist alone did not enforce the new Judgment route:
  `JudgmentTrialStore` still accepted a legacy certificate in adopted worlds.
  New adopted acquisition now requires the actual returned ranged journal;
  unadopted legacy acquisition and already-owned native-holder compatibility stay
  separate. The version switch also refuses unreadable and unsupported future
  world policies. Two native admission components pass at `56dcd697`, including
  the actual selection and claim owners. Their class, quest and certificate
  starting records are explicitly synthetic. Controlled version/quarantine
  checks retain and synchronously restore the exact original SavedData owner;
  they establish admission rejection, not a genuine Alpha 2 first-Job campaign.

The `56dcd697` production/GameTest/client build and 281-holder linkage check pass.
Its complete JVM suite reports **1,740 tests, zero failures/errors/skips**;
231 Sans Python controls and 135 Alpha Python controls pass. Its actual
22,390,515-byte JAR, SHA-256
`31020c4f8653ce2e96f46c2126bd4775fc01a9a4a1ee31c1767f8c37157200a0`,
also passes the production archive/provider inspector. The two original native
admission cases finish without failures, errors or skips, XML SHA-256
`72f0175d57e0ee191cf7001e2b1b047129f864f06edf27ed2057a0c4cad190fe`.
These results retain their actual tested source; later fixture or Monarch-route
changes require their own evidence and do not inherit that qualification.

The shared/Authority native inventory is separate from the full powers suite.
Its ordinary legacy/unadopted fixture configuration permits the original
legacy-versus-adopted numerical comparisons. A false/false/0/0 native profile
observation is not evidence that fresh Alpha 2 initialization passed. Only the
installed Alpha 2 observer can establish that production profile boundary.

### Native acquisition and Last Judgment continuation

The actual configured native harness now uses an explicitly isolated normal
seed9 world before startup. Original release and settlement validation remain
active. The unchanged legacy component world is still separate. At
`fd1ebadf409b464291de75d71f9415d6d667a44c`, all13 original owner components and
four configured-profile components pass. The selection candidate at
`85f0be7280b0732305a76a884d0d1955e74c1ca2`, tree
`4c6358f6ff16b8aae0af46674398c9407cad4698`, passes the same13 plus nine
actual-profile selection/lifecycle components. Both processes exit0; saved
metadata remains schema2/shared1/ranged1/LIVING_WORLD and the original empty
native claim ledger is restored. The seven selected characters have explicitly
supplied prerequisites; this is selection and ownership proof, not combat or
all-nine endgame qualification. Those four implementation commits are now
integrated into this branch, ending at `6579297c`.

Native Mage Flame Weaving intentionally costs zero mana. The original payment
guard incorrectly rejected that valid native basic attack. `ef07c9cc` allows
the genuine zero quote while retaining the checked raw-stat/bank and negative
overflow refusal. The two new native basic-input controls and the existing
overflow control pass at that exact source, with actual native9/40 cooldown and
recovery behavior, unchanged banks and no unlearned input. These are three
input/payment components, not a damage or Job-campaign pass.

The strict first-Job journey remains failed. After the native registry's
recognized-but-refused boolean was separated from actual payment, the
`5c68dfb17a86eb9b7acd7732b3753f5041ab4ae8` actor still dies in real combat at
tick1499. The final original report records75 paid outcomes,602.156 actual
damage and2220 remaining MP, with zero native advancement points. It does not
reach Igris, the six later chambers or a legitimate final claim. Its naked
level40 start, stats, native AI, survival assertion and deadline remain intact.
The original failed world and reports are preserved. Read-only diagnosis found
front-line projectile interception and overlapping class-domain pulses; a
future input correction requires a new strict source-bound run.

The new Last Judge uses an original registered vulnerable physical body with
600HP, fixed output180 and a finite19,000-unit first resource owner. Its six
authored behaviors use loaded geometry, native damage, readable paid cues,
shared capacity and real reserve depletion; low HP alone never creates
Exhaustion, immunity or an HP floor. It is not a copied player, Society profile,
second player mana bank or permanent Monarch claim. Original solo arena custody
is shared with Job Change, and normal return/recovery owns terminal cleanup.

`tools/alpha2_last_judgment_inventory.json` adds12 separate native components;
it does not replace the fixed46 Sans cases. Its two historical starting records
are explicitly disclosed: the existing level40 component holder, and a distinct
level150 endgame component holder with six base150 stats, INT/VIT180,390 unspent
points,19,000 starting MP and ordinary unenchanted diamond armor. No Last Judge
permit, paid action, death, return receipt or Authority is seeded. The positive
holder must actually win, persist its original return, learn the newly available
roots through the native owner, and then pay for Medium Manifestation, Domain
upkeep and a Gate child's actual attributed damage. It cannot qualify the failed
naked first Job, a naturally earned endgame start, all six boss phases or a
complete four-trial campaign. The combined new native run is still required.

The current combined production, configured GameTest and client sources
compile. The full build passes1,775 JVM cases with zero failures/errors/skips
and links310 isolated configured-profile GameTest holders. All148 Alpha Python
regression checks pass. The first build exposed one incorrect new test
expectation: the authoritative weighted transaction rounds once after computing
its full workload (133 for two units), rather than summing two separately rounded
one-unit payments (67+67). Only that new assertion was corrected; production
pricing was retained and the original failed XML preserved. These results are
build/component evidence before the new native encounter run.

The prior uploaded source `f5531c60` passes its
[Alpha2 foundation](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48832698298)
and [Alpha1 compatibility](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48832698306)
workflows. Its [Sans workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48832698462)
passes eight of nine jobs and fails the original first-Job journey. Later
source changes require their own evidence; those earlier successful jobs do
not qualify the new encounter or the complete Alpha2 release.

## Original failures that remain relevant

- Ranged source `af2f6ca6f898b97c5daee42a0d31050cc422ebbf`, workflow
  `48808277894`, native Job artifact `16535417308`: the real Survival actor died
  at tick 2659. This remains an unfinished journey; an alive assertion must not
  be removed or replaced with seeded progress.
- The same source/run, melee artifact `16534504571`: the reopened paid step
  at tick 135 retained its destination, then the real Epic Fight attack dealt
  2.5 damage at tick 139. The new prediction includes native root movement and
  yaw retargeting; its three JVM regressions pass, but only a new strict native
  run can establish that this demonstrated failure is resolved.
- The earlier Alpha 1 overhaul's broader powers run `48731065816` had
  23 failures among 1,196 native cases and a later rendered NPC failure.
  The six successful Alpha 1 jobs do not erase those separate failures.

## Release and remaining scope

No main merge, public release, Test Studio activation, installed-pack replacement
or user-save conversion is performed by this integration. Full modern cities,
Tellus, physical transport, municipal utilities and reconstruction remain later
milestones. Existing Alpha 1 natural Survival, physical input, Windows and full
client restart requirements are also still separate from automated server proof.

The next implementation priority is the authenticated ranged first Job, followed
by the four-trial Authority chain and the redesigned higher controllers. A build,
server startup or green component workflow must not be described as full Alpha 2
completion.
