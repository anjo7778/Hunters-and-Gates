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
- Exceptional creatures now persist individual observed-threat and recovery
  objectives inside the existing conserved ecology checkpoint. The native
  fixture exercised ordinary observation, pathfinding, actual attacks, a
  cancelled lethal event, the subsequently accepted death, the original
  casualty consequence, reload and replay denial. No extra faction or
  progression owner was introduced.
- Genuine God acquisition passed in a dedicated fresh world: public native
  opening and admission, original room generation and ore, the original boss
  and protection intervals, actual attacks, one death/drop and one picked-up
  core. Independent crystal and treasure rolls legitimately returned NONE;
  persisted receipts and exact native inventory survived file reload without
  rerolls or duplicate acquisition.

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
| Genuine native God acquisition | One required dedicated native case passed; original boss, 46 native attack attempts, 36 positive hits, one real death and original core pickup | [God acquisition v11](evidence/phase6-native-god-acquisition-v11/result.json) |
| Independent exceptional objectives | Seven objective JUnit cases and the actual native objective/combat/reload case passed | [Exceptional objectives v12](evidence/phase6-exceptional-objectives-v12/receipt.json) |
| Complete optional-Society-absent runtime | All 410 native tests passed, zero failures/errors/skips; 76 isolated holders, ten SHA-verified runtime jars and no Hunter Society runtime | [Optional absence v13](evidence/phase6-optional-absence-v13/receipt.json) |

The later v12 combined diagnostic ran 58 native cases: 56 passed, including all
51 currently mandatory preflight cases, while two additional AIR tests failed
before flight because their disposable fixture reused an existing native
identity. The fixture now uses unique owned identities and ordered cleanup;
the repaired positive cases still require execution. This 58-case diagnostic
is not the complete native suite. Its Java build ran 750 JUnit cases: 749
passed and one explicitly Windows-only case was skipped.

The first rendered v7 attempt was terminated by the host with exit signal 9
after 952 recorded checks and 78 captures in the main report. Its status was
still `running`; it did not reach sanctuary scenes and is not a successful
rendered-client or reconnect result. A second local run with a smaller heap
and bounded software-renderer workers was also terminated by the host, after
172 checks and 14 captures. Neither attempt changes the acceptance deadline
or establishes rendered success.

The hosted client on PR #183's `05738461` checkpoint reached 2,666 checks and
301 captures. It entered the sanctuary and deposited the exact worn original
through the native vault menu, then failed the existing 120-second capture
deadline: all 3,587 frame attempts were rejected because the native chest
screen was missing from the capture allowlist. The narrow correction requires
the exact sanctuary capture, synchronized owner/scene/original stack and the
same native menu object; unrelated chest screens remain ineligible. All 66
client-verifier cases pass, but a completed rendered rerun is still required.
See the [original hosted receipt](evidence/phase6-sanctuary-client-05738461/receipt.json).

On that same checkpoint, actual Windows execution passed all 50 then-required
native cases and eight of nine checkpoint JUnit cases. The failed child JVM
could not open its Unicode path before attempting a save. The harness now
transports the path as ASCII Base64 and decodes explicit UTF-8, with exact
canonical-path receipts after both original-file reads. Production persistence,
real file locks, abrupt exit and recovery assertions remain unchanged. Actual
Windows rerun is required; Linux results cannot replace it. See the
[original Windows qualification](evidence/phase6-windows-save-restart-05738461/manifest.json).

Hosted core, city and modern suites also exposed a wrong vanilla wool recipe
identifier and a fixture assertion against the player-guild treasury instead
of the native NPC-guild treasury. City/modern additionally exposed a red-gate
return failure. The ferry watchdog stopped while synchronously loading a
coastal endpoint chunk, before payment or travel. These failures are retained
and require their own repairs and reruns; they are not covered by the earlier
mandatory preflight or by an unrelated landmark fix.

## Remaining completion gates

1. Complete and exercise paid laboratory research using actual materials,
   native specialist work, existing commission escrow and the private System
   archive. Recipe inspection alone does not establish the accepted active
   research capability.
2. Revalidate all changed source together, including the already exercised
   genuine God acquisition and independent exceptional objectives. Earlier
   diagnostic manifests identify their own compiled artifacts, not a later
   candidate commit.
3. Complete the full rendered client, including sanctuary, original vault
   transfers, save/reconnect, and the native upper-gate scenes; inspect the
   original captures and require all strict verifiers.
4. Run the complete native and optional-Society-absent suites and the required
   city/transport compatibility checks on the reconciled source. The 51-case
   preflight is not a substitute for these suites.
5. Execute the actual Windows lock/restart and native workshop qualification;
   Linux skips are not Windows evidence.
6. Reconcile necessary reviewed upstream fixes without rewriting concurrent
   work, then require the exact final source's hosted acceptance and any
   publication/activation gates before changing the active pack.
