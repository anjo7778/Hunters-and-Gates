# a989 flight producer diagnostic — original failed run

This is preserved evidence from the observer-only source `a9898336b66466ac0babc02289826d8950665f2f`, tree `8d3086c6667e986dd7b00ca43aaaf50111f5b2f6`. The full rendered journey **failed its original 75-minute fixture deadline while waiting for a private charter**. Its strict artifact verifier was skipped. This record does not qualify the complete journey, charter, reopen, or the later integrated candidate.

Run [47196296582](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47196296582), job `144575239187`, produced artifact [15777245982](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47196296582/artifacts/15777245982). The original ZIP is 13,371,637 bytes, SHA256 `d92484470420725409eb3604b141ea4781f75c769ba828fbc87006296fa412f0`. All 50 member CRCs were checked. The four original text/report members are retained byte-for-byte here; the complete ZIP and 46 original PNGs remain in the downloaded archive, with every member hash in `original-member-manifest.json`. PNGs were not independently visually accepted in this diagnostic review.

## What happened

| Original observation | Value |
| --- | --- |
| Report outcome | Failed; 993 completed checks; 46 screenshot keys; empty reload record |
| Stop | `wait for a real empty charter aircraft with open doors` |
| Whole-fixture watchdog | 4,500,058 / 4,500,000 ms |
| Charter wait already observed | 436,064 ms wall; last progress 436,050 ms native; 87 schedule revalidations |
| Charter native budget | 2,050,250 ms; unchanged 240,000 ms stall bound and 2,700,000 ms boarding bound |
| Passenger-flight AIR observation session | 1,316,016 ms wall; ended with `native_arrived` |
| Passenger-flight native leg | Tick 42,908 → 45,612; 2,704 ticks; final paid ticket recorded `ARRIVED` |
| Whole passenger-flight journey receipt | Tick 41,654 → 45,663, including the earlier boarding wait and alighting |
| Other reported paid receipts | Bus, border taxi, international train, return train, and both metro legs |

The original charter terminal snapshot states that a direct operating public flight is required. A989 predates the independently reviewed and qualified `PROVISIONED` public-service classification correction now in the integrated candidate. Its charter rejection therefore cannot be used to predict the current candidate's result. The full old run still failed, and its later charter/reopen assertions were never completed.

The selected 52 original passenger-flight job lines show real server backpressure. For example, observations 14 → 15 are 74.934067856 seconds apart while server tick advances 43,678 → 43,680. All consecutive retained native-clock deltas equal 50 ms per observed server tick. The selected source/warning lines also retain nine native “Can't keep up” warnings during the AIR session. These are intervals between observations, not a new movement allowance or a complete timing profile.

## What the corrected observer establishes

The bounded original TXT contains **25 complete records**. All have active session flags and unchanged heartbeat observations at trigger, capture entry and capture exit. There are 23 between-tick records and two inside-tick records. Each retains at most the exact server plus four other threads, at most 32 frames per thread. Capture duration is 0–18 ms; the observed inventory is 31–37 threads, below its 128-thread metadata cap.

The exact server thread is waiting for native FULL admission through `ServerChunkCache.getChunk` and `managedBlock` in every record. In 23 records the caller is ordinary `handleMovePlayer → Entity.move → Entity.setPosRaw`. In samples 14–15 the caller is `HunterPresenceManager.findDryHunterSpawn → getFluidState` during the server tick.

The corrected development task-name selection now exposes productive RUNNABLE generation workers:

| Visible producer category | Selected thread observations |
| --- | ---: |
| SLR utility placement → native raw base-height query | 6 |
| Native density graph / spline mapping or hashing, outer caller beyond frame depth | 9 |
| Original Jigsaw assembly beneath SLR injection | 1 |
| Native surface generation | 4 |
| Native ore placement | 3 |
| Additional `wgen_fill_noise` workers | 5 |
| LostCities heightmap → native base-height query | 1 |
| LostCities street planning during terrain generation | 1 |

These are 30 selected producer-thread observations in 25 records. They are not duration percentages or distinct task counts.

Samples 1 and 8 provide a coherent example: the server heartbeat remains at tick 43,317, with an ordinary movement FULL wait, while worker 57 is RUNNABLE in `NoiseBasedChunkGenerator.getBaseHeight` under SLR utility placement. Its cumulative lifetime CPU counter increases by **33.973042098 seconds over 35.204260882 seconds between capture starts**. The intervening retained samples include depth-limited density graph work and sample 7's original Jigsaw assembly under `GenerationStub.getPiecesBuilder`. The interval is not wholly attributed to one utility method, village, query, chunk, or future.

The retained window spans about 143 seconds. The payload bound then prevented further captures; the terminal session record reports **165 dropped opportunities**, zero capture errors, and 25 retained captures. This bounded window cannot explain every second of the 1,316-second flight. No exact awaited holder/future or producer task identity was recorded. In particular, concurrent producer work does not establish that every selected worker was generating the exact chunk awaited by the consumer.

## Pinned producer audit

`source-binding.json` binds the runtime pack lock, exact observer/fixture/workflow blobs, SLR JAR and class, and the pinned NeoForge 21.1.259 source members. The SLR JAR hash is `06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb`; `VillageUtilityStructureInjector.class` is 14,430 bytes, SHA256 `872eccfe7ca2610af1366d6aa45965e84ec0cebdf16ecbf7a35a050366ea713c`. The independent review rechecked the exact original JAR and class bytes.

Pure-Python bytecode inspection confirms two utility-piece searches per qualifying village injection. Each search has ten radii × sixteen directions, with early successful returns, and at most one fallback placement. Every attempted placement makes five `WORLD_SURFACE_WG` base-height calls and one `OCEAN_FLOOR_WG` call. Thus the static upper bound is 1,932 calls per qualifying injection. **The actual attempt count, invocation count and duplicate query-key count were not observed.**

The pinned native implementation creates a fresh `NoiseChunk` for a nonempty raw-column query and maps/interpolates its density graph. This explains why utility height queries can expose noise construction work. It does not imply that a whole chunk is regenerated on every player packet. Surface and ocean-floor predicates differ, so equal horizontal coordinates alone do not justify sharing their answers.

No retained producer stack substantiates the earlier proposed possibilities of expensive `ModernTerrainBaseline` encoding or section recounting. The addon coordinator's appearance as an outer pass-through wrapper is not evidence that the wrapper itself consumed the sampled CPU. No performance mutation was made: repeated identical query keys and whole-flight cost remain unmeasured, and the current integrated journey must establish whether a further repair is required.

## Reproducibility and scope

`derive_summary.py` with `inspect_stalls.py` reproduces `receipt.json` from the original report, bounded TXT, selected original flight lines and status metadata. `disassemble_producer.py` reproduces the retained method disassembly from the hash-checked SLR JAR using `jawa==2.2.0`; it launches no JVM. `independent-review.json` is the separate raw-byte/stack/CPU/source review.

The flight and source/warning `.log` files are exact whole-line **job-log selections**, not ZIP members. Their source-log hash, selection rules and line provenance are recorded separately. Calculated Git hashes in the all-member manifest identify bytes; they do not imply that the ZIP or every PNG was uploaded as a Git object. The additive bundle manifest records the files actually preserved in Git.

The original seed 24, 8 GiB heap, five-chunk view/simulation settings, 30 FPS, ordinary movement, native clock, terrain generation and FULL admission remained unchanged. So did the 75-minute fixture, 78-minute process and 90-minute job deadlines. This diagnostic and its observer helper remain separate from canonical qualification.
