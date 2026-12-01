# Ki — implementation status

Owner: `physical-energy`. Stable family ID: `ki`.

Full-family acceptance: **pending**. Preserved registration, starter or component
evidence does not establish complete moveset, mastery, Transcendence, Authority,
fusion, balance or performance acceptance. Keep unverified content explicit.

## Preserved checkpoint row

| Ki | Ki Volley; Focused Wave; Ki Authority | ki_authority — signature | Passed locally | Passed locally | Pending |

## Lane evidence

Record source SHA, commands, native outcomes, rendered artifact links, counters,
cleanup/save checks and remaining shared-interface requests here. Do not commit
runtime worlds, private logs, credentials or third-party mod JARs.

## Physical and energy lane — first contribution

Branch point: `09715a8d83e702d53210b8a11a768352b99ec642` (verified READY).
Branch: `power/physical-energy`; PR target: `feature/complete-power-families`.

Family asset research is **in progress**, recorded in `research.json`. Matching mod candidates, permission exclusions, retained licensed sprites and missing visual components are explicit. No new donor assets or gameplay dependency were imported. In-game visual completion is not claimed.

First implementation wave adds Ki Sense, Ki Screen, Ki Dash, Focused Lance, Pressure Ring and Spiral Wave. The lance and travelling helix use one canonical interruptible controller, finite target/exposure budgets, current terrain clipping and original production geometry. Native and rendered verification results will be recorded after execution.

Energy Circulation, Wave Clash, Ki Bastion, Perfect Circulation, full mastery playthroughs and crowded acceptance remain pending. The legacy three skills and saved names are retained. This is **not a complete Ki family**.

### Concrete shared-interface requests

**PHY-004: Cancel only one controller-owned canonical effect/channel.** Leased controller removal ends its own entity, but a retained canonical StepLease is not a public handle for releasing only that controller's shared barrier/control/status effects.

Input: Existing canonical source lease plus owned effect handle, reason, and any permitted paid channel replacement.

Expected result: Immediate source-specific cleanup while unrelated status contributions, skills, mastery and native cooldowns remain intact.

Acceptance: Severed Chakra threads release their targets immediately; switching Ki attack/screen/movement removes the old channel and never duplicates paid allocation or refunds spent energy.

**PHY-005: Native attributed resource/recovery transfer transaction.** Current family SPI supports native upkeep, but has no canonical ally transfer or confirmed-wound conversion transaction across player mana and managed-NPC fatigue owners.

Input: Hostile source receipt, finite actually-paid input, conversion loss/cap, eligible consenting ally, source lease and native reserve policy.

Expected result: Native-owner-approved transfer or recent-wound recovery without directly writing MP/fatigue/HP ledgers or introducing another energy pool.

Acceptance: Self/ally/own-reflected input cannot refill; transfers cannot form positive cycles; at-cap output wastes/declines rather than creates energy; NPCs need no fabricated player mana.

**PHY-009: Shared research fixture must accept honest worker research.** Repository test test_current_74_family_scaffolds_are_honestly_pending_and_pure in tests/test_family_research.py requires every real family record to be pending with zero candidates. Mandatory worker research necessarily breaks that assertion.

Input: A valid family research.json with status in_progress, documented rejected mod candidates and reused hash-verified shared assets; no new art.

Expected result: Test scaffold initialization/purity on an explicit fresh fixture, while real source checks validate legal statuses, canonical references and evidence without requiring untouched pending records.

Acceptance: Run python -m unittest discover -s tests -q after research is authored. Current run: 174 collected, one failure at this assertion, one Windows skip. No worker edit to shared tests is made.

These requests are content contracts for lead review, not independently implemented shared engine replacements. Family code must not fabricate guard/trial receipts, mutate native resources directly, grant Authority, or introduce a second persistent character owner.

## First-wave verification

- Deterministic family generation passes: 74 families / 283 abilities; all inherited IDs and names preserved.
- Asset verifier passes all 67 existing licensed records; no new donor files imported.
- Java 21 build, all test source sets and 194 JVM tests pass.
- Native full-pack `runGameTestServer` passes all 400 tests, including player/NPC use of all six additions and the three dedicated trajectory tests.
- Repository checks collect 174 cases: 172 pass, one Windows skip, and one shared research-scaffold assertion fails (PHY-009). Shared test source is left unchanged.
- Absent-Society build/native gate and actual rendered client remain pending at this checkpoint. No crowded Ki performance or complete mastery/Transcendence acceptance is claimed.

Commands from repository root: `python tools/family_content.py generate --write`, `python tools/family_content.py generate --check`, `python tools/verify_asset_library.py`, `python -m unittest discover -s tests -q`; from `addon`: `gradlew.bat --no-daemon -PfullPackRuntime=true build compileGameTestJava compileClientTestJava` and `gradlew.bat --no-daemon -PfullPackRuntime=true runGameTestServer`. All worlds and outputs are confined to this lane checkout.

### PHY-009 resolved by the lead

The lead published `516617f44f3dc761f81119239452f297c2bb5a1c` before this contribution PR. This lane has now consumed that exact correction together with the READY attestation. It tests fresh scaffolds separately from valid real research progress. No worker-authored shared test or engine change was made. The earlier failing run remains historical evidence; a full repository rerun follows.
