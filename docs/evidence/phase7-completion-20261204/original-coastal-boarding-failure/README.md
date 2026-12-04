# Original coastal ferry platform-readiness failure

The [coastal-ferry job 145331344477](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47415885324/job/145331344477) failed on published head `bc1e157a9327c97eef1dd521f00c843641f3f33e`, testing merge `57bed37be591f5225d4d9ea7cec99818d047a400`. Both have tree `8e9f47892725e94642ad793888520031993d95a1`.

This run progressed past the earlier synchronous endpoint-generation watchdog. It created one real coastal ticket for 2 gold, changing the disposable customer's wallet from 1,000,000 to 999,998, and reached the actual native boarding step. It then failed before authoritative boarding with:

> Disposable ferry passenger lost the departure platform before authoritative boarding

The original result records `status=failed`, `fixture=coastal_ferry`, and the step `walk through the actual native open doors for coastal_ferry leg 1`. Paid ferry motion, return travel, the 24-second pause, and same-world reopen were not reached.

## Exact observed gate failure

At `21:32:22.960 UTC`, the height guard observed `(2944.5, 63.231523797587016, -1674.5)` against the expected waiting point `(2944.5, 64.0, -1674.5)`. No native vehicle was selected; the client reported `minecraft:void_air` below the player. All five preserved boarding samples show the player off ground with downward velocity, no fixture forward/jump input, and no nearby pushing bodies. Their counts are consistently one visible vehicle, one at the origin, zero matching itineraries, zero open/stopped candidates, zero door boxes, and zero valid platform boxes. Native server time continued advancing from tick 3,431 to 3,592.

The published fixture's approach checks only an empty player collision box (`RenderedModernTransitJourneys.java:282`), then teleports the observer before boarding. Its subsequent `actual platform synchronized` predicate at line 285 checks player proximity and screen closure, without confirming a client FULL chunk or supporting platform block. The unchanged height guard at lines 556–560 then detects the loss of footing. This source trace and the client observations support a readiness gap. The original evidence does not record the exact server supporting block, so it does not by itself establish a production dock-geometry defect.

The preserved native wait receipt retains the 240,000 ms stall guard and 2,700,000 ms coastal fixture limit. This failure is a direct height assertion, not an extended watchdog deadline.

## Preserved originals

The exact artifact result and diagnostic log are losslessly gzipped; the original creation and paid-ticket PNGs are included and checked against the original result hashes. No boarding, paused-travel, arrival, or reopened frame exists in this artifact. `receipt.json` retains the exact source identities, ticket transaction, five original boarding observations, native wait data, failure operands, and all file digests. `artifact-metadata.json` identifies artifact `15893560638` and its verified ZIP SHA-256. The full original ZIP is retained separately.
