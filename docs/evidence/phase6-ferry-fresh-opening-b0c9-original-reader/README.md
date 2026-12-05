# b0c9 Ferry original report and watchdog reader

This is a fixed, read-only custody reader for failed source `b0c9d0e12c1b2c04067f71e6339641b45fa64a17`. The producer, workflow, spec and decoder are frozen and independently clear. The distributed spec remains `ready=false`; root owns the separately reviewed ready-only fill, concrete helper tree, branch creation, one original ZIP acquisition and one hosted helper-log acquisition.

## Exact original

- PUSH run `47461937434`, attempt 1; job `145489336418`, `rendered-coastal-ferry`.
- Source/tree `b0c9d0e12c1b2c04067f71e6339641b45fa64a17` / `b9c134684f265632614976753b855cc2eadacf4d`; sole source parent `d17238bbd54c6a75834b05249d135f6175f77d0e`.
- Original artifact `15907648205`: 169,558 bytes, SHA256 `ffbad5d12b764d21ab55eff2b7999985defb6908755a77e0c416c5c6941543cb`.
- Native step 7 failed at the first-leg native-schedule boarding deadline; strict step 8 was skipped. Collector and original upload succeeded. These are saved terminal metadata, not new decoder acceptance rules.
- The original full native log `14ccb7306268c1a21e1c93136d23fbe969aa113c` is already consumed and preserved. This reader never requests it.

## Frozen deliverables

| Artifact | Git blob |
| --- | --- |
| Python producer | `42c452f03e17ccd491523336d13a2047efacd462` |
| Pending workflow | `b79b68ba7eea826430e5feeb9b45414ccd6fc727` |
| Pending fixed spec | `eab057a2ff0e2a1677e4b7ea0add231ffe0a2934` |
| Pure V8 decoder | `8108db7005dd25972e7dcd634dd4e125711b77da` |
| Full indexed derivation | `2d0058a04c1fe4dc6a68e19b56614c3b8f57efa0` |
| Full four-artifact patch | `35959dd6859859050ac44549ff6b7dbb8cb000a1` |
| Author checker / proof | `f3e7b33a9970105433492f8aa5aeea2f3dd2dc7c` / `93c2c845fc53de7908cb1c66caad054b3c8d077e` |
| Source and selector binding | `9e39773ba0e92cc73571ad05c7bff8f2011e35b0` |
| Pending execution/readback contract | `2d919efe33fe483cb94d57f2b1cfc27c8f0f4974` |

The proposed helper path is `.github/workflows/phase6-ferry-fresh-opening-originals.yml`, on `diagnostic/phase6-ferry-fresh-opening-originals-20261205`, with sole parent b0c9. It adds no native or canonical source change.

## Complete originals and explicit limits

The reader retains the entire original ZIP for 90 days, hashes every original member and checks every CRC. It rechecks originals, the ZIP and all 13 fixed source files after inspection. The exact original ZIP endpoint is attempted once; token credentials stay on the GitHub API request, and the redirected storage request is uncredentialed with no onward redirect or retry.

The complete `result.json` member is transported as lossless gzip, preserving raw bytes separately from compressed bytes. It carries all published `native_journey_observations`, including the controller's last-eight fresh-opening history, `events_total` and `events_omitted`, as well as `native_waits`, protocol and all other fields. Nothing reconstructs omitted original events. The controller's original log prints only its first eight transitions; the report stores its last eight.

The existing `native_rail_protocol_observation` value is additionally exported whole as clearly labeled derived JSON. Its exact raw-report identity and section presence are bound, and complete recursive equality is checked when both raw and derived documents parse under the unchanged strict parser.

The optional raw watchdog selector is the exact member `diagnostic-watchdog-modern-smoke.txt`, at most 1 MiB. The actual CityFixtureWatchdog MODERN writer, WorldSmoke output directory and complete-directory workflow upload ground this path. The collector does not create it. The writer can fail, so archive absence stays explicit. Its report is the last completed report with failure annotation and no post-timeout world query.

Archive limits remain 128 MiB ZIP, 16 MiB member, 512 MiB expanded and 512 members. Original report/derived document limits remain 16 MiB. Portable payloads share 4 MiB; individually oversized, compressed oversized, aggregate-omitted and missing outputs remain explicit. No PNG is selected.

## Decoder and verification boundary

Factory: `createFerryFreshOpeningReportDecoder(U, decodeGzipBounded)`. Dependencies remain utility `7852e040beff662ebf95dbcabb83d4003375c934`, gzip wrapper `f4d735e47f3e25dec637b6d16be7045d6c1aac3a` and its pinned pako `1a98d5055b5c8a0c21914c063dfada51e235115f`.

Root must supply the exact filled original spec, actual helper commit/run/job and identity of its already-saved whole log. Actual helper terminal and log-custody binding is external; numeric helper run/job IDs are not framed payload fields. The decoder verifies strict anchored timestamps/BOM handling, canonical base64, BEGIN/END identity, original source/run/job/artifact, complete hashes, conditional output order and explicit omissions. It does not independently reacquire the ZIP.

Static proofs reconstruct all four artifacts forward and backward: 13/21/7/9 indexed spans and 7/9/1/3 unified hunks for producer/workflow/spec/decoder. All 17 inherited Python functions, 14 complete JS helpers, strict framing and limits remain unchanged. No Python/YAML runtime, decoder factory, synthetic or actual hosted-log parsing, native execution or original endpoint was used for this authoring.

Independent producer/source/archive peer: `b55d4716b36c96a02846b8ce2f006d12719c1d55`, proof `f93a2e01d286c81872a992d31363263db48b3da2`.
Independent decoder/pairing peer: `43a80412afa23b1063be6354491850a5612c5076`, proof `ab587e865259c70a2019cd2bc4f40a63fda98159`.
Both are clear with no source revision.

This package grants no Ferry pass, later-leg completion, cause attribution, visual acceptance, whole-source qualification, release or activation. Root's subsequent actual recovery remains required.
