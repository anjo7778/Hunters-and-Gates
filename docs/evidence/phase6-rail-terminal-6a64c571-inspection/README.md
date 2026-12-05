# Original 6a64 journey evidence

The original source `6a64c571c609a5d9c7c17ddfe90481d7fe7f669d` failed its unchanged 78-minute native command with exit 124. Its hosted strict step was skipped. The last original report remains `running` at `passenger_flight leg 1 native movement checkpoint 2560m`; it contains 927 checks and 45 screenshot keys, with no completion verdict or watchdog report.

The separately reviewed read-only reader at `3cea3e58ac88a1d7fb137f85c657a4258fd7060a` completed as run 47345835277/job 145085167208. It downloaded the one fixed original artifact 15845802500, verified its API SHA256 and all 47 member CRCs/identities, and replayed the unchanged verifier against an exact clean source checkout and unchanged extracted members. The verifier rejected the original running status. Reader success grants no native qualification.

The original report and collector log retain their original bytes. The collector is stored in losslessly verified gzip form. The derived excerpt has 34 original byte slices independently checked after decompression. The native log is preserved in the adjacent original-log evidence directory. The reader job log is preserved here with its exact decoded UTF-8 identity, parser identity and bounded decoder provenance.

The original log shows completed rail and Metro journeys before flight, including transient client/server lectern state differences that resolved in this run. It does not establish the cause of the earlier 29ce lectern timeout or 0f guard refusal. During flight, actual native server ticks slow markedly, and the original runtime observer records an active server tick of 140.668288 seconds. These are measured delays, not a causal attribution to a particular source method.

All 45 original PNG bodies remain in the original artifact. No manual visual acceptance is claimed. The running report does not export the terminal protocol/guide buffer by design, and does not prove an empty buffer. Preserve original failure, inspector completion and strict replay outcome separately.
