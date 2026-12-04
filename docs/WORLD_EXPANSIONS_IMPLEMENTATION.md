# World expansions — implementation status

Branch: `planning/solo-leveling-world-expansions`.

This branch begins the approved [future world expansion plan](SOLO_LEVELING_WORLD_EXPANSIONS.md).
The first slice is **public Hunter recognition** within Hunter Society 2.0.
It does not implement all twelve expansions or activate a managed release.

**Current checkpoint:** Public Hunter recognition has completed its focused
development acceptance at `8899a9f42a4a2429be1905e53c4bc79abd77c24a`. The addon build, selected unit
and native checks, actual client owner controls and translated greeting,
saved-world reopening in a separate JVM, and scoped live-crowd dispatch
measurements passed. The remaining expansion groups retain their own work
and acceptance requirements.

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

The dedicated `Public Hunter recognition` workflow has independent native and
rendered-client jobs. The native job runs six relevant JVM classes, 33 selected
native recognition/life/civic/services tests, and eight native Society-absent
tests. It derives exact native method filters from source and verifies actual
result coverage. Each native lane reports independently; a crash or missing
report remains a failure. Bounded, scrubbed diagnostics are retained on failure.

The nine recognition GameTests cover the automatic player scan and entity
query, a 33-Hunter crowd across three natural scan boundaries, native public
clear callbacks, translated greeting packets, secrecy, physical presence,
availability, save/load cooldowns, quarantine, and owner-control rejection.
The 33-Hunter regression reconstructs isolated fixtures between scan boundaries;
the client measurements below separately establish continuity of the same live
16- and 128-Hunter crowds.

The rendered job uses an actual client, native screens and client command
packets in a disposable singleplayer world. It verifies owner commands and
GUI enable/disable transitions, receives and renders a naturally scheduled
greeting, saves and fully disconnects, then launches a separate client JVM to
reopen the same world. Twelve focused verifier tests establish rejection of
missing, stale, inconsistent or tampered acceptance evidence. The shared
watchdog's five separate-JVM checks also passed locally before this run; they
are distinct from the workflow's model/native test counts.

[The passing CI run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47443693294)
tested commit `8899a9f42a4a2429be1905e53c4bc79abd77c24a`:

| Check | Observed result |
|---|---|
| Six selected JVM model classes, including the crowd selector | 59 passed in Gradle CI |
| Deterministic family output and licensed asset verification | Passed with the recorded localization keys, hashes and notices |
| Gradle addon compilation and JAR assembly | Passed |
| Native recognition/life/civic/services tests | 33 passed, exact selected coverage |
| Society-absent native protocol checks | 8 passed, exact selected coverage |
| Rendered-evidence rejection tests | 12 passed; separate from the 100 model/native checks |
| Successful owner commands | Actual connected client enabled, disabled and read the reopened setting |
| Successful owner GUI controls | Native policy control enabled, disabled and re-enabled recognition; all five command/GUI transitions advanced the authoritative revision exactly once |
| Rendered policy and greeting | Four actual framebuffer captures verified and visually inspected at 1280×720, English, GUI scale 2 |
| Automatic client encounter | One translated greeting and one private biography memory; reward and progression baselines unchanged |
| Whole-process saved-world reopen | Two distinct JVMs opened the same world; native profile identity, policy, revision, memory, counters and both cooldown timestamps persisted |
| Reopened encounter | At least 60 actual server ticks without a duplicate greeting or memory |
| Live 16-Hunter crowd | 32 measured dispatches; p95 0.392 ms, maximum 0.561 ms |
| Live 128-Hunter crowd | 32 measured dispatches; p95 0.454 ms, maximum 0.631 ms |

All 100 selected model/native checks completed with no failed, errored, skipped,
missing, extra or duplicate cases. Both actual client launches exited
successfully, and the rendered verifier accepted their exact source, run,
attempt, saved checkpoint, native state, timings and screenshot bytes.
The downloaded archives were checked against GitHub's SHA-256 digests; their
source identity, exact test selection and reports were independently audited.

The [receipt and retained reports](evidence/world-expansions/public-recognition/ci-8899a9f4/receipt.json)
preserve the source commit/tree, run and job identifiers, artifact digests, raw
JUnit/native reports, initial/reopened client reports, saved checkpoint,
verifier results and all four screenshots. The receipt records the verification
date in America/Toronto. This documentation checkpoint does not alter the
tested Java sources, resources or workflow.

### Persistence evidence

The new client check retains the native player and Hunter profile identities
across process exit and reopening. Native Society owns physical body loading
and can legitimately rematerialize a body's entity UUID while preserving the
profile; the evidence follows the saved profile's actual current canonical
body pointer and never creates a replacement witness during reopening.
In this run, the same physical body UUID was preserved as well as the same native profile; its current canonical pointer was verified after reopening.

