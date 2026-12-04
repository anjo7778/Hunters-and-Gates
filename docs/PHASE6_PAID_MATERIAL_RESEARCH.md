# Phase 6 paid material research

## Design boundary

The sanctuary laboratory may commission a bounded assay of one held, original
raw metal through an available existing blacksmith or equipment engineer. The
operation uses the reviewed native smelting recipe and the existing specialist
commission owner: one actual raw unit, one actual coal and the current native
gold labor fee enter its existing escrow. The normal specialist work cycle must
finish before the original native ingot can be collected. Inspection and a quote
remain read-only.

An assay is additive metadata on that paid order. A completed assay may record
one private discovery for its reviewed recipe in the existing System archive.
The receipt identifies the paid order, specialist, original input and output,
native recipe, labor fee and actual completed work. The archive remains a record
of an observed process; it grants no recipe unlock, item, XP, mana, rank or
quest reward. Legacy ordinary refining orders do not become research.

One pending assay per player and recipe prevents competing reservations, and a
persisted discovery prevents repeat research charges. The existing cancel path
returns the original material and fuel and refunds unused labor. Incomplete,
cancelled, foreign, unfunded or incompatible records cannot publish a
discovery. Collection first checkpoints the completed native Society order,
then checkpoints the same private archive before releasing the existing order's
output. This prevents a later restart from pairing an earlier unfinished order
with a newer discovery and prevents ordinary pruning from erasing its only
receipt. A failed checkpoint keeps the output in its current custody for retry.
This ordering does not introduce an atomic transaction across player inventory
and Society saves; ordinary item collection retains its existing owner rules.

The existing archive moves additively from schema 1 to schema 2. Old clear
history remains intact and gains no invented research. Unknown schemas or
malformed/duplicate research are preserved in quarantine. A missing optional
Hunter Society runtime leaves inspection and existing private history usable,
with paid specialist research unavailable.

## Acceptance

The v15 combined main, native-test and client-test source compiled. All four
`MaterialAssayTest` cases passed. The complete local unit run contained 754
cases: 753 passed, no failures/errors, and the one Windows-only provider case
was skipped on Linux.

The fresh full pack/city/transport/Society native run passed **58/58**, with
process exit 0, no missing, duplicate, failed or skipped selected cases. It
includes all three dedicated research cases, the actual owned sanctuary
laboratory command, the preceding 51 required Phase 6 cases, and the repaired
native wool-recipe/NPC-treasury regressions. Research checks cover original
held-stack conservation, real gold and coal, incomplete and foreign denial,
partial cancellation/refund, actual saved-order reload, a real host-file failure
and successful retry, current recipe removal, private receipt replay and
schema migration/quarantine.

The commission fixtures invoke the existing `CommerceService.advance` owner with
controlled day arguments. This is native commission transaction and work-
processing evidence; the fixtures do not establish that live server days
elapsed autonomously. The actual physical laboratory command is exercised at
the owner's panels and denied from its remote training area. The receipt does
not establish rendered research UI acceptance or separately qualify the new
research code with Society absent.

Original XML, build/runtime logs, and the exact pre-execution source and compiled
hashes are retained in
[`evidence/phase6-paid-material-research-v15/receipt.json`](evidence/phase6-paid-material-research-v15/receipt.json).
This is a local working-tree source snapshot, not an exact committed-head hosted
CI result. Later workshop interruption-harness changes require their own proof.
