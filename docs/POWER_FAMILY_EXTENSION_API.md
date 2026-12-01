# Reviewed family extension API

Status: implemented API; READY depends on the lead's exact compiled, native-tested and rendered candidate SHA. This document does not certify any new family as complete.

## Authored boundaries and discovery

Ordinary workers own `powers/families/<family>/{family,abilities,mastery,visuals,design,assets}.json`, `status.md`, Java and tests under `com.huntersandgates.families.<family>`, and art below `assets/huntersgates/families/<family>`. Keep existing stable ability IDs and native names. Do not edit shared switches, enums, test matrices, registries or generated files.

The family envelope may name `module_provider`, `client_module_provider`, `game_test_provider` and `client_test_provider`. Provider classes must live below the same family package. The lead-owned `python tools/family_content.py generate --write` emits sorted Java indexes and legacy-schema runtime content. `generate --check` detects drift. Existing abilities can continue to use old operators with no provider.

Keep Java module packages disjoint: production uses `families.<family>` and optional `.client`; native GameTests use `.gametest`; client acceptance probes use `.clienttest`. NeoForge loads these source sets as separate Java modules, so reusing the exact production package in a test module causes a startup split-package error that Java compilation alone does not detect.

## Common module and handler

Implement `FamilyModule.familyId()` and `register(Registrar)`. `registrar.handler("local_id", handler)` creates the exact `family:local_id` key. `registrar.controller("local_id", Factory, width, height)` registers a finite, unsaved, unsummonable entity at `huntersgates:families/<family>/<local_id>`. Do not access the power catalogue while registering; registration precedes catalogue validation. Keep common provider code free of client imports.

An ability operator uses `type: "extension"` and the exact `handler` key. A handler declares an exact parameter allowlist, validated `Limits`, typed `validate(Step)` and `execute(FamilyExecution)`. Unknown keys, unknown handlers, foreign family keys, unsupported modes, excessive nested graphs and non-finite or fractional common integer bounds fail before execution. Custom parameter semantics remain the handler's responsibility. Default limits permit no controller; controller handlers explicitly declare 1–4 controllers, at most 64 logical nodes, 1–1200 ticks and finite range 1–48. Common node/duration/range parameters cannot exceed those declared bounds.

The `EXTENSION` discriminator is appended after all legacy enum values. It does not add a progression tier, power family, resource pool or native skill interface.

Catalogue parsing performs pure bounded JSON/namespace validation without
starting Minecraft registries. Actual mod bootstrap then binds every extension
to its registered handler and validates its reviewed parameters and modes before
entity registration or world operations. This keeps ordinary JVM policy/save
tests usable when family extensions are present; no test-only bypass is used.

## Existing owner and delayed effects

`FamilyExecution` can only be created by the shared router from a canonical `StepLease`. The lease retains exact validated step identity, canonical parent ability, actor/session/level and native hunter identity. It rechecks present ownership, native eligibility, policy, mastery, suppression and borrowed-definition authorization. Retain this execution in a leased controller for delayed operations; do not reconstruct the step or infer a delayed source from a thread-local current cast.

Use `execution.hit(target, damage)` for real attributed damage. It checks declared damage/range, native hostile/friendly rules, loaded line of sight and the existing per-actor exposure budget; only an actual health delta records a confirmed hit. `handler.damageKind()` classifies this same existing outcome award. It cannot award an extra event or label damage as healing/guarding.

`execution.control(target, mode, ticks)` admits only explicitly reviewed shared control modes and requires a newly confirmed source-owned state. Another source's existing control does not count as this handler's successful outcome. `execution.teleport(destination)` checks range, loaded standable collision and the exact retained lease; source credit and portal presentation use `lease.abilityId()`, including delayed calls after the original invocation has ended. An NPC handler also needs a separate current `npcMayMove` intent check. `execution.upkeep` opts into the existing native sustain/reserve path only when `nativeUpkeep()` is true.

Never subtract mana, set native cooldowns, grant native XP or call mastery observers from a handler. Return true only after a useful admitted effect. The existing native player registry or SLHS NPC adapter performs the original payment once. A canceled world allocation returns false and leaves native payment to that owner.

