# ED600 original-report reader compatibility preflight

**The existing whole-report and whole-movement-section extraction can preserve the new vehicle subsection without vehicle-specific decoding changes.** This is a source preflight only. No future artifact specification, terminal outcome, acquisition, reader execution or native result is supplied.

## Exact current source closure

The current source is `ed600a3db3aa4094b83d755060bef2c96b2bcdf4`, tree `c81d0623d471cf68404e5cababeb5fb76612e10e`, sole parent `286959d27d47b25adcb912190cd5af2ab163de9c`. A fresh commit read and seven narrow directory reads matched all **21 current canonical source pins**. All complete bodies were independently rehashed: **515,280 UTF-8 bytes**.

Source closure `b359d22684d118b39baa04b1d89cef6308fb0311` lists every path, byte count, SHA256 and Git identity. Relative to the prior reader's17 pins:

- Thirteen report/collector/observer/native-source bindings remain exact.
- Three existing source pins change: movement helper `78508af7bbdd063e65d55f117c8c87765bef8a77`, road fixture `9522db4133bb700a66edba92a4c1aa8e70c7b3f4`, and mixin configuration `8c8f220af1f898e49f019323e84520fa8dc1c65e`.
- Four source pins are added: vehicle helper `949faf4d027e983e7953ed5072405f9d0c8f87d4`, tick mixin `0467fbbc1320e8741163a9eba3f68f0bad69aa84`, lifecycle mixin `db62b4a2760f7733440885617efed90b10d65ea3`, and road lookup mixin `7ab644243ccd4fd865a0d1a2942b9e4553cb34ad`.
- The executed-workflow binding moves to `.github/workflows/phase6-journey-vehicle-ticking-observation.yml`, exact `58f4434726ae98f714bb6f289074399b48f154d2`. This retires the prior executed-workflow role, not its inherited file from the source tree.

The seven final source changes match map `dd244150fe18bf926e30547ee2653c00a54c9e76` and manifest `eb3768b591d12cc3e8609998e4cc87d7f7ef6d03`.

## Whole-value compatibility

The current movement helper places the complete vehicle snapshot at:

`journey_movement_chunk_observation.vehicle_ticking`

The unchanged world report writer publishes the entire parent movement value to result.json. The prior producer `664dd8e89578aed3ddc2db70605c567f5f456da3` preserves the original report bytes independently of parsing, and its derived export assigns the entire original parent value to document.section. It does not enumerate vehicle fields, select events or flatten the subsection.

The prior decoder `69d6530cba77a84ca5b676af1a0f1d20f46366f0` verifies original/decompressed byte identities, then uses generic recursive whole-value equality against the raw report when both strict parses are available. There is no nested vehicle schema to extend. Its source-count check derives from CANONICAL's keys, so21 updated pins require no new count logic. The original report, optional watchdog and whole derived parent remain the same selections; no extra vehicle frame is necessary.

This carries original current/closed/unarmed/error states, entry/normal/abrupt/non-invocation distinctions, mixed held-reference coverage, timestamps, omissions and refusals without interpreting them as success. The watchdog may republish the last completed report after a timeout. Its newer outer failure timestamp does not refresh the nested vehicle snapshot or imply terminal observer closure.

## Bounds and later work

The complete parent observer retains its original **65,536-byte /2,048-line** bound. If it returns payload_bound, not_armed or observer_snapshot_error, the reader preserves that actual fallback; it cannot reconstruct an absent subsection.

Reader bounds remain **16 MiB** for the original report/member and derived document, **1 MiB** for the optional watchdog selection and inspection receipt, **4 MiB** portable aggregate, **16 MiB** helper log, **128 MiB** ZIP, **512 MiB** expanded data and **512 members**. Strict-UTF8/JSON, gzip, framing, exact hashes and explicit omission handling remain unchanged. A strict parse failure retains verified original bytes and leaves semantic replay unavailable; no permissive conversion is proposed.

The old fixed files bind Journey286 and its observed failure, so they are not runnable for ED600 unchanged. A later reviewed retarget must use ED600's actual terminal/source/artifact/log-custody identities and truthful outcome prose. None of those future acquisition fields is authored here; no outcome, artifact existence, size or successful transport is inferred.

Exact source selections are `19291a117423d6ec320f90aa3c23d876fc0edcc0`. The static checker `dcf159e6a76f7a32e49abfb4a4119d914befef11` produces proof `47bcc0f270bda8e289f7ceea3799b194956a9785` with120 source/hash/literal checks. No reader factory, actual/synthetic accepted log, JVM/native operation, original endpoint, full-tree request, source edit or ref action occurred.
