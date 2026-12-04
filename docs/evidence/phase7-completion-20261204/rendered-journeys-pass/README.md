# Original rendered modern journeys pass

The [rendered-journeys job 145331344498](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47415885324/job/145331344498) completed successfully on published head `bc1e157a9327c97eef1dd521f00c843641f3f33e`, testing PR merge `57bed37be591f5225d4d9ea7cec99818d047a400`. Both commits have tree `8e9f47892725e94642ad793888520031993d95a1`. This result qualifies that exact source tree; it does not qualify later changes or the separate coastal-ferry fixture.

The original result records `status=passed`, `fixture=modern_complete`, 1,381 checks, 59 original screenshots, and final normal world shutdown at `2026-12-04T21:16:16.742140738Z`. The unchanged CI strict verifier then passed at `21:17:01 UTC` with seven passenger journeys, six native passenger legs, six owned road-vehicle frames, three owned private aircraft, two piloted private-flight checks, and verified road navigation. Its original timestamped JSON output and parsed summary are preserved here. Root independently repeated the unchanged strict verifier against all 59 original frames and the same merge source with the same passing counts.

## Observed outcomes

- Bus and cross-border taxi completed actual paid native rides. The taxi used the same 1,743 m road as the earlier failed run, observed 1,707.94 m of continuous travel over 5,367 native ticks, charged 14 gold, retained one saved vehicle and passenger, and completed bounded native arrival alighting. It made no route-corridor preload requests.
- International and return trains, the metro transfer, passenger AIR, and private charter completed their native journeys with exact ticket debits. The native passenger journey records state that no fixture teleport occurs after boarding.
- The same-world reopen retained five arrived native tickets with zero duplicate tickets, the original six road-vehicle records, three private-aircraft records without duplicate bodies, the property deed, and saved world identities. The fixture did not resample city terrain on reopen.
- The result retains the 7,200,000 ms fixture bound. The disposable observer's temporary mob-damage guard recorded zero canceled damage events, was removed before checkpoint, and restored the original state on reopen.

The retained final taxi observation has `driverStop=clear` and `stuckTicks=0`. No historical stalled actor is identified by this successful run. The separate failed-mount regression and its correction require their own source-attributed evidence.

## Preserved evidence and visual scope

`original-result.json.gz` and `original-diagnostic-latest.log.txt.gz` losslessly preserve the exact original artifact members. `receipt.json` records source identities, native outcome summaries, the verified 59-frame hash inventory, and all bundled file digests. `artifact-metadata.json` records artifact `15891102291` and its verified ZIP SHA-256. The complete 23 MB original ZIP retains all 59 frames; this compact bundle includes only three exact frames.

`border_taxi_moving.png` shows the native occupied taxi on the constructed road. `private_plane_airborne.png` is a near-runway view of the original private plane, not standalone proof of a complete cruise. `reopened_property.png` visibly records player ownership, permitted access, and the saved wallet. Completed movement and custody are established by the native receipts and strict verifier together with the frames.