### Explicitly owned EXTENSION statuses

`Handler.statusRules()` defaults to an empty set. Declare immutable pure
`StatusRule(effectId, relation, maxAmplifier, maxDurationTicks)` values for exact
registry IDs, with `SELF`, `ALLY_OR_SELF` or `HOSTILE` relations. Amplifiers are
0–4; durations are 1–1200 and cannot exceed handler limits. Registration snapshots
at most eight distinct effect rules; duplicate IDs and excessive bounds fail.
These declarations grant no skill, native resource, progression or AI ownership.
Finite source/parameter checks do not establish paid native admission: a live
canonical lease can exist outside a paid native invocation. Diagnostic committed-use
observations can attest an actual test cast's payment; they do not fund a new
grant, qualify a borrowing witness, or create recovery/Authority permission.

An operator must explicitly declare its `effect`, integer `amplifier` and
`duration_ticks`, and the handler parameter allowlist must accept them. Use
`execution.status(patient, new MobEffectInstance(...))`. The shared router checks
exact canonical step identity, current lease/suppression, native relation,
live same-level participants, loaded bounded range/LOS, explicit parameters and
the registered rule. Hidden status chains cannot be smuggled into a new request.
An undeclared/unknown EXTENSION request fails rather than falling through the
legacy untracked player path. Ordinary legacy player buffs retain their behavior.

Both player and NPC EXTENSION effects use the existing `PowerRuntime` status
owner. Preexisting same-type effects and recast refreshes are declined. A pending
grant reserves that target/effect before native callbacks, so nested applications
cannot claim the same slot. A cancellation during native add retires the pending
grant; the outer return cannot revive it. Later foreign contributions are tracked
through native add/remove callbacks and restored with their elapsed visible and
hidden durations, without reinstating the canceled owned effect or overwriting
an unrelated replacement object.

The owned request object and its native carrier are distinct. In the pinned
native ordering, `Applicable` runs before carrier lookup and `Added` runs before
the actual put/update. A foreign insertion during `Applicable` can therefore
become the carrier into which the owned request is merged. The owner records
that exact carrier from the owned `Added` event. A hidden merge can be real even
when native `addEffect` returns false; settlement uses the observed carrier and
foreign-only snapshot rather than that return value alone. A request completely
dominated by the foreign snapshot does not establish a useful owned grant.

`execution.releaseStatuses()` (or `PowerRuntime.releaseStatuses(actor, exactLease)`)
releases only that lease object's contributions, including after revocation.
Results are `NONE` (no matching owner record), `RELEASED` (all matching records
settled) or `PENDING` (a native add is still settling, removal was vetoed, or a
native restoration remains blocked). Stop the source immediately on retirement;
pending work never refreshes the grant, changes cooldowns, refunds or regrants.
If retirement occurs during native add and removal is vetoed, `status` reports
the still-present actual owned effect so the native cast is not falsely made
free; the contribution remains retired and pending, not active permission.
The existing owner retains pending records and retries at most once per ten ticks,
with at most 512 records overall and 32 per actor. Repeated release calls cannot
force repeated native attempts between retry windows. Expiry, suppression,
world/session/target changes and source cleanup use the same precise retirement.

A foreign effect arriving while restoration is vetoed does not settle or erase
the older retained contribution. Pending restoration merges only foreign state
through the normal native add path, preserving the replacement carrier and
respecting `Applicable` vetoes. Native updates ignore incoming hidden chains, so
an occupied slot is restored weak-to-strong through at most eight native add
attempts per retry. Longer native chains continue on later retry windows. The
settlement check considers every retained layer using native update semantics;
it cannot declare success merely because another same-type effect exists. It
does not remove an unrelated carrier or directly mutate its native effect map.

Pending state is transient. An enduring native veto during logout/save/server
shutdown cannot be truthfully guaranteed cleaned in a later save/rejoin. This
implementation does not bypass the veto or create a saved-character status store;
do not publish a stronger persistence guarantee. Native restoration veto and
the tested reentrant foreign merges are covered by the isolated candidate below;
this is not a general save/rejoin or arbitrary third-party-effect guarantee.

