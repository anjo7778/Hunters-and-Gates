# Alpha 1 native class source review

Reviewed 2026-12-10 before integration. This records source selection, not release acceptance.

## Source boundary

- Alpha 1 release base: `80602c7f5e57f26368f5ef12ce8fa8a9361ca50f`, on accepted main
  `65fd35aeec8200cf58aff5d9ad180e502e28e757`.
- Routing Bridges PR #330: `d2ed025056605d61cebc592c0eed6c062949e32e`, branch
  `integration/system-stability-unified-slr-20261207`.
- Selected class closure: the 65 contiguous commits from
  `e566949e7f3be1532f024abbc0085c9aa929a203` through `d2ed0250`, represented by
  the exact change from `d04828d10aab5e4a276b5a76741b9e79bb94a7a2` to the reviewed head.
  The preceding 13 flight/rendering/NPC fixture corrections are excluded unless a
  specific compile or behavior dependency proves necessary.
- System Integration PR #340 was reviewed separately by the release owner.
  Its green source does not qualify this different class/reduced-runtime candidate.

## Why this closure

The six-role adapter is not an independent four-file feature. Its 37 production
files update ordinary cast admission, source leases, owned effect revocation,
native learned skills and slots, combat runestones, NPC class decisions and
earned native-job access. The remaining class changes adapt the original test
fixtures and evidence readers to the same authority; retaining old family grants
would test a retired path. The closure also contains the class component workflow,
lossless NBT serializer, separate advancement research and first-trial training
authorization. No additional Monarch kit is introduced by this closure.

The class implementation preserves serialized family IDs and research as archive
data. It archives known retired learned skills and slots before native removal,
preserves off-class rune ownership and items, and rejects unsupported archive
versions without replacing them. All 19 ordinary techniques derive from the
native Fighter, Tank, Mage, Assassin, Ranger or Healer class. SLR remains the
owner of awakening, rank, System level, resources, cooldowns, skills and slots.

Existing earned advanced identities retain their original native claim owners.
Alpha 1 must add an explicit profile policy for **new** advanced acquisitions,
because the reviewed source otherwise offers the full nine-job roster. This
policy must guard native selection and lower-level assignment, NPC candidacy
and ascension, and UI discovery. Existing sovereign identity and recovery must
not be erased or reassigned. The separate release profile owns the allowed list;
the class code must not invent a second progression or claim registry.

## Evidence at review

The original exact-head GitHub runs were queued/pending: native class component
`48586193583`, Powers `48586193896`, SLR compatibility `48586193545`, ordinary
compatibility `48586193363`, Aura matrix `48586193365`, packaged native
`48586193848`. The push class run `48586170282` was cancelled. Earlier-source
passing screenshots and focused tests are not current-source acceptance.

The original strict class reader requires 170 named native cases, including
real paid Ranger motion/refusal and the unearned first Soul Warden trial. The
complete original full-profile and optional-Society inventories remain intact.
Alpha 1 requires its own enabled-functionality inventory and genuine natural
survival, native save/reopen, rendered and package evidence. No acceptance is
claimed by this review or source integration.

## Alpha 1 admission boundary

The separate release owner supplies `Alpha1Profile.enabled()`,
`permitsNewAdvancement(String)` and `permitsNewNpcAdvancement(String)`. The
legacy profile preserves the original admission rules. Alpha 1 exposes the
native player's Shadow first Job Change, defers the other new player jobs and
defers all new addon NPC Monarch acquisitions. The existing native player Shadow
route and the addon NPC Shadow adapter are different features; admitting the
former is not evidence for admitting the latter.

The player policy runs at the actual `JobChangeQuestManager.selectVessel` entry,
`VesselRegistry.assign` wrapper and native legacy
`VesselManager.assignPlayer(ServerPlayer,VesselDefinition,boolean,boolean)`
entry. Inspection of the pinned native bytecode established that the last API
claims the ledger and writes the native job directly, without calling
`VesselRegistry.assign`. Guarding only the selector or registry would therefore
leave a lower-level acquisition path open. Same-identity native login/respawn
reconciliation remains admitted. No Vessel registration, saved native identity
or historical claim is removed.

The native selection screen filters new choices while remapping each displayed
claim count to the original native `VesselManager.definitions()` index. The
server still sends the original order, so filtering labels without remapping
counts would show another job's capacity. Selection packets retain native type
and identity arguments; they do not become addon indices. Advanced world-setting
controls and unearned Judgment entry/practice/claim commands are hidden for
Alpha 1. Judgment leave/abandon recovery stays available, and the actual hall
entry and Soul Warden claim boundaries independently reject deferred new use.

NPC candidacy and ascension check the NPC release policy. A saved sovereign
retains its identity and the existing same-identity claim repair after an
interrupted save. Ordinary native Society class, career, resources and canonical
character identities remain owned by their existing systems.

## Pinned first Job Change findings

The implementation was inspected against `SLR1.3.3.jar`, SHA-256
`06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb`.

