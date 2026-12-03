# AIR arrival and later fleet snapshots

This is the final reviewed five-file correction and a retrospective verification of the original rendered journey report. The original hosted strict job remains **FAILED**: [run 47210930214, job 144627804838](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47210930214/job/144627804838). Its original report and captures are preserved separately in [the original failed-journey bundle](../phase6-modern-journeys-0ecd167e/README.md).

## Corrected time boundary

The original verifier required every boarded AIR identity to survive until the later world-save snapshot. These public flights and paid one-flight charters use finite native service bodies, which can complete their circuit before that snapshot. The original public-flight body was present at the observed arrival and absent from later fleet observations before save. The removal callback itself was not observed.

The correction binds boarding to the original frozen native timetable, actual final boarding fleet, original model and native rider. It also requires the separate forced arrival observation to show the same live body in a complete, bounded native fleet at the exact arrival tick, stopped with open doors on its original siding. The paid ticket, passenger, destination, movement samples, actual client exit and physical alighting remain mandatory.

Native arrival has two legal forms. Ordinary arrival uses the actual current platform. A finite final stop can clear all four current/next platform/route IDs. That form now requires a narrowly recorded native witness: the actual arrival predicate, previous platform, two existing completed/outgoing path entries, exact stopping boundary and stop indices, positive dwell, and both native endpoint containment results. Zero IDs, proximity, or an `ARRIVED` label alone cannot satisfy it. Native rider removal is asynchronous, so either typed terminal rider boolean is allowed before the later client exit.

The saved fleet must still match the reopened fleet exactly. Paid owned road frames and private pilotable aircraft retain their original registration, native body, ownership and saved-state requirements. All movement, fare, ticket, geometry, native-clock and existing deadline checks remain. The Java change adds only the bounded read-only final-stop witness; it changes no journey or vehicle lifecycle.

## Validation and limits

- [Final source manifest](final-source-manifest.json) and [portable patch](final-candidate.patch) bind the five exact files against `5104bac256f1be819b15b711eafb3b8a7960bb83`. Patch SHA256: `62c52c3fc57f795db6a3a45646409cf5bb951dbfdc76a17015012ec4d0678b78`.
- [Focused controls](final-focused-tests.json) cover 64 Python tests, with no failures, errors or skips. The root independently ran all 64 against the integrated five files; its [original command output](final-root-focused-tests.txt) is retained. These cover refusal conditions for missing/replaced live bodies, identity changes, wrong platform/path witnesses, unpaid or lost tickets, bad alighting, and changed reopened fleet identities.
- [Final retrospective verification](final-original-reverification.json) passed the untouched 1,599,450-byte original report and all 58 decoded captures: 1,376 checks, seven passenger journeys, six native legs, six owned road frames, three owned private aircraft, two piloted flights, and five native identities preserved from save to reopen. The original source is `0ecd167e156963dcc1243e7fac1c369b27d8baa6`; the report SHA256 is `57582ad0ed3822bce511afac56033a0ceef17e950b5ac1d25958c03d152bb428`.
- The original public and charter arrivals contain ordinary current-platform metadata. They do **not** execute the new finite-final-stop producer branch. That branch has source review, pinned accessor evidence and synthetic positive/refusal coverage here; fresh hosted qualification remains required.
- The final [root review](final-root-review.json), [client review](final-client-review.json), [native semantic review](final-native-review.json) and [pinned accessor evidence](producer-accessors.json) have separate scopes. No new native JVM execution or human visual/gameplay signoff is claimed in this bundle.

The separately retained `initial-*` reviews in this directory describe the superseded ordinary-stop-only candidate. The `final-*` files cover both legal native arrival forms. This source-specific retrospective result does not certify the final combined source, release, or pack activation.
