# Phase 6 rail/flight preserved failure — 0b7851a

**The full journey gate FAILED.** This compact bundle preserves the original failed result, its bounded diagnostic log and watchdog, and five original arrival PNGs. It records partial paid/native arrivals without claiming private-charter, save/reopen, or full-gate acceptance.

## Exact source and original run

- Source: [`0b7851a70f13073e8fed61ac6ab783e05d418ed2`](https://github.com/anjo7778/Hunters-and-Gates/commit/0b7851a70f13073e8fed61ac6ab783e05d418ed2); tree `34198e9ef564a95e0e2dc253f47ae95e4ee086eb`.
- [Run 47158185570](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47158185570), job `144437934051` (`rendered-journeys`). GitHub reports failure; the strict full-result verification step was skipped after the native client step failed.
- Artifact `15759423662`: 14,236,357 bytes; SHA256 `fe0fca7c37d7293a15b3d5cebdc462f8c25b5c96bf2b8e30a920615cdc532f2f`.

The original ZIP was independently hashed. Every retained original was compared byte for byte with its ZIP member. All five PNG hashes and 1280×720 dimensions also match `originals/result.json`. The source commit/tree and run/artifact binding were independently checked through GitHub metadata. This evidence applies to that isolated source only.

## Recorded arrivals and remaining failure

The failed result contains **993 completed check entries and 46 capture keys**. Four paid tickets cover the following five native arrival legs:

| Recorded leg | Fare scope | Final native leg observation | Travel recorded |
|---|---|---|---:|
| International train | 2 gold | ARRIVED | 1,558.4 m |
| Return train | 2 gold | ARRIVED | 1,561.7 m |
| Metro transfer, leg 1 | Shared 4-gold ticket | TRANSFER to leg 2 | 651.1 m |
| Metro transfer, leg 2 | Same ticket | ARRIVED | 284.3 m |
| Public passenger flight | 5 gold | ARRIVED | 9,096.8 m |

The unmodified result retains actual ticket/wallet changes, native vehicle identities, door/platform validation, movement observations and physical alighting receipts. Each selected leg's final alighting receipt places both client and server at its expected platform point. These are recorded partial results; this bundle is not a replacement full-run verifier or a pass receipt.

The total watchdog expired at **4,500,024 ms against the unchanged 4,500,000 ms (75-minute) budget**, during “wait for a real empty charter aircraft with open doors.” The last completed charter receipt records **146,440 ms** of boarding wall wait. The watchdog separately reports `step_elapsed_ms=972`; that value is not the cumulative charter wait. No private-charter ticket/journey receipt or reload result was completed. `reload` remains `{}`.

## Actual flight gaps and diagnosis limits

Retained native observations show, for example, **54,509.078 ms of wall time while one server tick / 50 native milliseconds advanced** (observations 38→39). Other retained intervals span 53,699.442 ms for two ticks and 47,256.234 ms for two ticks. The exact timestamps and deltas are in `review-receipt.json` and the unchanged result.

These are intervals between native observations, not direct measurements of one `tickServer` invocation. The original HEAD/RETURN cost probe reports a 27.438600165-second maximum and excludes outer event-loop work. The final watchdog sampled the later charter-wait stage. These originals do **not** prove a terrain-generation culprit, a particular continuously blocked stack, or a universal performance result.

## Selected image review

All five original PNGs were visually inspected without alteration. The international arrival shows the owner beside the light-rail car; the flight arrival shows the owner on the platform beside the aircraft. The return view is framed through the train interior. Both metro views are partly obscured by the interior; the second metro image especially does not clearly show the full owner. Native alighting is supported by the original runtime receipts, not inferred from an occluded still. No charter or reopen frame is supplied.

`manifest.json` binds every bundle member except itself by size, SHA256 and Git blob ID. `review-receipt.json` is explicitly derived. The three original text files and five original PNGs are byte-preserved. The log is the originally uploaded bounded scrubbed tail. The full ZIP, other 41 images, worlds, jars and unrelated logs are excluded. Source files, PR/main refs and runtime behavior were not changed to create this bundle.
