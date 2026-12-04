# Phase 6 main synchronization

Merged main 1ce7d0d220d2f7df706c17c4066d3a560fb7e091 (activated civic UI alpha.3) into the isolated Phase 6 branch from 6fb04d09db5c3ba4f5ea339e3815d2d3a5571e3e. Preserved all 37 nonoverlapping main changes including the new tablet and society UI, its assets, current build version and pack lock. Four shared files were reconciled: the release allowlist retains both sets of exact paths; the asset verifier retains the civic original-art rules and Phase 6 licensed assets/first-party definitions; release tests retain both lanes; rendered-client smoke retains the civic UI flows and the original Green Slime mesh probe. No changes were pushed to main and no release was promoted.

This is a source merge; rerun the complete build, native tests, rendered-client and packaging gates on the merged SHA. Prior passes do not verify the new combination.
