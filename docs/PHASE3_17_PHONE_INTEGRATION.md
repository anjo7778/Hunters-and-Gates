# Phase 3.17 / smartphone integration candidate

This is an isolated review branch, not a merge to main or a release.

## Source identity

- History parent: `e3343fe5ed1c53651ccd956b9591c9d193f870fa` (PR #57).
- Smartphone parent: `66687e2b521004128af5e9de5daa1a3954c0a1a5` (PR #56).
- Combined commit: `4a69a269feb2b8e51d23545bc1867ee87715f4e7`.
- Combined source tree: `69be2e3906844c402b52390da951d3facee836f7`.

A complete recursive Git tree comparison against both parents and their
common base found two overlapping source files, HuntersGates.java and
RenderedClientSmoke.java. Their registrations and distinct acceptance
steps have been reconciled. The complete combined tree contains 664
leaf entries: 658 match the intended parent blobs and file modes exactly;
the remaining six are deliberate integration edits (including the two
overlaps). No parent file was silently discarded. The original branches
remain unchanged.

## Phone history app

The actual phone News tab exposes a World History button. It requests
the same authenticated server-owned public archive used by the existing
history command and Society page, using the existing bounded network
protocol and request budget. It does not add a second archive, a new
wallet action or a private-record projection. The initial screen is
a loading/unavailable view until its matching server response arrives.
Closing the archive returns to the original phone instance and its
previous News tab. The button is disabled while a native collection or
market request is pending, so navigating cannot discard those replies.
The public archive is read-only and available independently of phone
ownership; access through the phone does not introduce a new credential.

## Required verification

The combined rendered client retains the original history, Society,
phone, city and power checks. Actual smartphone use must open the
authenticated phone before and after the same-world reopen. Its News
button must open a populated archive with the real server reply,
return to the same phone and preserve the public record count.
The existing focused history verifier additionally requires the two
original phone archive framebuffers, their recorded hashes and measured
contrast, and both navigation/rejoin receipts.

No combined build, native GameTest, rendered history/phone acceptance,
or live performance claim is made until the exact candidate is tested.
The original Phase 3.17 targeted history tests at
[run 46959620633](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46959620633)
are still separate. Phase 3.16 original-world founding activation, Phase 4
physical monuments/rescue/reconstruction, and any newer Phase 7 modules
are not included in this two-parent integration. Do not merge into main
or publish the existing alpha.5 version from this development source.
