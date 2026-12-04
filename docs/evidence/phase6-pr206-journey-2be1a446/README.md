# PR206 full journey: original failed global budget

The exact current PR206 journey **failed** at the unchanged 75-minute global budget while waiting at the real airport terminal for an empty charter aircraft with open doors. Its hosted strict step was skipped. An independent replay of the unchanged strict verifier against the untouched originals also refused the failed run status. This bundle does not qualify the complete journey or the source.

Source is executed merge `cb7bf5cd543d3da0e149a0a61858338d87b807ba`, head `2be1a446c9cba652d411e6a87cf6c07633cb7bcd`, identical tree `3433c7a1faa079f1da73576db6866569741b94b0`. Run `47274969211`, attempt 1, job `144846976945`. Original artifact `15818632618` is 14,871,464 bytes with independently recomputed SHA256 `d384adb37d3a1dc53b2705568599a0dad643ae3cd7f7a264eb9a96557b386cbd`; all 49 members passed CRC verification.

## Recorded progress and actual boundary

The original report contains 993 checks and 46 capture keys. It records the two international train legs, both metro legs and the public flight reaching their native destinations under four paid tickets. Those completed observations remain partial evidence: no charter purchase, exclusive-aircraft custody, private-aircraft acquisition or same-world reopen completed, and `reload` is empty.

The charter step began at 07:29:01.1691068 UTC; the total-deadline line was logged at 07:30:34.5660930 UTC. Seventeen retained AIR reads span 80,654 milliseconds of observation wall time and 80,650 milliseconds of actual native clock. Its own finite native wait and 45-minute AIR wall limits had not elapsed. The watchdog's 303ms step-elapsed value was refreshed by progress and is not the wait duration.

Earlier native boarding waits include 1,445.226 seconds for the first metro leg, with a matching 1,445.200 seconds of native time. Three sampled nonnull native door selections show an early opportunity and a later opportunity about twenty native minutes apart; the first opportunity's exact client riding/packet-timer state is unrecorded. The public flight's authenticated-boarding-to-itinerary-completion log interval is about 880.599 seconds, while its actual recorded leg spans 135 seconds of native ticks. That disparity has no producer-stack attribution in this run.

At public-flight arrival the original A320 was stopped with open doors at the future charter origin, while the same snapshot still recorded the passenger aboard. Charter preparation then re-requested the same 144 airport footprint chunks in reverse endpoint order. Its original 144 completion lines occupy a 30-second logged step. Their median request-to-observation time is 100ms; those measurements include polling and cannot be treated as isolated generation cost. By the first charter observation, 672 native ticks after arrival, the same aircraft had departed. None of these facts proves an earlier empty, unreserved charter or its exact remaining departure window.

`PrivateAirService.offer` retains its real public-route, endpoint, exact native platform/route, positive-door, empty-aircraft and reservation checks. This fixture discards unavailable offer messages; the final terminal UI message and sampled fleets do not identify every refusal. No clock, deadline, movement, authority or source change is proposed by this preservation bundle. The separate ordinary-input diagnostic is not assumed to resolve this global-budget failure.

## Original and derived material

The original result, bounded client diagnostic and complete hosted log are preserved with verified lossless gzip; the original watchdog and all five native-arrival PNGs are exact archive bytes. The full original job log is also already uploaded as immutable Git blob `011e1945c1ed5b39c0fbda6a955655d4930328c3`. The compact bundle omits the complete ZIP and the other 41 PNGs; the complete archive remains the original Actions artifact and every member identity is retained.

All five included arrival images were manually inspected. The return-train image is heavily occluded by the carriage, and the first metro image looks through its door. Images illustrate the scene; exact native identity and custody are supported by the original receipts. No charter, private-aircraft or reopen still is supplied.

`receipt.json`, `failure-and-partial-leg-review.json`, the stage timeline, source binding, terminal API values and endpoint analysis are explicitly derived review material. The endpoint excerpt consists of original consecutive hosted-log lines; the full original log is available beside it. `manifest.json` records all bundle payload identities, and the separate handoff records the actual upload results and concrete additive tree elements.
