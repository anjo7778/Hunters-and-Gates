# Earth — implementation status

Owner: `elemental`. Stable family ID: `earth`.

Full-family acceptance: **pending**. Preserved registration, starter or component
evidence does not establish complete moveset, mastery, Transcendence, Authority,
fusion, balance or performance acceptance. Keep unverified content explicit.

## Preserved checkpoint row

| Earth | Stone Spear; Earth Bastion; Earth Authority | earth_authority — signature | Passed locally | Passed locally | Pending |

## Lane evidence

Record source SHA, commands, native outcomes, rendered artifact links, counters,
cleanup/save checks and remaining shared-interface requests here. Do not commit
runtime worlds, private logs, credentials or third-party mod JARs.

## Elemental lane — first acceptance wave

Branch `power/elemental` starts at verified READY source
`09715a8d83e702d53210b8a11a768352b99ec642`.

The family research record now identifies matching files at an exact official
mod source commit and preserves the prior permission exclusions. Supporting
Kenney sprites are reused with verified canonical hashes. No donor art/audio,
new runtime dependency or generated aggregate is committed. Research remains
**in progress**: missing geometry, sound audition, permitted alternatives and
actual family-specific rendered comparisons remain explicitly listed.

The expanded moveset and unique Transcendence are still pending; this research
record does not implement or certify them. Existing starter behavior is preserved.

Shared requests ELEM-002 (source-owned marks, confirmed finite interceptions
and wound-ledger healing) and ELEM-003 (validated owned-node routed damage with
a conserved split budget) are accepted by the lead and pending implementation.
Use their reviewed interfaces when supplied; do not bypass actor line of sight,
native eligibility, resource admission or useful-outcome credit.

## Grounded Earth component wave — verified, awaiting integration

Advanced Fault Line (`earth_fault_line`) sends four stone eruptions forward in
sequence. Master Terraced Battlefield (`earth_terraced_battlefield`) sustains
nine prepared sectors. One canonical leased controller owns each cast. Confirmed
native hits briefly bind grounded hostiles through the shared control owner;
cleanup releases only that source's bindings. NPC admission requires a live
native target on the same supported ground plane and a clear loaded sightline.

Support gaps, airborne or hovering targets, blocked paths and obstacles inside
the full visible stone extrusion counter both techniques. Support is rechecked
throughout the cast. These constructs never place blocks, produce drops or
provide physical cover. The native Stone/Deepslate models are runtime references;
the bounded layered rise and warning-ring animation is original family code.
No donor bytes or runtime dependency were added. All legacy Earth IDs remain.

Verified local code source: `fd5ecb3d95b9f6dcac08b981ba51b2e727f68ce2`.
The Earth implementation and probes are identical at submitted PR head
`9fd19235e23b560c0e47b5f06136d08fdd4895d7`; that head also incorporates the
lead's reviewed integration fixes. [PR #25 hosted gates](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46692323770)
passed on merge checkout `a26fd80903c5c3b895fbad549f69745110a13703`
against integration base `e887d40f3043b30474e3b40691b375d420ca19aa`.
The separate repository compatibility workflow passed as well.

- `python tools/family_content.py generate --check`: 74 families, 279 abilities.
  Authored sources only are submitted; generated aggregates remain unstaged.
- `python -m unittest discover -s tests -q`: 175 local tests, one platform skip;
  the hosted merge checkout passed the newer lead suite of 178 tests.
- `gradlew.bat --no-daemon -PfullPackRuntime=true build`: 196 local JVM tests.
- `gradlew.bat --no-daemon -PfullPackRuntime=true runGameTestServer`:
  403 local native tests; 413 on the hosted merge checkout.
- `gradlew.bat --no-daemon -PfullPackRuntime=true -PwithoutSociety=true runGameTestServer`:
  205 local native tests; 214 on the hosted merge checkout.
