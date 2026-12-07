# Native integration diagnostics

The existing level-two operator diagnostic command now has a graphical reader:
`/hgintegration ui`. `/hgintegration trip <uuid>` inspects an exact original
transport journey. These are observations; service admission and state changes
remain with the existing owners.

## Observed owners

| Section | Original source and limits |
| --- | --- |
| Health | Published country, city, infrastructure and native-provider reports; no new registry |
| Transport | Already-published healthy Society carrier; existing routes, tickets, escrow amounts and vehicle references |
| Saved state | Fixed primary/recovery paths for 17 owners; metadata with `NOFOLLOW_LINKS`, no file decoding or initialization |
| Clocks | Native game/solar scalars and the original Living Time `publishedObservation`; no loader, reconciliation or rate mutation |
| Performance | Completed integration-work samples; not whole-server TPS, capacity qualification or a new scheduler |
| Providers | Actual loaded internal version strings; not a dependency-byte audit |
| Controls | Actual local native mappings, contexts and modifiers; original intentional shared-input policy |

The saved-file section distinguishes absence, a regular file, an unexpected path
type and an unavailable observation. A recovery-only checkpoint needs attention;
file existence cannot validate a schema. The transport section distinguishes
recorded readiness from live access/physical checks. Shared native bus/train
passengers retain the original shared-vehicle linkage rules. Neither summary nor
individual-trip inspection repairs or drops missing references.

The operator can inspect active freight/emergency trips and player-owned,
rented or recovery vehicles without receiving cargo payloads, player names or
patient records. Unknown/quarantined owner extensions stay unobserved. Inspection
never calls the lazy Society `state`/`nativeData` getters.

## Protocol and client lifecycle

Read requests carry only a positive request identity. There is no target actor,
save path or mutation payload. The actual `ServerPlayer` must have level-two
permission. Both successful and denied reads share a four-request burst budget,
refilling one token per 500 ms. Replayed request identities are rejected.

Responses contain at most 160 immutable rows; code, detail and summary text are
bounded to 96, 1024 and 256 characters. Enum values, opening flag and opening vs
refresh identities are checked during decoding. The receiving native player
object must still be the current player. A refresh additionally matches the
screen's original connection and exact pending request. After 15 seconds without
a matching response, the old snapshot remains labelled and a new read may be
requested. This timeout cannot change simulation state.

The reader is non-pausing. It wraps complete details, supports pages, section and
issue filters, and preserves native input assignments. At most 2048 native
bindings are inspected before context-pair construction, with at most 64
reported overlapping pairs. Oversized or ambiguous inventories remain
unobserved while the original Key Binds editor remains available.

## Required acceptance

Unit tests exercise native-buffer round trips and malformed/bounded input,
request-budget replay/refill, metadata-only file observations, original transport
codec/escrow/cargo preservation, shared vehicle links and native conflict policy.
Native GameTests inspect the actual SavedData cache and transformed Society
carrier, including missing/quarantined extensions and unchanged chunks/tickets.

The original full rendered-client plan now includes nine additional diagnostic
framebuffers at desktop/ordinary scale, page two, transport/saves/controls,
filtered issues, refreshed state and the actual original world reconnect. It
opens the production reader through the actual native command and payload,
clicks real widgets, verifies the native Key Binds return path, and preserves
both current mappings and saved key lines. Deliberately wrong-request and
prior-player inputs exercise the actual rejection handler; they are negative
controls, not claimed successful network deliveries.

`tools/verify_integration_diagnostics.py` requires the same current successful
full-client source, ordered original disconnect/rejoin steps, all nine distinct
PNG hashes and the measured page/filter geometry. It independently decodes the
original bounded PNGs and checks title, status and nonblank body text pixels.
The original client, appearance and history verifiers remain mandatory and
unchanged. Source compilation, synthetic verifier controls and earlier source
receipts cannot replace actual native/rendered acceptance on the final tree.
