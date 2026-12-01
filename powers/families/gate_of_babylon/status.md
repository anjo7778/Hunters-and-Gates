# Gate of Babylon â€” implementation status

Owner: `summons-weapons`. Stable family ID: `gate_of_babylon`.

Full-family acceptance: **pending**. Preserved registration, starter or component
evidence does not establish complete moveset, mastery, Transcendence, Authority,
fusion, balance or performance acceptance. Keep unverified content explicit.

## Preserved checkpoint row

| Gate of Babylon | Royal Treasury; Golden Bulwark; Gate of Babylon Authority | gate_of_babylon_authority â€” signature | Passed locally | Passed locally | Pending |

## Lane evidence

Branch point: verified READY `09715a8d83e702d53210b8a11a768352b99ec642`.
This is the first summons/weapons contribution wave; the other eight assigned
families remain separate work. No release or installed-instance changes.

The treasury now uses one leased family controller with up to 64 independently
posed portal/weapon channels. A channel cannot stay an open portal or shutter
while its weapon flies. Catalogue commands cycle only ready channels; retired
shutters cannot be restored. Actual hits can occupy short source-owned net
bindings. Returned Armament requires a real hostile interception before firing
that same channel as its counterweapon. Dominion reserves defensive channels,
retains survivors through a real return flight, and pays native upkeep only for
useful new volleys/interceptions. The three legacy IDs, names, native costs and
cooldowns remain; Golden Bulwark's native barrier is retained unchanged. The
historical Authority skill remains a signature and grants no true Authority.

Ten additional registered techniques: Treasury Catalogue, Golden Shutter,
Crossfire Treasury, Weapon Gate Net, Royal Cover, Returned Armament, King's
Procession, Vault Rampart, Royal Treasury Dominion and manual Treasury Rain.
The authored five transition IDs are retained; higher challenges now require
actual interceptions or coordinated formation outcomes rather than idle casts.
The later useful-outcome mastery acceptance below supersedes that initial pending state.

Local candidate checks on 2026-12-01:

- Deterministic `python tools/family_content.py generate --write` and
  `generate --check`: passed, 74 families / 287 aggregate skills.
- Java 21 `gradlew.bat --no-daemon -PfullPackRuntime=true compileJava
  compileTestJava compileGameTestJava compileClientTestJava test`: passed,
  199 JVM tests including five conserved-allocation tests.
- `gradlew.bat --no-daemon -PfullPackRuntime=true runGameTestServer`: all
  402 required native GameTests passed. Includes all treasury player/NPC casts
  plus dedicated real 64-channel damage/exposure, native ally protection,
  single native payment, occlusion/binding safety, finite interception,
  reserve denial, invalid mode, unearned access, no-save and session cleanup.
- The same native command with `-PwithoutSociety=true`: all 204 required
  GameTests passed in a separate generated world.
- `python tools/verify_asset_library.py`: all 67 inherited records/notices
  passed. Matching FateUBW and Mahou donor art is excluded for lack of reuse
  permission. Existing approved CC0 weapon meshes/notices are reused.
- Repository suite after the lead's approved shared research-fixture fix:
  175 tests passed / one skip / zero failures at `d2bfac1` (917.5 seconds).
  The former READY scaffold-only assertion is fixed by lead commit `516617f`.
  The lead's subsequent immutable-source ownership fix `e887d40` is merged;
  its three real-Git regressions also pass locally. Hosted exact-source
  `ac35538` build job `142802512704` passed ownership, generation, assets,
  build/unit checks and both native configurations.
- First actual full-pack rendered run on the first contribution passed 3,440
  checks and 430 captures, with all 287 skills and the independent evidence
  verifier passing. Human inspection of the real treasury frames found rear
  aperture visibility and additive shutter washout defects. The next renderer
  revision uses cached-circle, two-sided opaque bronze/gold apertures and
  shutters. A fresh actual client on implementation commit
  `abd38a9098901afcf325e70985eee7614f77615c` again passed 3,440 checks / 430
  captures and the independent verifier for all 287 skills. The corrected
  32-portal wall, vault and 64-portal overhead captures were visually inspected;
  their gold apertures now remain visible from the rear camera angle. This
  closes those two component defects, not the pending full-family acceptance.

All local runtime dependencies, test worlds, logs and screenshots are isolated
ignored outputs of this worktree. Generated global JSON/provider indexes are
locally regenerated for tests and excluded from the contribution commit.

## Useful-outcome mastery acceptance

The new family-scoped `TreasuryMasteryPlaythrough` starts with a genuinely
Beginner Gate record and earns all five stable challenge IDs through 33 real
useful combat outcomes. It uses native paid casts, independent eligible hostile
witnesses, actual 700-tick encounter spacing, real Bulwark guards and a Royal
Treasury / Golden Shutter interception combination. No challenge receipt,
earned stage, world clock, native cooldown or Authority field is injected.

