# Failure-only tournament return observation

This is a reviewed diagnostic proposal against exact PR206 head `2be1a446c9cba652d411e6a87cf6c07633cb7bcd` and executed merge `cb7bf5cd543d3da0e149a0a61858338d87b807ba`, tree `3433c7a1faa079f1da73576db6866569741b94b0`. It is observation only: compilation and an actual native execution remain pending, and no original failure cause is established.

## Why these facts are needed

Original modern-native run47274969211/job144846976878/artifact15814859630 contains a failure of `nativeTournamentReturnMovesOnlyAfterSectionTraversal`. The original XML reports its five-part terminal assertion without the failing constituent. Its preceding assertion had accepted the original HIDDEN transition, unchanged actor position, retained saved return tag and pending TOURNAMENT callback. The current CORE job separately passed this same source regression in full and Society-absent profiles; those separate passes do not override the failed modern job.

The complete failed original archive and source review are preserved in `../phase6-pr206-modern-native-cb7bf5cd/`. The original full-log recovery was unavailable, so the new observation writes a bounded file into the folder already retained by the unchanged modern collector.

## Exact one-file delta

The candidate changes only `addon/src/gameTest/java/com/huntersandgates/test/EntityDepartureGameTests.java`, original blob `5604edc51cb8c88284a4fe013ff510f08da09fe7` to `4be061794c037345f35c520408aed7abbe61ceac`. [candidate.patch](candidate.patch) is `b553e771cb752c0bcfab6e243c7476a387ba6ea9`. [source-manifest.json](source-manifest.json) records byte/SHA256 identities and the exact unchanged predicate proof.

The original conjunction is evaluated once, in its original order, into a boolean. Only when false does the observer read the already-held original actor, start/destination, two original witnesses, existing return-tag scalars, cleanup-map flags and health/position facts. The original assertion/message executes in `finally`, so reporting or file errors cannot turn the frozen failure into success or substitute an observer exception for it.

The recorded individual conjuncts are explicitly post-predicate snapshots. They do not pretend every short-circuited original operand was previously evaluated. The record includes original and current health, current max health, exact actor/witness UUIDs, removed/removal-reason/tick/position values, remaining return destination if present, and any/combat/tournament pending flags. It does not read destination chunks, collision/support/liquid, native admission, authority services or any new clock. Intermediate Post-drain pose and health remain unmeasured.

The successful path performs no reporting or snapshot reads. The original100-tick test annotation, one-delay callback, HIDDEN→TICKING code, actor/owner/witness identities, movement/cleanup and explicit synchronous departure assertions are unchanged. Removing only the wrapper and helper reconstructs the original source byte-for-byte. No production or workflow is changed.

## Retention and bounds

At most the two already-held witnesses are serialized. JSON is bounded to8,192 UTF8 bytes and512 characters per line. Under the existing native working directories it writes exactly one profile-specific file:

- `addon/build/modern-native-evidence/full-tournament-return-failure-observation.json`
- `addon/build/modern-native-evidence/without-society-tournament-return-failure-observation.json`

The existing always-run modern collector retains this sibling directory without clearing it, and the artifact upload includes the directory as a whole. This retention statement applies to that modern job; it is not a new claim about unrelated collectors. Missing profile, payload bounds or I/O failure are explicit and leave the original assertion unchanged.

[The independent peer review](independent-client-review.json) verifies the exact source reconstruction, public pure pending-map accessors, success-path scope, finally guarantee and collector retention. It makes no compile, native or cause claim. Root owns any branch, launch, source integration and qualification decision; this handoff creates no ref.
