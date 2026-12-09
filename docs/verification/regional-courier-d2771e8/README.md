# Original western and new eastern courier controls

The actual native GameTest server executed clean source
`d2771e8bb7e3565c53c030c968bd3891ae9be61a`. Both explicitly selected
controls passed, with no failures, errors, skips or diagnostic interruption.
The server completed its ordinary save and shutdown after 70.229 seconds.

1. `olderSourceBodyResumesOriginalLanesAndPhysicallyReturnsBeforeHome`
   preserves the existing western route and its original body-resumption
   behavior.
2. `easternTerminalUsesOriginalLaneForExactTwentyFourBlockRoundTrip`
   starts the same original driver at a declared older position, requires
   an actual walk back to the original warehouse dock, then traverses the
   existing eastern front-lane endpoint and exact 24-block external leg.
   It physically returns through that connection to the original dock.

Both retain the existing 900-tick movement bound, single body/UUID checks,
observed movement limit, blocked-terminal refusal, foreign/missing body
refusals and rejection of premature HOME release away from the real dock.
The eastern control requires more than 40 blocks of actual round-trip
movement; intermediate target decisions do not count as final arrival.

These are declared constructed component scenes. They qualify the actual
native courier behavior under those conditions, not generated-city
commissioning, regional vehicle delivery, industrial replenishment or a
distinct-process restart.

The exact command, selected-method inventory, original JUnit XML, compressed
runtime log, summary and launcher inputs are retained. `SHA256SUMS` binds
their bytes. The separate integrated build and actual addon-archive check
for the same source are retained in `../regional-build-d2771e8/`.