The pure `StatusRuleTest` cases exercise IDs, relations, bounds and immutable
registration snapshots without loading Minecraft entity factories. The native
`OwnedStatusReentrancyGameTests` source uses the existing real paid Fire Ash Veil
to test cancellation during add, synchronous `Applicable` foreign preemption
with a hidden owned contribution, and vetoed restoration followed by a new
foreign carrier. These shared regressions do not establish positive player
EXTENSION admission by themselves. The separate disposable Water provider
adds self/ally/hostile declared-status abilities solely for native acceptance;
it must stay out of production family content. Its real player and managed-NPC
matrix plus dedicated cases cover observed native payment, default-empty rule
denial, forged source/effect/bounds, recast, cancellation, exact other-source
preservation, natural TTL, native add/removal veto and foreign visible/hidden
contributions. Embedded test players drive only the missing native `doTick` once
per real scheduled world tick, skipping it when the public connection list already
owns that player's listener; world-owned `tick` is never duplicated.

On the exact integration base `9c697ecf96946fcf3a509bb56fd549d3d60f6103`, the
candidate's four source sets compiled, all 207 JVM tests passed, and the corrected
frozen source passed 460 full-pack and 258 absent-Society native tests. The native
source-manifest SHA-256 is
`9786a6463720f39f91850b1c4f91e01dfcb5c4aa2cd05cc7060961802b59e621`.
The earlier failed fixture assertions and exact receipts are retained for lead
review. No rendered client, permanent-veto persistence, production Weight Relief,
funding, recovery or Authority acceptance follows from these finite API proofs.

## Controllers and accounting

Extend `LeasedFamilyController`: `defineFamilyData`, `initialize(FamilyExecution)`, `serverTick(FamilyExecution, age)` and optional `cleanup`. Initialization is before world admission. Spawn through `execution.spawn(controller)`. Per-source declared counts, common per-owner cap and regional cap are enforced through the shared accounting owner. Rechecking the current body prevents moving a controller into unavailable/blocked terrain after admission. Owner session changes, revoke/suppression, invalid current policy and expiry terminate it. Cleanup must release only this controller's own state.

Logical nodes belong to this controller as finite data, not one entity per visual anchor. Family code still owns its node geometry and must check loaded space, occlusion and finite allocation at every meaningful operation boundary. Common accounting is not permission to simulate an unlimited graph or scan the whole world. Use bounded `execution.hostiles` / `allies` and honor the shared exposure budget.

## NPC and clients

NPC use defaults to denied. Implement `npcUseful(HunterEntity, Step)` using current useful native intent; no new scheduler, identity, AI loop, mana, cooldown or progression owner is added. Movement admission is separately rechecked by `npcMayMove`. Unsupported native intent must remain denied.

A movement handler may declare `nativeMovement()` as `true` (default `false`).
This describes the managed native test fixture's need to prepare a movement
decision window; it grants no runtime movement permission. The fixture still
invokes the real native movement manager and waits for a valid intent. Runtime
`npcMayMove`, lease, target and collision checks remain mandatory. Family setup
must provide bounded safe geometry for an EXTENSION portal/movement case; this
flag does not make the shared harness build an arbitrary movement corridor.

Implement `FamilyClientModule` in the family client package and register each actual renderer through its scoped registrar. Registered entity paths must belong to that family. Use synchronized server source/node state, real renderer geometry and licensed/first-party art. Do not rely on test-only proxy drawing or a full donor power mod merely for its assets.

Implement family-owned `FamilyGameTestProbe` for real before/after outcome assertions; a new EXTENSION ability without a probe fails the shared native matrix. The matrix owns invocation, payment/progression assertions and observation scheduling. Dedicated family GameTests use the public `FamilyTestFixture` facade. Implement `FamilyClientProbe`: install observations/setup via `beforeCast` before native input, then use `plan` after cost/cooldown are observed. Host actions schedule work in the existing test runner; `observeFrames` observes the production renderer, `check` records bounded assertions and `capture` requires `probe_<own_ability_id>_<suffix>` plus that exact source. A client probe that supplies no assertions is rejected.

