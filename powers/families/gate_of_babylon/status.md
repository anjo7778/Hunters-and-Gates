# Gate of Babylon — implementation status

Owner: `summons-weapons`. Stable family ID: `gate_of_babylon`.

Full-family acceptance: **pending**. Preserved registration, starter or component
evidence does not establish complete moveset, mastery, Transcendence, Authority,
fusion, balance or performance acceptance. Keep unverified content explicit.

## Preserved checkpoint row

| Gate of Babylon | Royal Treasury; Golden Bulwark; Gate of Babylon Authority | gate_of_babylon_authority — signature | Passed locally | Passed locally | Pending |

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
This is not a completed six-stage playthrough receipt.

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
- READY-based repository suite: 174 cases, one skip and one failure in the
  shared `test_current_74_family_scaffolds_are_honestly_pending_and_pure`, which
  freezes all research records at their initial empty scaffold. The lead has
  corrected that test at integration commit `516617f44f3dc761f81119239452f297c2bb5a1c`;
  no shared test is changed by this contribution. PR #21's hosted Minecraft
  compatibility workflow passed against that integration fix.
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

## Shared requests and unfinished acceptance

SW-001: expose existing persisted `AutomationControls` through a family-scoped
capability provider, consumed by `PowerPreferences.features/configure` and the
existing archive/commands. Gate currently reads its existing portfolio default
controls; its configuration UI/command admission is not implemented by this
lane. Expected test: changing the owned Gate offense/defense/reserve settings
through that shared owner changes the next useful operation without altering
manual formations, mana ownership, earned mastery or another family. No new
settings/progression owner is proposed.

SW-002 (remaining summon families): the scoped registrar admits leased Entity
controllers, while `PowerSummonEntity.bind` only accepts the reviewed wolf/stag.
Provide a reviewed family summon/model/role adapter for a small number of
attackable LivingEntity leaders, sharing native owner/session/target/reward
cleanup with the existing summon service. Large hosts remain render-only nodes
of a controller. Expected tests: distinct guarded/ranged/restraint roles,
leader death disabling its host, no loot/XP/fragment ownership, cancellation,
live cap/suppression and owner/session cleanup. Do not relax native limits or
give every visible host member an independent entity tick.

Necromancy Authority trial execution remains the lead-owned pending framework;
this wave neither grants Authority nor creates a replacement fragment/trial
system. Full mastery playthrough, automation UI admission, repeated/crowded
portal workloads, final balance and combined integration acceptance remain
pending. Do not mark the family fully complete from this component checkpoint.
