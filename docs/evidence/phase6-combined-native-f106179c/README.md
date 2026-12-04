# Combined native landmark observation at f106179c

The isolated, instrumented native replay passed **846/846 full-runtime cases** and **498/498 cases without Society**, with zero failures, errors, skips or duplicate case keys. The unchanged city-only and restored-full runtime isolation steps also passed. Both Sanctuary cases pass in each profile; the original paid-worn-mace native case passes in the full profile.

This is source-specific component evidence. It does not identify the cause of the earlier AEC landmark timeout, qualify a production correction, or replace final combined-source release gates.

## Exact source and run

| Binding | Value |
| --- | --- |
| Diagnostic source | `f106179c843c8543ec42dd9dea96a71397ba0fbb` |
| Tree | `aac2cca17ac3f1bb1a6792aced21750442cde0e1` |
| Parent | `aec2cf708859576dfc4e46733d5f4bac5488fa8b` |
| Canonical code ancestor | `7d2602b8eb7800b7226f89d3e9e0d9c203000618` |
| Hosted run | [47197210369](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47197210369) |
| Native job | [144578538057](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47197210369/job/144578538057) |
| Original artifact | `15772776506`, 45,397 bytes, 11 members |
| Artifact SHA-256 | `5bf92a18da1bf0ad997cede7ab7233dda1ee57749390ea8e0244224dadbe1d17` |

The source adds a diagnostic helper and six fixture lines to AEC. Removing those six lines exactly reproduces the original fixture. Independent complete-tree comparisons verified all other 3,963 AEC entries unchanged, including production code and the complete canonical native job. The same single-job wrapper retains its original action pins, permissions, 35-minute limit, full/absence/isolation commands, funds collector and artifact upload. No PR, main or release ref was changed.

## What the native snapshots show

| Profile | Pending observations sampled | Completion observation | Native tick delta | Terminal read begins after | Measured snapshot capture total |
| --- | --- | ---: | ---: | ---: | ---: |
| Full | 0, 1, 128, 512, 1024 | 1206 | 1205 | 316.065396 ms | 4.370192 ms |
| Without Society | 0, 1, 128 | 469 | 468 | 190.476753 ms | 5.028896 ms |

Observation 1 shares the admission tick; each later observation count minus one equals the recorded GameTest tick and native game/server tick delta. The original observation bound remains **2300**, the test timeout **2400**, and the sequence length **2301**. Neither successful case reached the bound, so there is no 2299/2300 snapshot to interpret.

At the intermediate samples, all 25 cells had completed native `structure_references`, no cell was available through `getChunkNow`, and the exact original native ticket object remained present with the correct native type, center key, level 31 and timeout 0. At completion, the native builder had run once, all 25 cells were available through `getChunkNow`, all 25 generation `FULL` futures had succeeded, native pending/unraised state was cleared, the saved site remained, and the original ticket was gone. The successful original XML case establishes that its remaining geometry, save-codec and ticket assertions also completed.

The native holder's separate full-access future remained pending in 14 cells in the full profile and 10 in the absence profile. Those fields are retained separately from generation `FULL`, native `getChunkNow` availability and ticket-derived target status. They must not be summarized as every holder future being complete. No snapshot reported an active modern FEATURES coordinator session. Each snapshot is a finite sequence of reads that can race asynchronous generation, rather than an atomic view of all fields.

The measured capture sums include the terminal capture: 0.810459 ms in the full profile and 0.551810 ms in the absence profile. They exclude per-observation sampling dispatch, constructor work before the first capture, and final JSON serialization, file writes and stdout. They therefore do not measure total instrumentation runtime. The observer does not request or join chunks, refresh tickets, change clocks, pump work, sleep or enlarge a deadline. A passing instrumented replay does not prove that observation had no timing effect.

## Original funds and retained evidence

The unchanged bounded funds collector retained all 21 matching full-runtime observations (64,999 bytes), with zero dropped matches or truncated scan. The original buyer starts at 1000 gold, pays 20, retains 980 through native combat and the saved-state handoff, and the real seller receives 20 only on the explicit claim. All observed live funded totals remain 1000. After the saved-state handoff, the detached old fixture payable is identified separately from the installed live state. This passing replay does not establish the cause of the earlier funds failure.

`original.zip` is the exact Actions artifact. Every file under `originals/` is byte-identical to its archive member; only the funds log's filename gains `.txt` for repository retention. `receipt.json` records original member names and all byte/hash bindings. The root and independent reviews rechecked the ZIP, all 11 members, unique XML case counts, snapshot bounds, tick coherence, ticket identities and capture sums.

The complete hosted job log could not be retrieved: the dedicated supported tool returned `Transport closed` twice here and independently for root. The exact tool failures are retained in `log-retrieval.tool-responses.json`; no full-log bytes are claimed. The original artifact still contains both observer JSONs, both XML reports, funds observations, cost records and exact source receipt. Hosted job/run metadata establishes that collection and both isolation steps passed. No further unchanged retrieval attempts or unsupported download paths were used.

The earlier uninstrumented AEC run and its sole timeout remain preserved separately under `../phase6-combined-native-aec2cf70/`. The state at that earlier 2300-observation boundary was not recorded, so this passing replay does not settle whether its cause was asynchronous generation timing, other native work or another state.
