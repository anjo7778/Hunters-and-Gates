# Initial Phase 8 baseline evidence

Source: `50afdd63e75d337c14952903e9c6c541a41483d2`.
Tree: `a2cfd686ebb781a86fc8976c4469d30774953ebe`.

The original full build, main/GameTest/client compilation, 433 unit tests,
361 Python tests and 454 native GameTests passed. The native process exited 0
after normal save/shutdown. `receipt.json` binds the original log/XML hashes,
and `native-results.xml` retains the original native report. The compressed
log is scrubbed using the existing repository scrubber; the receipt records
both its uncompressed retained hash and the distinct original log hash.

`population-baseline.json` was validated against the original runtime log and
XML with the validator from this source before those files were copied.
This was a fresh disposable server world, two JVM-visible processors and a
2 GiB maximum native heap. It is the existing 48-loaded/1,024-offscreen cohort,
not a larger population or rendered client.

This initial source precedes the final sample-freshness assertion and collector
hardening. Later results must retain their own source identity; these passing
results do not silently certify later changes or Phase 8 final acceptance.
