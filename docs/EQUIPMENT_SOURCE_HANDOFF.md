# Equipment source handoff

The exact six-pack candidate is 88cddb2a, native run 46709692259
and shader run 46709692075. This preparation workflow is read-only,
requires successful completed jobs on the same exact candidate source,
recomputes all 56 resource hashes, independently verifies native and
shader receipts and outputs an opt-in source-review archive.

Main at a0625af3 is 0.5.0-alpha.2; this visual source is 0.3.0-alpha.1.
Do not install the old addon JAR over main. The archive includes six
optional resource ZIPs and four bridge source review files, not a
gameplay JAR. Current-main integration must review the shared client
visual quality, shadow-pass guard and mixin registration before
Test Studio acceptance. No automatic activation, managed-lock change
or release. Explicitly invoke the preparation workflow only after
both candidate workflows pass. The contract tests mock independent
native validators only in their positive archive fixture; these mocks
do not constitute real native compatibility evidence.
