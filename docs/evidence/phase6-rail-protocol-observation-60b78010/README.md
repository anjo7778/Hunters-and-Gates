# Isolated native rail protocol observation

This diagnostic is based on exact PR206 candidate `60b78010071ae6f75c6512a1f1bd585a65ec01c9` / tree `c9b2092aae05b4c22f5d0caa22320a3fa021fbbb`. That source finished its original21 jobs with19 passes and two failures. The complete originals are retained at evidence checkpoint `88c2bdcbd3c39043d12b1e5df2d528e3de101b31`; this diagnostic does not qualify the integration source.

The original current-source journey failed Metro leg1's platform-height guard after the native-floor correction selected an inward target and ordinary input produced actual local movement. It did not retain a post-motion native server sample. The separate older `3f5b92c6` diagnostic also failed after ordinary motion and did retain an empty-rider server sample. Neither original observed the actual packet, admission/refusal or native clear callbacks. No specific cause is inferred from those gaps.

## Source and scope

The frozen source changes11 clientTest files: eight additions and three replacements. The two existing controller/report classes gain only passive context supply and terminal-only evidence publication; the client test mod declares a dedicated optional-by-plugin mixin configuration. The original production code, dependency pins, native actors, packets, authority, player movement, geometry, clocks, waits and strict verifiers remain unchanged.

The observer is enabled only by both `huntersgates.railProtocolObservation` and the existing `huntersgates.modernSmoke`; it excludes the ferry and generation-order profiles and requires pinned MTR4.1.0-beta.2. Its bounded held data distinguishes actual native send/update attempts, original scheduled segment-consumer invocation, actual authority results and refusal reason, exit delivery and native rider/timer writes. Original calls retain their arguments, results, exceptions and scheduling; each actual callback receives its original byte array.

Retention is bounded to16 contexts,16 first events,80 last events and128KiB of serialized terminal evidence. Already-zero native no-op calls do not evict relevant detail. Terminal publication closes recording and releases held actors, while later original callbacks still execute. Thread timing and scalar observations are passive; they never govern fixture/native work. Finite retention and racing observations remain explicit limitations.

## Isolated workflow

The sole push wrapper is `.github/workflows/phase6-rail-protocol-diagnostic.yml` on exact branch `diagnostic/phase6-rail-protocol-20261204`. It retains the exact1936-byte canonical rendered-journeys job after removing only the added runtime environment:

```yaml
JAVA_TOOL_OPTIONS: '-Dhuntersgates.railProtocolObservation=true'
```

The original90-minute job,78-minute runtime command,75-minute fixture limit, strict journey verifier, always-run collector and artifact upload are preserved. Production and all19 existing workflows remain byte-identical. The observer's actual loaded hooks and enablement must be established from the new original runtime; static source/target/wrapper reviews are not a native pass.

The author handoff and source manifest freeze the exact source blobs; independent source, exact patch reversal, target binding and wrapper reviews accompany them. Additional complete-tree and final source peer receipts are bound before branch creation. Any future failure remains a failure; there is no deadline extension, forced boarding, packet resend or weakened acceptance.
