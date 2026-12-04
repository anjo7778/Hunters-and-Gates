# Phase 6 post-merge native diagnostic

This isolated candidate starts from source merge `86bfb6838065cc5703cf5fb989d1bc70b76e7c15`, tree `6c37101c5bfc0e960ba60a69738298e091f5aa47`. The [preserved failed originals](https://github.com/anjo7778/Hunters-and-Gates/blob/84c0e42c1489b86360b4fd58bfe1ea83be760abf/docs/evidence/phase6-postmerge-failures-86bfb683/README.md) remain unchanged. This branch cannot publish or activate a release. Native results produced here are diagnostic results for this exact changed source; they do not replace the full source, rendered, release, or delivery gates.

## Changes under investigation

- The synthetic test client forwards each original outbound packet unchanged and replies to each successfully written native keepalive challenge using its exact ID. The reply uses the original fixture player, current matching native listener and connection on the server thread. Native timeout enforcement and teleport acknowledgement timing remain intact. A bounded count records actual handled challenges only when at least one occurred.
- The controlled fuel test advances an INSERTED receipt once, or observes an already SETTLED receipt without advancing it into release before the original reload check. Positive native charge, empty input, exactly one consumed crystal, held surplus, reload, final release and no-reburn assertions remain required. The production coordinator remains enabled and unchanged.
- NPC phase0 caches first/last scalar observations at the three existing wait returns. It emits them only after an original entrant or custody-bound predicate has already failed, then asserts the unchanged frozen predicate and message. An entrant failure adds no current clock read and does not claim the custody bound was evaluated.
- Diagonal traffic records existing chunk/entity readiness only after the original setup failure. It does not request generation, change a ticket, wait on a future, move an actor or tick a system. Individual exceptional status reads are retained as errors; the original assertion still fails.

The earlier main NPC deadline's cause and modern readiness failures remain unproved. A corrected fuel phase transition is justified by the existing source contract; the failed original did not measure its pre-advance phase.

## Hosted execution

The exact branch `diagnostic/phase6-postmerge-native-20261204` triggers three jobs with read-only repository permission:

| Job | Original profile retained | Job limit |
| --- | --- | --- |
| Core | Build/unit/full native, always-fresh player and NPC acquisitions, strict receipt verifiers, optional Society absence, original bounded receipt collector | 30 minutes |
| City | Complete city native prerequisite with full pinned pack; no case filter | 35 minutes |
| Modern | Complete city+transport native/unit profile, city-only runtime isolation, optional Society absence, restored profile isolation | 35 minutes |

All original native tick, wall-time, resource, identity, custody, movement and geometry bounds remain unchanged. The city and modern full-native stdout wrappers preserve command failure with pipefail. Their always-run collector retains bounded scrubbed original stdout and actual XML; it never grants acceptance. It scans at most128MiB, retains at most four fuel contexts totalling64KiB and a2MiB tail, omits overlong lines before scrubbing, and enforces final encoded bounds. Missing or truncated observations remain explicit.

Static source review, YAML/Python parsing and shell syntax checks are not native execution. No local JVM, Gradle, Minecraft or javap is used for this candidate. Exact immutable source fingerprints and independent review references are in `manifest.json`.