Between-encounter fixture reserve setup is explicit, as in the existing native
matrix. No refill occurs between the combination's two paid casts or during
the Transcendent observation. The embedded test transport calls the same
native-learning synchronization used by PlayerTick after an earned stage;
that service only reads the actual earned record. The journey then casts
earned Royal Treasury Dominion and verifies surviving channels return, later
volleys cause actual hits and useful automation spends native upkeep. Native
level, rank and System ownership remain unchanged; portfolio codec round-trip
retains all earned transitions.

With reviewed shared API `eb3bcc8`, CI fix `e887d40`, the integrated Fire
acceptance tests and this journey, all **415 full-pack / 216 without-Society**
native tests pass in fresh isolated worlds. Prior local implementation JVM
count was 199; the current combined hosted build/unit job also passed before
this test-only journey addition. Production and client renderer inputs remain
unchanged by the journey.

The four source-matched visual research references under logical receipt prefix
`test-results/gate-abd38a9/` map to the retained local
`work/receipts/gate-abd38a9/client-evidence/` archive and exported evidence
images; they are not committed screenshots or new asset bytes. Each reference
records the actual implementation SHA and image SHA-256.

## Gate review regressions

The controller closes its own execution path before source cleanup and rechecks
that state after native damage, control, upkeep and release boundaries. A
synchronous native damage listener may discard this exact treasury or clear
the owner's family constructs while the actor/session lease remains valid;
neither path may resume pinning, later hits, allocation changes or commands.
The admitted first hit and native cast payment remain, and unrelated movement
effects survive. A later stale tick also cannot resume the removed controller.

Dominion now preflights a clear READY channel in the current opening's batch
before requesting native upkeep. Terrain that blocks every offensive aperture
while a reserved shutter and hostile LOS remain clear causes no volley and no
mana or fatigue debit. The native matrix proves this with both a real paid
player cast and a managed NPC cast, then retains the ordinary useful-hit proof.
The existing useful-upkeep and reserve tests remain green.

The fixed source passes the full build, client-test compilation, **201 JVM /
418 full-pack native / 219 without-Society native** tests. Generation and the
three immutable-source ownership regressions also pass. As a negative control,
the identical new native tests were run with the exact pre-fix controller:
five failures reproduce both late-root cancellation paths and all three
blocked-opening resource checks. Restoring the fixed controller byte for byte
returns the full native suite to green. These changes add no renderer or asset
bytes; the prior rendered receipt above remains historical, and fresh hosted
exact-head gates are required for this review revision.

## Shared requests and unfinished acceptance

SW-001: expose existing persisted `AutomationControls` through a family-scoped
capability provider, consumed by `PowerPreferences.features/configure` and the
existing archive/commands. Gate reads its existing portfolio defaults; UI and
command admission remain lead-owned pending work. Required check: editing
Gate offense/defense/reserves changes its next useful autonomous operation
while preserving manual formations, native mana, mastery and other families.

SW-002: the remaining summon families need the reviewed leased attackable
LivingEntity role/model seam, including family-owned renderer/resource dispatch
for original atlases and useful authored clips. Retain native owner/session,
target/reward policy, finite leaders and cleanup; larger hosts stay controller
nodes. Wolf/stag and the existing Divine Dogs / Round Deer are preserved.

Weapon Projection SW-003 bounded pattern memory and Necromancy Authority trial
content remain explicit shared dependencies. This Gate contribution creates
no substitute storage, progression, trial, fragment or summon owner.

Full-family acceptance remains pending configurable automation admission,
Gate-specific repeated/crowded workload measurements, final sound/balance and
combined integration/fusion acceptance. The native player six-stage journey
is now verified; it does not establish every remaining acceptance requirement.

## Reviewed shared framework and armed phase capture

Reviewed shared source `dbf6e1c` / attestation `318a39a` is adopted. Gate's
source-cancel regression retains an independently obtained actor/session lease;
removed controller leases now close under the shared source fence. Family
callback guards remain. Native cover fixture setup uses beforePreparation and
beforeCast; capture only observes the prepared ally.

The `f14ab90` hosted build/native/absent job passed, but its client observed a
flight and then missed the old later serialized flight photo. The revised
family probe arms the actual phase before native input, matches the admitted
UUID in AFTER_ENTITIES, places a real opponent twelve loaded blocks away and
records native launch/hit/role/target diagnostics. Offensive openings use the
ordinary gallery's existing photo, avoiding a second serialized readback over
the short flight. The actual-flight assertion is retained. No proxy, production
warmup/speed change or next-wave workload dependency enters this contribution.
Fresh exact-head hosted and native gates for this revision remain pending.