- Native `HunterEvaluationManager.commitInitial` assigns class/rank and initial
  native evaluation rewards. It does not set the native System `Player` flag.
- Native `CartenonTempleManager.resolveAwakeningChoice(true)` grants that System
  eligibility. The ordinary Cartenon offer is based on 1–3 distinct eligible
  dungeon boss clears, determined by the player's stable native UUID. Eligible
  dimension paths are `dungeon_dimension_d`, `_c`, `_b`, `_a`, `_s` and `_snow`;
  the guard does not test a Gate's displayed rank. The pinned
  `DatapackDungeonGateHandler.destinationFor` maps both E and D datapack Gates
  to `dungeon_dimension_d`, so an eligible E datapack boss clear can contribute.
  Original boss-credit, active-participant and distinct-clear requirements still
  apply; this does not qualify every E-labelled Gate. The
  [native route owner review](natural-route-owner-review.md) records those
  boundaries and the ordinary D team-entry route.
- Native Job Change defaults are level **40** and **50** advancement points.
  Unlock requires the native System, level threshold, no existing job, the
  original quest state and the Overworld. The original Igris attempt and native
  advancement phase must supply the real eligibility.
- Native Ashborn selection commits its native claim and starts the original
  Shadow presentation. That pending presentation is not itself a finished trial
  playthrough or a completed first-job receipt.

The reviewed class adapter imposed an additional level 100 gate on Shadow
recognition. Alpha 1 removes that extra gate for an authenticated native Shadow
identity with its actual native claim. System ownership and native class are
still required. Research projects the current native level band, and the native
skill requirements remain authoritative; the adapter grants no level, mana,
gold, native authority or quest completion. Existing Judgment and other job
thresholds are unchanged.

These findings mean that evaluation plus an E gate cannot prove Alpha 1's whole
survival loop. A genuine journey must include the native path to System,
earned level 40, the Igris attempt, advancement points, selection, presentation
completion and save/reopen. The story introduction route also needs actual
runtime observation before it can stand in for the Cartenon offer path.

## Added component coverage and current limits

`addon/src/alpha1Test/java/com/huntersandgates/test/Alpha1ClassesGameTests.java`
requires the actual Alpha 1 profile, with no profile skips. It covers ordinary
class refusal before System/trial eligibility, every registered deferred Vessel
through all three native assignment boundaries, actual player NBT restore and
native login/respawn identity preservation, controlled level 40 Shadow selection
and projected research, and deferred Judgment controls with preserved trial
recovery. Its eligibility and historical-save inputs are explicitly synthetic.
It is not a Cartenon/Igris earning or rendered-playthrough receipt.

`Alpha1SocietyAdvancementGameTests` adds explicit required-Society checks for
every deferred new NPC job despite permissive historical world settings, and
historical Shadow/Frost/Iron Body profile decode, same-claim repair and canonical
identity preservation. These are compatibility components, not autonomous NPC
acquisition acceptance.

The original six-role native learned-skill, slot, paid cast, archive, runestone,
native death-clone and NPC class tests remain available and must be included in
the reduced runtime's applicable inventory. The historical full-profile
170-case contract is preserved and must be run separately under legacy rules;
it must not be weakened to call deferred Alpha 1 acquisitions passing tests.

The focused Python class receipt/configuration checks pass **34 tests** after
these changes. They validate evidence readers and source contracts, not native
gameplay. At this checkpoint the new Java cases and new native/client mixins
still require actual compilation, native execution and rendered validation on
the final reduced pack. Full natural survival, final save/reopen, actual input,
rendered menus/counts, packaged artifact and target-platform evidence remain
release blockers until their own receipts exist.

## Real evaluator boundary and the natural route

The default generated Association lacked the original native evaluator. The
settlement lane addresses that through its versioned Alpha template and real
generation/readiness owner, preserving the legacy template. The two new
`Alpha1AwakeningGameTests` use a controlled physical native station and genuinely
unawakened Survival player, real game-connection ticks, original session
deadlines/actions and initial reward service. They cover acceptance, replay,
foreign/stale/range/station denial at an eligible decision phase, and native
player save/load without class/rank/System/level/XP/currency/material writes.
They are not a completed natural survival journey and remain pending native
execution on the final source.

Further pinned API inspection distinguishes internal native mutations from
player actions: `JobChangeQuestManager.startDungeonRun` itself does not check
the unlock criteria. `JobChangeQuestEntryProcedure.execute` is the original
player admission action, which checks visible quest/state/dimension/retry before
starting a run. The new evaluator components use that action to verify that
an ordinary evaluated Hunter cannot enter an unearned first trial.

[Natural survival qualification](natural-survival-qualification.md) records the
default route, exact native owners, player steps, two evaluator cases, optional
read-only client observation and specific remaining Gate/Cartenon/earned-level/
Igris/reopen/input blockers. The observation log never emits a pass receipt or
infers earned rewards from final state. Existing rendered fixture funding and
prepared class/quest setups remain explicitly controlled evidence.
