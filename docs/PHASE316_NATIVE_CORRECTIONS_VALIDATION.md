# Phase 3.16 native correction validation

Production and test source: checkpoint 46, commit `d2e3c375682debb5d836e227e7a3e8da53702a1e`.

This isolated feature branch runs the unchanged full addon validation workflow. The five native failures and rendered rankings observation failure from run 46987393212 are documented in PHASE3_16_CHECKPOINT.md. Require the existing build, native GameTests, optional-dependency, rendered-client and city gates; do not relax assertions, timeouts or release checks. No publication or active-pack activation from this branch.
