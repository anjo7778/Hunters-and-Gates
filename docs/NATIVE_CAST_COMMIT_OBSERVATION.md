# Native cast commit observation foundation

Implementation candidate only. Compilation and native verification are pending
the lead's combined checks. This adds no Copy/Theft, healing, progression,
resource, borrowing, denial, persistent token or activation-budget owner.

`NativeCastCommits.Receipt` has a private constructor. Its immutable metadata
retains a unique event ID, exact canonical catalogue ability object/ID and SHA-256
catalogue fingerprint, physical actor UUID, typed stable holder, actual server
level/dimension, cast session, commit tick, policy revision, payment kind/amount
and a conservative borrowed flag. A catalogue COPY replay invocation is marked
borrowed; a consumer must not treat it as an original donor expression.

`observe(source, ticks, qualification, consumer)` arms a server-thread-only subscription for
1–200 ticks. There are at most eight subscriptions per physical source and 256
per server. Close it explicitly; expiry, source death/removal, world/session or
stable-holder replacement also revoke it. The audience is fixed at native entry,
before execution: arming during damage or after success cannot witness that
already-started invocation. No receipt history/cache is provided. This service
does not grant permission to borrow. Its pure BooleanSupplier must validate the
shared owner's actual paid observation watch, recipient/source identity,
loaded range/LOS and target relations. It runs when native entry fixes the
audience and at commit delivery. False at entry cannot become a witness when an
effect callback later moves a recipient into range. False at delivery also
denies the event. Guard exceptions fail closed. The three-argument overload
`observe(source, ticks, consumer)` remains for diagnostics; its unconditional
guard does not establish a qualified Copy witness. Future borrowing still needs
continuous owner and entitlement validation after observation.

`afterCommit(actor, exactStepLease, consumer)` stages at most eight operations
inside one actual native invocation. It requires the current canonical engine
source, original actor, canonical step identity, valid session/policy/lease and
the actual native player context (or managed CASTING invocation). The operation
runs only after that invocation's original useful execution and native resource
commit succeed. Actor/source/lease are rechecked before each callback. It cannot
be staged after the invocation, from direct engine execution, or from a later
controller tick. Neither a callback nor a retained receipt can mint another
receipt. Qualified pre-armed observers run before deferred operations. Commit
qualifications are fixed before any callbacks, then source/watch/qualification
are rechecked before each observer and source/lease before each deferred action.
An observer's or deferred action's native recursion cannot retroactively admit
another watch to the original event. Callbacks receive the same receipt. Consumer
runtime exceptions are logged after commit rather than changing native payment.

Player boundary: the existing mixin wraps the pinned SLR 1.3.3 registry `cast`
method in a stack/finally scope. The registered contributed executor binds the
exact native `AbilityContext` and marks the original engine result. WrapOperation
observes the actual `HunterMana.spend(Entity,int)` boolean and the completed
`AbilityCooldowns.set` call. The original calls, checks, amounts, native return
values and exception handling are preserved. A refusal/no-effect true return,
exception, deactivation, failed spend or invalidated source emits nothing.
The internal hook methods enforce their actual native caller class; callers
cannot invoke them with a fabricated operation/context to issue a receipt.
Staging and completion additionally require `PowerCombat.eligible` for the exact
canonical source family, including actual acquired ownership and an awakened,
living, nonspectator player. A retained learned skill/session alone is not enough.

Pinned SLR's cast bytecode calls the live native ability's `cooldownTicks()` and
passes that result to `AbilityCooldowns.set(Entity,namespace,path,ticks)`.
That delegates to `CooldownManager.set`, which writes the native deadline;
`AbilityCooldowns.remainingTicks` reads the actual native result. Observation
therefore checks the exact bound native context/source key, a positive duration
at the actual intercepted call and positive remaining native cooldown after it
returns. It does not compare duration to the authored catalogue value and does
not recalculate or overwrite a legitimate native modifier. A use leaving no live
cooldown currently supplies no receipt.

Managed boundary: existing `NativeSocietyPowerBridge.tryCast` retains CASTING
and wraps its actual `performCast`. Completion is marked only after native
fatigue, shared cadence, skill counters and `NativePowerStorage.setState` commit,
with the same original profile object and stable hunter ID. The vanished or
replaced-owner branch emits nothing. Observers run while CASTING is still held.

Explicit unsupported receipts: unmanaged/cooldown-only NPCs; third-party/vanilla
skills; zero-cost or native free player uses; a managed fatigue cap that permits
only a partial debit after a reentrant resource change; invocations beyond the
bounded tracking depth of sixteen. Those native operations retain their current
behavior. The current catalogue registers instant HG skills, so an HG native
toggle deactivation is not an available positive fixture. The native scope does
not bind its deactivate branch and cannot emit from it.

Candidate regressions call the real native registry/managed bridge and never
manufacture receipts or submit mastery observations. Ten player cases cover
actual payment/cooldown and canonical metadata, direct-engine/no-history denial,
no effect, zero mana/unlearned/cooldown refusals, failed post-hit spend and
discarded deferred work, nested exact contexts and late-arm exclusion, exception
and source-session cancellation, observer bounds/expiry, entry and delivery
qualification, observer-before-deferred movement ordering, and loss of source
eligibility without session revocation. Two optional managed
cases cover real fatigue/cadence/counter/storage commit plus deferred work, and
native-owner replacement during an actual world allocation.

The exact integrated `dc319f69e308323183e1562c0f0c0cdbdc7f48f1` source passes
all four source-set compilations,202 JVM tests,450 full native and248
Society-absent native tests. All12 observation cases pass in the full profile;
the10 nonoptional cases pass without Society. The earlier isolated candidate
also passed200 JVM/431 full/229 absent cases before integration.
See `docs/verification/native-commit-dc319f6.json` for exact report hashes.

This remains observation, not a funded-admission transaction. The required
Summons and Forms negatives show that a controller admitted before native spend
can survive a failed payment and that an old allocation can be sacrificed before
the failure is known. Withholding a receipt does not repair those effects.
Opt-in dormant new-source admission, failed-commit retirement, exact paid source
identity and old-allocation reservation/claim remain separate pending work.
Do not fund healing or transfer allocation from an MP snapshot or a cooldown.
No Copy/Theft, rendered, campaign, performance or release acceptance is implied.