Both recognition timestamps and the exact private memory survive reopening,
and an otherwise eligible nearby witness produces no duplicate during at least
60 actual server ticks. This observation does not isolate the longer observer
cooldown from the shared global cooldown, which may also still apply. The JVM
test `crowdsAndRepeatedObserversHaveIndependentPersistentCooldowns` separately
checks their independent expiry boundaries and persistence. The native
save/load test verifies shared suppression of a second observer, preservation
of both timestamps and unchanged timing after toggling recognition.

### Scoped crowd measurements

Each crowd remains continuously loaded for eight warmup and 32 measured
dispatches on consecutive natural 20-tick boundaries. The harness observes
the same canonical entity objects every server tick, verifies full fair UUID
rotations and at most 16 retained candidates, and confirms that concealed
observers create no greeting memories or global cooldown changes. The test
does not reset the game clock, production cursor or recognition cooldowns.

Timing surrounds the actual recognition dispatcher, including spatial
selection and rejection of the full selected page. Fixture setup, stationary
anchoring and read-only identity/cursor audits are outside the timed interval.
Both workloads met the scoped p95 ≤ 50 ms and maximum ≤ 250 ms budgets.
The raw nanosecond samples and independently recomputed statistics are retained
in the client evidence. These warm-cache measurements include host scheduling
and garbage-collection effects; they establish neither frame rate nor
arbitrary-world capacity.

### Earlier evidence

- [Run at `09acf6ee`](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47242399811)
  passed the earlier 100-check native/model checkpoint before rendered and
  whole-process acceptance existed. Its [receipt and reports](evidence/world-expansions/public-recognition/ci-09acf6ee/receipt.json)
  retain that narrower scope.
- [Run at `0e4b69c1`](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47438497971)
  again passed all 100 native/model checks, but its client failed during initial
  canonical-witness setup after entering the real world. It reached no owner
  control, greeting, crowd measurement, screenshot or completed save/reopen
  acceptance. The process then hit its outer timeout. The [failed receipt and reports](evidence/world-expansions/public-recognition/ci-0e4b69c1/receipt.json)
  preserve that overall failure. The later harness waits for the actual
  destination entity sections before creating the witness and uses an
  independent watchdog to bound stalled client steps.
- [The earlier crowd-rotation run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47234669190)
  passed 59 model, 32 of 33 native and eight Society-absent checks. Its sole
  failure was a combat fixture whose neutral-player target was rejected by
  native hostility rules. The corrected fixture establishes an accepted real
  hostile Husk before asserting recognition rejection. The [failed receipt](evidence/world-expansions/public-recognition/ci-e115d9de/receipt.json)
  remains historical evidence.
- [The initial full CI attempt](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47230971231)
  passed compilation and 50 selected model tests, then failed in the mock
  player's native login packet collector. Its explicit codec-configuration
  task handling was corrected while preserving gameplay packets and teleport
  acknowledgements. That failed run is not counted as gameplay acceptance.
- The [initial local model receipt](evidence/world-expansions/public-recognition/local-model-check.json)
  and [JUnit output](evidence/world-expansions/public-recognition/model-results.txt)
  cover an earlier source revision. The [selector receipt](evidence/world-expansions/public-recognition/local-selector-check.json)
  and [JUnit output](evidence/world-expansions/public-recognition/selector-results.txt)
  cover ordering, wraparound, removals, arrivals, duplicates and a
  100,000-candidate bounded-retention input. That input is a model test, not a
  Minecraft performance benchmark. Seven asset-verification regression checks
  also passed locally during implementation; they are separate from the
  current workflow counts.

## Remaining scope and limitations

- Recognition currently targets the player; NPC-to-NPC celebrity propagation
  and additional civilian entity providers remain later extensions.
- Rendered acceptance covers English at 1280×720 and GUI scale 2. The public
  Veteran Hunter record is established by 25 distinct native clear callbacks;
  this is an explicit fixture, not a 25-dungeon combat playthrough.
- Performance evidence covers the two controlled stationary crowds above.
  Dense-area spatial traversal is still proportional to matching entries;
  16 bounds retained candidates and full recognition attempts, not total
  query work. Active worlds, other hardware and larger populations require
  their own measurements.
- Fans, interviews, sponsorship expansion, aliases/investigations, and the
  other expansion groups retain their own work and acceptance requirements.
- Existing Phase 8 and Phase 3.17 branches remain the simulation/history owners.
  This feature adds neither a new world clock nor another event archive.

This completes the public-recognition development slice on its dedicated
branch. Managed pack pins, release activation and integration with other
development branches retain their separate gates.
