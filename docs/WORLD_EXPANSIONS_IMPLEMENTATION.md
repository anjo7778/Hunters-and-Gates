# World expansions — implementation status

Branch: `planning/solo-leveling-world-expansions`.

This branch begins the approved [future world expansion plan](SOLO_LEVELING_WORLD_EXPANSIONS.md).
The first slice is **public Hunter recognition** within Hunter Society 2.0.
It does not implement all twelve expansions or activate a managed release.

## Public Hunter recognition

Native Hunter Society NPCs can acknowledge the player in person for existing
public achievements: Rescue Vanguard (10 rescues), Verified Explorer (3
discoveries), Veteran Hunter (25 recorded Gate clears), or a disclosed raid
competition title. Existing civic records determine eligibility. Rank, hidden
strength, private powers, and the player's System are not recognition inputs.

The NPC must be its profile's actual loaded native presence, active and idle,
within eight blocks, mutually visible, and able to see the player. Busy, injured,
targeting, duplicate, or undisclosed observers cannot produce a greeting.
Concealed, unregistered, or inactive player profiles remain unrecognized.

An eligible encounter produces a translated chat line, lets the NPC look toward
the player, and records a private memory in its existing biography. Recognition
grants no gold, XP, rank, affection, relationship points, or further achievements.

## Controls

Recognition defaults to **Off**, including migration from older saves.

- Open **Hunter Society → Policies → Public Hunter recognition** and choose
  **Toggle recognition** as the world owner.
- `/hunterrecognition status` reports the current setting.
- `/hunterrecognition enable` and `/hunterrecognition disable` provide the same
  owner-authorized control.

Both GUI and command actions repeat authorization on the server. GUI requests
also retain the existing stale-policy revision check.

## Persistence and scheduling

The existing SocietyServices pass owns scheduling. Once every 20 game ticks it
considers one online player and at most 16 nearby native Hunter candidates.
The native spatial query can visit additional index entries; 16 is a candidate
processing limit, not a hard total tick-time guarantee.

Successful greetings have a persisted 600-game-tick global cooldown and a
12,000-game-tick cooldown per NPC: approximately 30 seconds and 10 minutes at
20 ticks per second. These are deliberately global/observer limits for this
singleplayer-first slice. The clock pauses with the singleplayer world.
Disabling and re-enabling recognition does not erase cooldowns or memories.

Life-state schema 3 stores the setting and checkpoints inside the existing
native Society save. Genuine schema 1/2 data migrates with recognition disabled
and preserves existing biographies and academy progress. Invalid or future
data remains under the existing quarantine/preservation behavior.

## Verification

The source contains focused JVM rule/persistence tests and eight native
GameTests for the automatic player scan and entity query, real public clear
callbacks, translated greeting packets, secrecy, physical presence,
availability, save/load cooldowns, quarantine, and owner controls.

The dedicated `Public Hunter recognition` workflow runs the five relevant JVM
classes, 32 selected native recognition/life/civic/services tests, and eight
native Society-absent tests. It derives exact native method filters from source
and verifies actual result coverage. It does not replace the normal full
release or integration gates.

Local verification on 2026-12-03:

| Check | Observed result |
|---|---|
| Java 21 compilation and JUnit execution of the five selected model classes | 50 passed, zero failed or skipped |
| Limited direct compilation against pinned native APIs and cached addon classes | Recognition service, commands, service wiring, model changes and all eight new native tests compile |
| Deterministic family output and licensed asset verification | Passed; exact new localization keys, hashes and original notices recorded |
| Existing asset verification regression tests | 7 passed |
| Full Gradle build, transformed native execution and Society-absent boot | Pending the dedicated GitHub Actions runner |
| Rendered client acceptance | Pending |

The [local model evidence](evidence/world-expansions/public-recognition/local-model-check.json)
records the exact 18 source blobs, dependency hashes and test counts. These
Java sources match commit `1c9afe80eadb152f697bca655dfb426989db2fc9` and are
unchanged by the following localization and automatic-scan test corrections.
The [original JUnit output](evidence/world-expansions/public-recognition/model-results.txt)
is retained alongside that receipt.

The initial local environment disconnected during Gradle setup. After recovery,
lightweight checks used isolated outputs and existing dependencies read-only.
They establish the results above, but do not substitute for the full Gradle
build, Minecraft transformations or actual native GameTest execution. Native
save/load tests exercise serialization and restored services; they do not
claim a whole-process restart.

## Remaining scope and limitations

- Recognition currently targets the player; NPC-to-NPC celebrity propagation
  and additional civilian entity providers remain later extensions.
- The automatic query uses the first 16 local Hunter candidates. A stationary
  dense crowd can keep additional eligible observers outside that selection;
  fair rotating crowd selection remains a follow-up.
- Full rendered-client acceptance of the new policy row and greetings remains
  separate from native packet and state checks.
- Fans, interviews, sponsorship expansion, aliases/investigations, and the
  other expansion groups retain their own work and acceptance requirements.
- Existing Phase 8 and Phase 3.17 branches remain the simulation/history owners.
  This feature adds neither a new world clock nor another event archive.

Use disposable development worlds until the feature's runtime and migration
evidence is complete. Managed pack pins and release activation are unchanged.
