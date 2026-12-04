# Combined full-journey failure at f9182fa8

**Status: FAILED. This bundle preserves the original failed full-journey gate; it is not transport or Phase 6 acceptance.**

The original result contains 993 completed check entries and 46 capture keys. It records the outbound and return international train, both metro legs, and the public flight reaching their native destinations. The unchanged 75-minute global fixture budget then expired while waiting for a real empty private-charter aircraft with open doors. No completed charter ticket or journey is recorded, and `reload` is empty. The hosted strict full-result verifier was skipped after the native client failed.

## Exact source and run

| Item | Identity |
| --- | --- |
| Executed merge source | `f9182fa891d68eddec50366dff4e50169483ae5e` |
| PR candidate head | `2978b98cfd25ae67502e6a6187fcdcc910671f3a` |
| Equal source tree | `8d513c2ae5ea43ff0ee097f210125e3af34fdb73` |
| Hosted run / job | `47162755180` / `144454494124` |
| Artifact | `15762981174`, 14,960,430 bytes |
| ZIP SHA256 | `7d080771eba7ee7cbeb3d8af4f5cee2e01fcb94d6ff0f9ca6861102ebe3dcd85` |

[Hosted run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47162755180) · [Executed source](https://github.com/anjo7778/Hunters-and-Gates/commit/f9182fa891d68eddec50366dff4e50169483ae5e)

The retained checkout lines identify the actual executed merge. Git commit API objects independently bind that merge and the PR head to the same tree. This qualification history applies only to these bytes and this run.

## Recorded progress and terminal failure

The four selected paid tickets cost 2, 2, 4 and 5 gold, respectively: 13 gold for five arrival legs, with the metro ticket shared across two legs. The original receipts identify the actual native vehicle/model, native platform validation, leg start/arrival ticks and matching server/client arrival positions. All five alighting records have zero squared distance to the expected position and a grounded server player. Their journey receipts retain zero route-preload requests; original endpoint requests remain disclosed in the raw result and derived review.

| Recorded leg | Native model | Start → arrival tick | Observed travel |
| --- | --- | --- | ---: |
| International train | `light_rail_3r_rht` | 26433 → 27781 | 1,561.425 m |
| Return train | `light_rail_3r_rht` | 38382 → 39751 | 1,556.178 m |
| Metro transfer, first leg | `light_rail_3r_rht` | 55498 → 56180 | 650.441 m |
| Metro transfer, second leg | `light_rail_3r_rht` | 57776 → 58231 | 284.289 m |
| Public passenger flight | `a320` | 60709 → 63391 | 9,044.590 m |

The global watchdog recorded **4,500,024 ms elapsed against 4,500,000 ms allowed**. The last charter wait receipt recorded **45,569 ms** cumulative boarding wait; its last progress row is at 45,567 ms. The watchdog's current-step age was 4,351 ms. These are different clocks/scopes. No limit was widened, and partial arrival evidence does not waive the failed global gate or absent reopen proof.

## Original flight timing evidence

`originals/flight-original-job-lines.log.txt` retains all 44 original public-flight movement lines from the completed job log, in their original order. The selection was independently reconstructed by parsing the marker JSON and selecting `journey == passenger_flight`; its bytes match the separately uploaded original selection. The complete decoded job log has SHA256 `521733c7370e0f0be36979b8abdb042fc49a1a8deeec5602b30149227164d0bd` and is not duplicated here.

The first and last recorded movement observations span **987.252685 seconds of wall time** while advancing 2,664 server ticks and 133.2 seconds of native time. The last observation records `ARRIVED`, no longer riding, at the native destination platform. The derived receipt lists the three largest adjacent observation intervals with their exact nanosecond, server-tick and native-clock deltas. Those intervals measure time between observations; they do not identify the work that occupied that time.

The original `tickServer` HEAD/RETURN probe separately recorded a maximum body duration of **39.173251 seconds**. That probe omits outer event-loop work. The retained watchdog stack was captured later during charter waiting. This bundle establishes slow progress in this run but does not establish a terrain culprit or a specific blocked flight call path, and it makes no universal performance claim.

## Retained images and their limits

All five original 1280×720 arrival PNGs were visually inspected and compared byte-for-byte to the ZIP; their hashes and frame metadata match `result.json`. The international-train view has foreground track occlusion. The return and first metro views look through the car's door/window framing. A large foreground window pillar partly obscures the second metro scene, although the avatar and feet remain visible on the striped platform. The public-flight image clearly shows the avatar beside the aircraft on the arrival platform. These images provide scene context; the original runtime receipts support native identity, payment and alighting. The images do not prove charter completion, reload, or the complete flight path.

## Contents and verification boundary

Eight files are exact ZIP members: the full raw result, the original bounded latest-log diagnostic, the original watchdog diagnostic, and five selected arrival PNGs. Two further files are exact original completed-job-log line selections: 44 flight observations and five checkout lines. `review-receipt.json` is explicitly derived; `manifest.json` binds every retained input and derived file except itself by size, SHA256 and Git blob identity.

The original ZIP, full job log, worlds, jars and unrelated images are excluded to keep this bundle compact. Source and branch refs are unchanged. Hash/source/receipt consistency review does not replace the skipped strict full-acceptance verifier.
