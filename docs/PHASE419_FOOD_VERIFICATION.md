# Phase 4.19 verification record

This record preserves the initial verification findings and the resulting fixes
on the isolated draft branch. Consult [PR #192](https://github.com/anjo7778/Hunters-and-Gates/pull/192)
and its commit-matched workflow results for the latest acceptance status.
A pending check or a successful compile is not a gameplay pass.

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
