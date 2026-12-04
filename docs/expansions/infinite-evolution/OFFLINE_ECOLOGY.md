# Limited offline calendar and native ecology

The isolated expansion branch implements an explicitly selected **Limited ecology** scope. It advances the existing solar clock and the original monster ecology through the existing bounded daily kernel. Native elapsed `gameTime`, player records, Society identities, NPC activity, inventories, money, private objectives and unrelated SavedData remain outside this scope.

Offline gameplay starts disabled. The existing audit-only switch remains a separate control and never grants gameplay progression. Passive and Full are design modes; the runtime does not accept them as implemented gameplay scopes.

## Owner controls

```text
/hunterclock enable
/hunterclock offline limited ecology <maximum-calendar-days>
/hunterclock offline status
/hunterclock offline disable
/hunterclock offline audit status
```

Only the integrated world owner or a level-four dedicated operator may configure this policy. An enabled scope needs an explicit, positive, finite calendar-day cap and a healthy active clock with native daylight progression. Selecting it affects a future verified clean stop. It never invents a departure for an earlier absence.

The cap measures exact rational solar displacement. At the selected 60/35/5/5 phase durations, a complete solar day takes 105 simulation minutes at nominal 20 TPS. A fractional calendar-day cap depends on the phase in which the interval starts; it is not converted using a rounded average daily rate. Wall time supplies nominal 50 ms quanta, and the first return fixes the admitted prefix, excluded whole-tick tail and excluded sub-tick remainder once. Excluded time cannot be banked for a later login.

The separate monster-growth option still governs whether original eligible practice earns continued progression. Ordinary native ecology costs and eligibility remain authoritative. A physical monster representative, unresolved crisis, protected objective, incomplete native owner or unsupported state can prevent admission; this does not synthesize a safe replacement world.

## Native stop and return

The departure is captured after the original server's final native save, while it still owns the world lock. The runtime drains native asynchronous writes and verifies the original saved solar metadata, exact Living Time record, finite monster state, growth policy and protected dependencies against their live owners. An ineligible stop records no new gameplay departure.

On return, the production recovery barrier runs before native levels or players are admitted. It reads the existing owners without invoking world initialization or presence recovery. Each batch plans detached after-images and records durable intent before installing any participant. The participants are:

| Participant | Exact native ownership |
| --- | --- |
| Solar metadata | Only `DayTime`, `neoDayTimeFraction` and `neoDayTimePerTick` in the original `level.dat`; elapsed `Time`, player data and other fields remain preserved |
| Living Time | The original clock SavedData, retaining epoch, settings, elapsed-game-time checkpoint and ecology anchor |
| Monster ecology | The original ecology SavedData, with existing identities, finite supplies, wounds, objective receipts and the ordinary daily kernel |

Replacements use forced temporary files, exclusive-world checks, exact before-image comparisons, atomic file replacement and original-file readback. The journal acknowledges an owner only after its actual installation. A restart can reconcile a completed installation whose acknowledgement was interrupted, without performing its paid outcome again. Later batches also verify the previous committed owner digests.

Completion stores a terminal resolution containing the exact committed prefix, excluded tail, cancelled remainder if any, owner roster and final native digests. Journal resolution consumes that terminal proof before the batch file is retired. Reopening an already applied receipt cannot create another practice, resource debit or elapsed interval. A later verified normal stop creates a distinct operation.

## Protected dependencies

The departure binds four digests: the original solar projection, exact saved clock, exact ecology owner, and the combined protected-world fingerprint. The latter preserves player dependencies, retained native incident completion paths and all unselected saved owners, including calendar preferences. It is reverified on every resume. Detached ecology candidates are checked before installation, so a candidate cannot delete or replace a retained campaign completion path.

Native launcher updates to `LastPlayed` and its normal `level.dat_old` rotation are accounted for explicitly. Other original player/elapsed-world data must match. Within recovery, backups and protected files must remain stable. Native Society startup reconciliation after the recovery barrier is ordinary provider behavior; a subsequent departure binds that new actual state rather than pretending it still equals an earlier operation's save.

The read-only Society parser has a separate bounded 64 MiB native NBT allocation allowance because a normally initialized original Society save exceeds the smaller clock-owner allocation budget. Compressed-file and total-audit limits remain bounded. Writable clock owners retain their original 16 MiB limit and depth bound.

## Interruption and explicit recovery

An interrupted active operation resumes its sealed proposal. A paused or blocked operation reports its exact operation UUID and the dependency that needs attention. Owner-directed recovery uses a JVM argument bound to that UUID:

```text
-Dhuntersgates.offlineRecoveryAction=resume:<operation-uuid>
-Dhuntersgates.offlineRecoveryAction=cancel:<operation-uuid>
```

Resume revalidates the original proof. Cancellation first reconciles any durable installation intent, then cancels only the uncommitted tail; it cannot erase a committed native prefix or refund already consumed resources. A mismatched operation UUID is rejected. Failed pre-level recovery blocks stale native world saving and player admission, preserving the recoverable files rather than loading partial state into gameplay.

The status command shows the policy and cap, journal sequence, sealed interval, admitted and excluded time, committed date and cancelled tail. Startup logs report bounded recovery progress. These guarantees cover the tested process-interruption boundaries and atomic filesystem operations; they are not a claim of power-loss tolerance on every storage device.

## Acceptance evidence

The `offline-audit-restart` Linux and Windows jobs run the existing audit sequence and a separate five-process enabled gameplay sequence. The latter uses five ordinary dedicated JVMs against one genuine saved world:

1. Native initialization, explicit owner adoption and an original final save produce departure one.
2. A test-only observation halts after the original ecology installation returns but before its durable acknowledgement.
3. The same sealed interval resumes to a coherent native completion, then halts before another departure can be recorded.
4. An already completed reopen preserves original owners without replay; a genuine normal stop creates departure two.
5. The second capped interval completes, then the actual disable command prevents a third departure.

The independent verifier parses retained original NBT and the native ecology binary, reconstructs all four departure fingerprints, checks prepared before/after images and committed-owner digests, and verifies real process exits and exact source/provider manifests. Controlled initial ecology, finite stock and calendar positions are disclosed by the fixture; the proof does not claim an unassisted long campaign or support for other offline domains.