For dependent actions, override the native probe's
`prerequisites(Ability)` with up to three `Prerequisite(abilityId, waitTicks)`
records. The harness invokes those canonical same-family, non-Authority skills
through the actual native registry/managed NPC adapter and waits real ticks
before `capture`. Total declared waits are bounded to 1,200 ticks; native
cooldown/action/tactical windows have a separate finite retry budget. Plans do
not recurse, grant skills, refill resources, reset cadence between casts or
clear the prepared controller before the dependent action. The independent
fixture may clear initial deadlines once before preparation. `capture` remains
an observation hook and must not perform payment or manufacture prerequisite
state. Keep no-prerequisite denial as a separate family-native regression.

The generic declared plan has two synchronous fixture-only hooks, both default
no-op. `beforePreparation(Context)` runs once after independent setup and before
the first prerequisite/readiness work. It can hold a target outside a child's
reaction range during real preparation and native cadence waits.
`beforeCast(Context)` runs only after the matrix's final readiness checks succeed,
immediately before final state snapshots, observational `capture` and the native
action in the same server-thread callback. No AI tick can intervene after final
placement. An empty plan also runs both hooks once, with readiness between them.

Neither hook may cast the tested actor, manufacture allocation/evidence, grant
progression, refill resources or reset native deadlines. Independent opposing
actors may establish a real scenario in `beforePreparation` through
`FamilyPrerequisiteRunner.castPaid` with the opponent's own Context and canonical
ability. Their native eligibility, actual payment and source allocation must be
observed; retire the opposing fixture in normal cleanup. This is scenario setup,
not an alternative prerequisite path for the actor under test. Family tests must
prove the resulting two-caster interaction. Readiness retries preserve preparation setup
and the actual paid allocation; they do not run controlled `beforeCast` setup early
or repeat either hook. Hook
failure runs the existing cleanup path and refunds no paid preparation. This
lifecycle surrounds the generic declared plan; the historical Fire warmth/Arsenal
Recall special setup paths retain their existing behavior. A managed caster must
retain normal native eligibility; setting NoAI cannot force a cast window.

```java
@Override public List<Prerequisite> prerequisites(PowerCatalog.Ability ability) {
    return List.of(new Prerequisite("gravity_three_field_conjunction", 30));
}
```

`maximumObservationTicks` covers the dependent action after capture; the harness
adds the validated preparation budget automatically. Do not use a test wait to
alter the world's clock or bypass another source's lifecycle/native deadlines.

### Opt-in opposing-player GameTests

`FamilyGameTestProbe.opposingPlayers(Ability)` defaults to `false`. A family with
an opted-in player case is routed by the native matrix generator into the dedicated
`huntersgates_opposing_players` batch; unrelated player/NPC matrix cases retain
their ordinary batches. This is test metadata, not a runtime target-policy bypass.
The flagged player kit receives two real, uniquely named, awakened players through
the normal login lifecycle. The GameTest level itself defaults to Creative, so
these fixtures explicitly enter Survival after login and wait 65 real server
ticks. They never clear spawn immunity or fabricate retaliation/hostility.

Only the test-only unpublished `GameTestServer` with the `huntersgates_test` mod
profile and server-thread ownership can enter the PvP scope. Dedicated before/
after-batch hooks snapshot the actual public `isPvpAllowed()` value, use the native
setter for that batch only, close tracked test fixtures and restore/verify the
exact snapshot. A separate `huntersgates_pvp_disabled` batch covers the negative
native target/cost outcome. There is no production default, server-properties,
UI, saved policy or installed-instance modification.

The pinned Minecraft 1.21.1 / NeoForge 21.1.259 sources were inspected:
`GameTestServer.startTests` constructs one runner; `GameTestRunner.runBatch`
runs its before hook, parallel tests inside the one batch, its after hook when
the tracker completes, then the next batch. `GameTestBatchFactory` partitions at
50 tests and does not promise batch ordering. Stop/halt paths also call after
hooks. The fixture therefore uses one snapshot per batch partition, never assumes
ordering, rejects overlapping/incompatible scopes before a policy change, and
rejects a tracked ordinary matrix test trying to enter a PvP scope. Cleanup occurs
before restoration even when native batch completion precedes a test's own failure
listener. Server stopping supplies a final restore path.