- `gradlew.bat --no-daemon -PfullPackRuntime=true runClientSmoke` and
  `python tools/verify_client_smoke.py` with `GITHUB_SHA` set to the local code
  source above: 3,250 checks, 403 captures, independent verification of all 279
  abilities including firing stages. Hosted rendered verification also passed.
- `python tools/verify_asset_library.py --jar addon/build/libs/huntersgates-0.6.0-alpha.1.jar`:
  67 asset records and all packaged notices verified.

The native matrix observes real paid player and NPC casts, one live canonical
controller, expected finite nodes and actual hostile HP loss. Dedicated Earth
tests verify party safety, unchanged blocks, source-specific root cleanup,
support severance and denied air/hover/side-obstruction/gap casts without payment
or allocation. Restoring clear supported ground then permits a paid cast,
providing a positive control for those negative cases. Test fixtures select
Master Earth; this wave does not establish its six-stage mastery journey.

Actual production-renderer captures were inspected. Their local SHA-256 records
and source are retained in `research.json`, under
`test-results/powers/elemental-earth/`; hosted artifacts are attached to the run
above. The earlier 2596f36 whole-client result was rejected for an unrelated
legacy `weapon_morphing_2` charging-only capture at age 5. That failed record was
retained and reported to the lead; no verifier or foreign family was modified.
The final local and hosted runs passed unchanged verification.

Full Earth acceptance remains **pending**: other moves, Worldbearing Foundation,
six-stage native mastery, refined sound/assets, natural resource balance,
crowded workloads and fusion. ELEM-002 and ELEM-003 remain lead-owned pending
shared APIs. This wave adds no Authority route, progression owner or release pin.

## Review correction — preserve surviving activation offsets

Source `10c282b91f63d7898c2cbb55f240f099acff2b87` corrects the lead's sequencing finding:
each logical stone cell retains its original ordinal. Both server activation and
published renderer phase use that immutable offset after a silhouette is removed.
A removed early cell can no longer advance a later cell's warning or damage.

Two additional native regressions remove an early or middle wide silhouette
outside the narrow center route while preserving the later connected cells.
They require the original third cell to retain phase -4 and unchanged hostile HP
at age 20, reach phase 0 only at its authored age 24, and still cause a real
admitted native hit at age 30. Both regressions pass in the full 415-test native
suite and the 216-test absent-Society suite, using the same commands above.
No mastery follow-up, Wind content, shared code or asset change is included.
Refreshed hosted build/rendered checks for the submitted correction remain
pending; the previous hosted/rendered receipts above retain their original scope.

## Native six-stage mastery acceptance

Local source `d55e9cb85cd1ddf629f725bf8be05d002166081c` verifies all five
authored transitions from Beginner through Transcendent using Stone Spear hits and Earth Bastion prevention compared with actual unprotected hostile damage.
Each stage checks its stable challenge ID, next-stage order and native save
codec. The journey uses real quiet encounter windows (including 650-tick gaps),
without mastery seeds, receipt injection, world-clock changes or level/rank/
System grants. Master combinations require both techniques' actual outcomes.

Both isolated native commands passed on that source:
`gradlew.bat --no-daemon -PfullPackRuntime=true runGameTestServer` (419 tests)
and `gradlew.bat --no-daemon -PfullPackRuntime=true -PwithoutSociety=true runGameTestServer`
(221 tests). Every one of the 13 assigned families reached all five milestones
in both configurations. Exact-source logs/XML and a compact receipt are retained
outside source control. The production runtime is unchanged by this test wave.

Fixtures explicitly refill mana/health, clear cast cooldowns and restore target
positions. Lightning's real native attack uses fixture base strength 6 so it
exceeds the authored useful-damage floor; no shared threshold was lowered.
Independent negative guard tests seed Intermediate only to isolate rejection
of idle, environmental, temporary and repeated-tick guard outcomes. These are
not natural resource, physical-input or human-paced combat playthroughs.

This establishes authored mastery reachability, not completion of the expanded
moveset, unique Transcendence, full NPC tactics, balance, crowded workload or
fusion. Those remaining acceptance items and shared API dependencies stay open.
