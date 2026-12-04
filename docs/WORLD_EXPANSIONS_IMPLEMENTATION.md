# World expansions — implementation status

Branch: `planning/solo-leveling-world-expansions`.

This branch begins the approved [future world expansion plan](SOLO_LEVELING_WORLD_EXPANSIONS.md).
The first slice is **public Hunter recognition** within Hunter Society 2.0.
It does not implement all twelve expansions or activate a managed release.

**Current checkpoint:** Public Hunter recognition is implemented and has passed
its focused build, unit, native gameplay, and optional-Society checks at
`09acf6eef307b906e6fffeac67e7378f82dfd5c9`. Rendered singleplayer acceptance and
dense-world performance measurement remain outstanding.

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
considers one online player and attempts recognition with at most 16 nearby
native Hunters. A transient cursor for each player advances through the crowd
in circular UUID order, including candidates rejected by the existing checks.
For a stationary crowd, every candidate receives a turn before that order
repeats. Busy, concealed, duplicate or recently greeting Hunters cannot keep
later candidates permanently outside the selection.

The native spatial index is streamed into a selector retaining at most 16
candidates; no list of the whole crowd is allocated. Choosing a fair page can
visit every matching spatial entry, so 16 bounds retained candidates and full
recognition attempts, not total query work or tick duration. Cursor entries
contain only identifiers, are pruned for offline players on the next eligible
scan, and reset on dimension changes or an empty crowd. Removing the previous
observer does not prevent the circular order from continuing.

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

The source contains focused JVM rule/persistence/selection tests and nine native
GameTests for the automatic player scan and entity query, a 33-Hunter crowd over
three natural scan boundaries, real public clear callbacks, translated greeting
packets, secrecy, physical presence, availability, save/load cooldowns,
quarantine, and owner controls.
The crowd regression rebuilds isolated fixtures with the same player/body
identifiers and restores the dispatcher cursor between real scan boundaries;
it does not establish an uninterrupted crowded-world session.

The dedicated `Public Hunter recognition` workflow runs the six relevant JVM
classes, 33 selected native recognition/life/civic/services tests, and eight
native Society-absent tests. It derives exact native method filters from source
and verifies actual result coverage. It does not replace the normal full
release or integration gates. Each native lane reports independently; a crash
or missing report remains a failure. Bounded, scrubbed log tails and crash-report
heads are retained even if a native run crashes before producing XML.

Evidence verified on 2026-12-04 (America/Toronto). The passing focused run below
tested commit `09acf6eef307b906e6fffeac67e7378f82dfd5c9`:

| Check | Observed result |
|---|---|
| Six selected model classes, including the crowd selector | 59 passed in full Gradle CI |
| Deterministic family output and licensed asset verification | Passed; exact new localization keys, hashes and original notices recorded |
| Full Gradle build and addon JAR with crowd rotation | Passed |
| Native recognition/life/civic/services tests | 33 passed, exact selected coverage |
| Society-absent native protocol checks | 8 passed, exact selected coverage |
| Corrected combat-availability fixture | Passed within the 33 native tests; native acceptance of a real hostile target is asserted |
| Rendered singleplayer acceptance and successful owner interaction | Pending |

[The passing focused CI run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47242399811)
completed all 100 selected checks with no failed, errored, skipped, missing, or
duplicate cases. Both automatic recognition scans and the corrected physical
presence/availability test passed. The downloaded evidence archive was checked
against GitHub's SHA-256 digest, and its source identity, exact method selection,
and all eight XML reports were independently audited.

The [passing receipt and retained reports](evidence/world-expansions/public-recognition/ci-09acf6ee/receipt.json)
preserve the source commit/tree, run and job identifiers, artifact digest, raw
JUnit/native reports, selection, and verifier result. This documentation
checkpoint does not alter the tested Java sources, resources, or workflow.

The existing asset-verification regression tests also passed all seven local
checks during implementation; those are separate from the 100 checks above.

The [local model evidence](evidence/world-expansions/public-recognition/local-model-check.json)
records the exact 18 source blobs, dependency hashes and test counts for the
initial implementation at `1c9afe80eadb152f697bca655dfb426989db2fc9`. Those
results precede the later crowd-selection and native-fixture changes; the
table above identifies the source commits covered by subsequent CI runs.
The [original JUnit output](evidence/world-expansions/public-recognition/model-results.txt)
is retained alongside that receipt.

The [selector evidence](evidence/world-expansions/public-recognition/local-selector-check.json)
and [selector JUnit output](evidence/world-expansions/public-recognition/selector-results.txt)
cover reordered and static crowds, wraparound, removed cursors, new arrivals,
early success, duplicate identifiers and a 100,000-candidate input while
retaining at most 16 candidates. This input test is not a Minecraft performance
benchmark.

[The first full CI run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47230971231)
passed dependency verification, compilation, all 50 selected JUnit tests and
JAR assembly. Native execution then crashed in the mock player's login packet
collector on a native codec-configuration task. The fixture now handles those
two explicit native control-task types while preserving all gameplay packets,
teleport acknowledgements and rejection of every other unexpected object.
That failed native run is not counted as gameplay acceptance.

[The crowd-rotation CI run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47234669190)
then passed the full build, 59 JUnit tests and all eight Society-absent checks.
It completed all 33 selected native tests: 32 passed, including both automatic
recognition scans and the 33-Hunter crowd regression. The sole failure was the
combat-availability fixture: native hostility rules rejected a neutral player
as an attack target, so the test had not established an actual combat state.
The corrected fixture uses a real hostile Husk, explicitly verifies native
target acceptance, and retains the original recognition-rejection assertion.
The [saved CI receipt and reports](evidence/world-expansions/public-recognition/ci-e115d9de/receipt.json)
preserve that overall failure and its exact source identity. The subsequent
passing run at `09acf6ee` establishes the corrected test's native result.

The initial local environment disconnected during Gradle setup. After recovery,
lightweight checks used isolated outputs and existing dependencies read-only.
Those local compilation checks do not substitute for the full Gradle build,
Minecraft transformations or native GameTest execution subsequently recorded
by CI. Native save/load tests exercise serialization and restored services;
they do not claim a whole-process restart.

## Remaining scope and limitations

- Recognition currently targets the player; NPC-to-NPC celebrity propagation
  and additional civilian entity providers remain later extensions.
- Fair crowd selection bounds retained candidates and recognition attempts;
  dense-area spatial traversal still needs performance measurement in gameplay.
- Full rendered-client acceptance of the new policy row and greetings remains
  separate from native packet and state checks. Successful owner enable/disable
  through both GUI and commands also belongs in that integrated-client check;
  the native control tests establish non-owner denial.
- Fans, interviews, sponsorship expansion, aliases/investigations, and the
  other expansion groups retain their own work and acceptance requirements.
- Existing Phase 8 and Phase 3.17 branches remain the simulation/history owners.
  This feature adds neither a new world clock nor another event archive.

This is a development-branch checkpoint. Managed pack pins, release activation,
and integration with other development branches retain their separate gates.
