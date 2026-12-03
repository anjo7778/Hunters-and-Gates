# Phase 6 native completion acceptance

This record follows the isolated `integration/phase6-native-completion-20261203`
candidate. The branch preserves the reviewed native history integration and the
existing Phase 6 stack. It does not change the active pack, publish a release,
or declare that Phase 6 has passed all acceptance gates.

## Implemented and exercised

- Native gate preparation now retains only an authenticated, bounded pending
  entry across the original biome poll. Removing that one fix reproduces the
  rejected entry; the corrected original callback admits its actual participant.
- New worlds use the native unlimited player-level setting. Existing explicitly
  saved caps round-trip unchanged; there is no second XP, stat, or mana owner.
- The private sanctuary has owner-scoped native target and sparring sessions,
  nonlethal containment, exact original vault custody, and recovery/cleanup
  checks. The native entry/combat/recovery journey passed. Rendered client and
  actual reconnect acceptance is a separate gate.
- Thirty-six exact ordinary melee weapons have bounded tournament admission.
  Assigned noncanonical native Fighter/MELEE and Tanker/HEAVY loadouts may
  automatically select paid originals. Actual native attacks, original wear,
  redraw/save/reload, and unsupported-role denial are tested. NPC reach,
  knockback, new animation contracts, and ranged weapon mechanics are not
  inferred from held-weapon damage.
- An actual paid autonomous workshop cycle completed through ordinary native
  scheduler and machine ticks and reopened without duplicate output. The
  production activation policy is still subject to its remaining qualification.
- Society checkpoint serialization now fails on an unrepresentable native NBT
  string instead of publishing the native convenience writer's lossy fallback.
  Valid compressed output remains byte-for-byte compatible with native NBT.

## Completed diagnostic receipts

These receipts identify their exact compiled classes and resources. They were
captured while the integration work was uncommitted and therefore make no
claim that a final source commit or release has passed.

| Scope | Completed result | Receipt |
| --- | --- | --- |
| Final automatic NPC selection and ordinary tournament admission | 23 required native tests passed, no missing, duplicate, failed, or skipped cases | [Native admission](evidence/phase6-native-melee-admission-v7.json) |
| Combined mandatory workshop, entry, cap, custody, and melee regressions | Exactly all 50 required native tests passed in a fresh disposable world, including the workshop after the strict writer change | [Combined native preflight](evidence/phase6-native-preflight-v8.json) |
| Strict Society persistence and valid-format compatibility | 736 JUnit cases: 735 passed, zero failed, one explicitly Windows-only test skipped on Linux | [Strict writer](evidence/phase6-atomic-save-strict-writer.json) |
| Python tooling and acceptance checks | 488 passed in the v8 diagnostic run | Retained local test log; the final source must rerun its current suite |

The first rendered v7 attempt was terminated by the host with exit signal 9
after 952 recorded checks and 78 captures in the main report. Its status was
still `running`; it did not reach sanctuary scenes and is not a successful
rendered-client or reconnect result. The local runner will retry with a smaller
heap and bounded software-renderer workers without changing scenarios,
assertions, or their deadlines.

The first dedicated genuine God acquisition attempt completed native public
gate opening, native solo confirmation, original instance generation and
entry, and all 20 original ore placements. It then failed because its fixture
incorrectly required a trigger box where the pinned native encounter instead
activates from loaded marker chunks. Its failed XML is retained; acquisition
acceptance requires the corrected actual boss/death/drop path to pass.

## Remaining completion gates

1. Complete and exercise persisted individual exceptional-creature objectives
   within the existing conserved ecology owner; colony tactical posture alone
   does not satisfy the accepted independent-objective scope.
2. Finish genuine God boss acquisition, original core and independent rare-roll
   receipts, native file reload, and replay denial in its dedicated fresh world.
3. Complete the full rendered client, including sanctuary, original vault
   transfers, save/reconnect, and the native upper-gate scenes; inspect the
   original captures and require all strict verifiers.
4. Run the complete native and optional-Society-absent suites and the required
   city/transport compatibility checks on the reconciled source. The 50-case
   preflight is not a substitute for these suites.
5. Execute the actual Windows lock/restart and native workshop qualification;
   Linux skips are not Windows evidence.
6. Reconcile necessary reviewed upstream fixes without rewriting concurrent
   work, then require the exact final source's hosted acceptance and any
   publication/activation gates before changing the active pack.
