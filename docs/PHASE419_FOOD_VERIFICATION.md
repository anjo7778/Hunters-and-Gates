# Combined candidate status

The historical isolated receipts below belong to their named source commits.
The current alpha.4 integration preserves the latest Phase 4 source and adds
legacy-wallet compatibility, real bank/service profiles and native new-world
selection evidence. Consult [the integration record](PHASE419_PHASE4_INTEGRATION.md)
for current scope; no old passing report certifies the combined head.

# Phase 4.19 verification record

This record preserves the initial verification findings and the resulting fixes
on the isolated draft branch. Consult [PR #192](https://github.com/anjo7778/Hunters-and-Gates/pull/192)
and its commit-matched workflow results for the latest acceptance status.
A pending check or a successful compile is not a gameplay pass.

## Credits extension

The current feature separates ordinary Credits from private System Gold and adds
an optional Lightman's Currency development profile. The earlier gold-denominated
results below are historical evidence for their named commits, not acceptance of
the new wallet implementation. Current acceptance requires unchanged private Gold
during public purchases, the matching saved Credits backend after rejoin, and the
exact source-derived native suites. The separate `Isolated Credits compatibility`
workflow also requires the published Lightman bank to be present and to own the
actual debited account. See [`PHASE419_CURRENCY.md`](PHASE419_CURRENCY.md) and the
commit-matched checks on PR #192 for the current result.

## Observed results

The first isolated source snapshot is commit
`842a5e7a842a8da783a093c5047d055c007bd8b2`, available in
[draft PR #192](https://github.com/anjo7778/Hunters-and-Gates/pull/192).

- The latest complete local Java unit run before the coffee and persistence
  additions passed 477 tests, with no failures, errors or skips.
- The baseline workflow for that snapshot passed all 379 Python tests and its
  asset provenance check. Local checks of the later coffee additions validate 65
  licensed asset records, 36 standalone economy tests and 21 evidence-tool tests.
- Java 21 compilation of production, native GameTest and rendered client test
  sources succeeded after the coffee, binary NBT and menu-rendering fixes.
  The development addon JAR was built; no release artifact was published.
- Native baseline runs completed 486 tests (two failures) and a separate city
  profile completed 520 tests (one failure). The shared failing save assertion
  compared JSON object serialization order; the other failure was a physical
  courier route timeout. They are recorded as failures, not counted as passes.
- The rendered food fixture commissioned all nineteen premises, displayed menus
  and completed an actual purchase: six native gold debited and one baked potato
  delivered. Save/rejoin then failed because the 426,447-byte ledger exceeded
  NBT StringTag's writeUTF limit. No saved-world acceptance is claimed for it.
- Initial focused native profiles failed at bootstrap because their shared test
  metadata referenced a city-only mixin absent from the focused classes.
- The baseline rendered client, both independent city generation orders and
  the city-disabled control passed on that initial source snapshot.

Evidence for that snapshot:
[food workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47147831827)
and [baseline workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47147831686).

## Native acceptance and completed rendered journey

Commit `900b50b515974fd3d2dcfa7dfddf842d1c026385` passed all three native food
profiles in [run 47152062311](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47152062311):
all nine food artifacts, food with Hunter Society absent, and optional food mods
absent. Each passed 478 Java unit tests and all 40 current food GameTests, with
zero failures, errors or skips. The strict source/fixture/hash verifier accepted
each native profile. This includes large compressed NBT saves, legacy migration,
quarantine, real crop/coffee custody and the physically blocked courier route.

The rendered fixture on that commit completed all 43 scheduled checks and seven
captures, including an actual six-gold baked-potato purchase (1000 to 994 gold),
disconnect and rejoin. The purchased native item and the same nineteen-premise
district survived. Total food-ledger money remained 68,560 across save/rejoin.
All seven original captures were retained for visual inspection. The final
evidence command exposed a renamed receipt-wait label in its expected checklist;
the following correction matches the exact runtime label and adds a regression
that compares every scheduled Java step and capture with the verifier contract.
It does not reduce the 43 checks or seven required captures.

The existing NeoForge compatibility workflow also passed all 379 Python tests
and the real baseline pack startup, tick, save and shutdown on that commit.
Its [run 47152077254](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47152077254)
is separate from the optional food fixture. Final current-source workflow status
and artifacts remain linked from PR #192.

## Corrections following that source snapshot

- Strict bounded UTF-8 ByteArrayTag persistence, legacy short-string migration,
  large compressed NBT stream roundtrip, and malformed/oversized byte quarantine.
- Complete semantic ledger comparison plus exact remaining NBT metadata for the
  purchase ownership/nonce regression; object key order has no semantic meaning.
- Focused test resources omit only the unavailable city test mixin; full native
  test resources remain unchanged.
- Menu content is drawn after Minecraft's background blur, so wallet, prices,
  stock counts and receipt text remain legible.
- Coffee and oven fries have real native items, recipes and finite production
  inputs. Coffee plants use their own paid greenhouse seed custody.
- Assigned courier route control and diagnostics are tightened while retaining
  the full physical route and blocked-road regression.

## Acceptance requirements

The current source must pass its complete unit suite and every discovered food
native GameTest in three profiles: full food runtime, food with optional Hunter
Society absent, and the managed runtime without the optional food mods. The
rendered client must then provide all required checks, all seven valid captures,
actual native money/item settlement, and actual disconnect/rejoin of the same
saved district. Captures require visual inspection as well as machine validation.

The exact commit-specific workflow artifacts and checks are authoritative. This
record does not replace the strict evidence verifier. The initial six captures
were visually inspected and revealed the blur defect that is now corrected in
source; that review does not validate the corrected rendering until rerun.

No active pack, saved player world, deployment, release or Test Studio activation
was changed. Local game runs that exhausted available memory are not acceptance
results. The local workspace subsequently became unavailable; remaining source
fixes were recovered through GitHub and must be validated on the CI runner.
The dedicated feature workflow has no publication or deployment job.