**Supported concurrency is the pinned GameTestServer's single runner.** Public
APIs provide no global enumeration/locking of arbitrary uninstrumented runners
started by other mods. Such concurrent runners, or external policy edits during
a scope, are unsupported; known incompatible scopes fail instead of toggling
policy beneath them. A hard process exit cannot execute cleanup; this scope has
no persisted policy mutation to recover. Do not claim broader runner isolation.

An opposing scenario is initialized by its family probe through the existing
`FamilyPrerequisiteRunner.castPaid`, using a separate `Context` whose actor,
target and canonical ability belong to the opponent's real native cast. Native
learned skills, mana, cooldown, target/party/PvP rules and outcomes remain checked.
The shared PvP matrix does not use generic synthetic hurt/counter/retaliation or
profile-only Copy/Kinetic preparation. Supply genuine required opponent actions
and outcome assertions in the family probe; no fake source array or unmanaged
NPC progression override is admitted.

`FamilyGameTestProbe.cleanup(Context)` defaults to no-op. The matrix creates one
idempotent cleanup scope per ability; it runs on completion/failure and on final
test pass, failure, timeout, rerun or batch/server stop. It releases only that
case's fixture state; native payments/deadlines are not reset or refunded. Final
trial closure is idempotent and attempts all fixture cleanup even if a callback
throws. Cleanup is synchronous and must not schedule new work. Existing delayed
probe callbacks must honor their own closed state and declared observation budget;
this hook is not a new callback scheduler or blanket cancellation API.

`OpposingPlayerGameTests` passes enabled/disabled real-login Soul Tether
and incompatible-scope/cleanup cases at `d1f310f`. The native startup can clamp
an early reserve to its still-uninitialized cache; initial scenario reserves
therefore start after the actual login grace, before any paid action. The
generic shared fixture passes 438 full / 238 absent-Society cases and all-source
compilation. No raw damage or target override is used. The Forms worker's real
Sealing-array scenario still requires its own source-specific native acceptance.

## Explicitly unfinished capabilities

Authority and fusion content contracts may be documented/generated but do not imply Authority/fusion runtime readiness. Advanced transfer graphs, terrain edits, new control physics, novel native sustain preferences and additional engine operations require lead review. A family passing this SPI's contract fixture is not thereby functionally or visually complete. Gameplay, visuals, performance, cleanup, save/rejoin and cross-family interactions still need the family's own Minecraft acceptance evidence.

The disposable example in `tools/fixtures/family_extension` demonstrates a nine-node non-Fire controller, four providers and probes using only family-owned paths. It must stay out of the production READY baseline after the independent-contribution smoke finishes.


### Public opposing-player facade

`FamilyTestFixture.opposing(helper)` delegates to the tested unique-name
Survival fixture without exposing or copying its private transport. Call
`observeNativePresences()` for actual login, wait65 real startup ticks and
establish initial scenario reserves before real paid preparation. It does not
enable PvP itself: use the reviewed `PvpBatchFixture` batch/scope and once-only
cleanup. Native enabled/disabled regressions exercise this public facade at
`dc319f6`, in both full and absent-Society configurations.

## Reserved controller counts across a family

`FamilyConstructs.count(actor, execution.family())` is a read-only server-thread
query over the existing controller reservations, including pending bodies before
world join. It uses the registered entity-type family prefix, so it does not
depend on the body's synchronized family data already being initialized. Counts
span abilities in that canonical family; removed bodies are excluded. Unknown
families and null inputs return zero; off-server-thread use throws.

This counts only controllers admitted through `FamilyConstructs`, not their
logical nodes, legacy constructs or leased living summons. It grants no effect
permission, makes no reservation, and introduces no family cap or replacement
transaction. Existing owner/regional budgets remain authoritative. A family that
allows one live parent should use this query in pure planning and fresh plan
validation rather than scan the world's already-added entities.

The query compiles with all four source sets and the 222-test JVM suite. Its
cross-ability reentrant native admission scenarios remain pending the actual
family proof; compilation is not reported as that native acceptance.
