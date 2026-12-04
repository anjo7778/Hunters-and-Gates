# Original native timber economy-boundary failure

This directory preserves the failed native-modern result from [acceptance run 47415885324, job 145331344238](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47415885324/job/145331344238). It records **1 failure among 1,128 native tests**; it is not an acceptance pass or a corrected-fixture result.

The published head was `bc1e157a9327c97eef1dd521f00c843641f3f33e`. The job tested PR merge `57bed37be591f5225d4d9ea7cec99818d047a400`; both commits have tree `8e9f47892725e94642ad793888520031993d95a1`. `original-source.json` preserves the artifact's source attribution. The merge's parents are accepted main `86bfb6838065cc5703cf5fb989d1bc70b76e7c15` and the published head.

## Observed failure

`originalcollectorwalkschopsandlistsfiniteoriginaloak` failed at the original `NativeSocietyTimberGameTests.java:210` assertion:

```java
p.marketGold == 999 && state.payments().isEmpty()
```

The original failure message says: “Harvesting creates neither money nor an unfunded buyer after the funded axe purchase.” Its recorded operands are:

| Observation | Recorded value |
| --- | --- |
| Initial native economy cycle | 12 |
| Current native economy cycle | 13 |
| Wallet at the funded axe baseline | 999 |
| Wallet at the failed assertion | 1,049 |
| Wallet change | +50 |
| Native daily salary | 50 |
| Native market value | 4,400 |
| Native market purchases / sales | 1 / 0 |
| Pending payments | 0; `paymentsEmpty=true` |
| World tick / elapsed body ticks | 264,099 / 216 |
| Replay ticks | 0 |

The original log records the first timber output at world tick 264,094, elapsed tick 211. The assertion fails five ticks later, at `20:46:30.146 UTC`, with the cycle and wallet values above. The funded axe remains an original owned `STORED` lot, and the first harvested output is an original owned `FIXED_PRICE` lot; the failure includes their exact identities and the remaining unproduced cell identities.

**The +50 wallet change equals the recorded native daily salary and coincides with a native cycle change. This supports the native-income explanation. These observations do not directly instrument `HunterMarketManager.runDaily` or identify every writer to the wallet.** The exact failure message, including all operands and lot identities, is retained in `receipt.json` and the original XML. All 16 paid worn Fighter/Tanker melee cases and the living-body autopilot obstruction case passed in this same run.

## Original files and verification

- `original-native.xml`: byte-for-byte copy of artifact member `full-native.xml`.
- `original-latest.log.gz`: byte-for-byte copy of artifact member `full-latest.log.gz`; approximately 319 KB compressed, preserving the complete native log.
- `original-source.json`: byte-for-byte copy of artifact member `source.json`.
- `artifact-metadata.json`: GitHub artifact metadata for artifact `15890115509`, including its published ZIP SHA-256.
- `receipt.json`: source/merge/tree identities, exact failure text and operands, native case outcomes, file sizes, and original-file SHA-256 values.

The downloaded artifact ZIP's SHA-256 matched GitHub's published digest before extraction. Each copied file was compared with its extracted original. The separate GitHub job-log download returned `Transport closed`; the original complete native log is retained in the artifact member above. The rendered journey, coastal ferry, and independent generation gates are outside this native result's scope.
