# Functional Building finish continuation â€” 2026-12-09

Status: baseline recovery in progress; not accepted, not merge ready.

## Recovered source and ownership

PR326 is open, draft and unmerged. Verified remote feature branch:
`feature/functional-generated-buildings-passenger-desks-20261208`,
head `6f731ee3c66ba40a60561150666c36d476cf24b5`.
Isolated continuation: `continuation/functional-building-finish-20261209`.
No existing feature checkout or unpublished functional change was found in the
inspected local repositories. Other worktrees and the Citylife checkout's
uncommitted WORK_CONTINUATION.md are preserved. No production profile, main
merge or release is authorized by this continuation.

## Required owner dependency identified before integration

The local authoritative Citylife branch `review/citylife-completion-20261208`
is at `eb40875ed697f5a4838b62946fcfcc68e9a12b22`. It retains an uncommitted
continuation note. Its older exact commits below descend directly from the
shared gameplay base `63f0eea8932fe1deea49540da3be3ca94ce022a8` and are absent
from PR326:

- `f3b64d461c4835668fc28a99a1b6b9768a22b164`: retain the first admitted direct
  construction stance as existing floor intent, with native regression.
- `c3539b553d2953d5ac37cbe79a4ec3e19a7d6b01`: bounded actual bed/table departure,
  current foot contact for paid work, worksite HOME/sleep admission, source
  workshop asset repair through existing reconstruction/crew/material owners,
  and observations for original native boarding/restart acceptance.

These are reviewed as owner-authored dependencies, not a separately invented
construction or sleep subsystem. Their historical component passes do not
qualify this combined source. Integration will retain PR326's residence sleep
admission, bed reservation cleanup and chunk-retirement hooks, and rerun the
unchanged full HOUSE and component contracts. Later wider-city/food/economy
changes on the Citylife branch are not implicitly imported.

The exact new push CI HOUSE receipt shows the worker grounded at Y=72.5625
over the original native bed head, with zero cargo and no native path at paid
cursor38. This matches the dependency's supported departure scope; causal
resolution still requires native baseline and corrected runs.

## Current-head CI baseline

Push run48398717541: eight successful verification jobs, four failed jobs,
prerelease skipped. PR run48398729966 has the same job-status counts. Separate
compatibility run48398729826 passed. Dedicated cold proof run48398717547 was
still queued when inspected; no result is claimed.

Original push artifacts were independently downloaded and SHA-256 verified:

| Artifact | Bytes | SHA-256 | Native result |
| --- | ---: | --- | --- |
|16338256143 build|3989940|dce5b33b6656af694be3d18bcc63614a9080ab7eb6479e217f61a5a7e95cf573|1169 cases, 2 failures|
|16337938600 cities|40675|cebb7366cdd05a0f454878637ca8ee0be3f526e88636969aa7bb96cf99dacea0|1210 cases, 8 failures|
|16339061086 modern|38891|da4249d006929c980c5c0c799ad0d37e6feab70666942db30051408e3dd54b8f|1285 cases, 5 failures|

These are distinct failed suites. HOUSE fails in all three; lectern controls
fail intermittently in build/cities but pass in modern. Other failures include
native readiness, body retirement, treasury callback and bucket return. No
failed suite or historical pass is relabeled.

Push journey job148664750209 completed private charter boarding, native flight,
landing, destination platform admission and disembarkation, then hit its total
watchdog during private-plane controlled landing/apron return. It remains a
failed whole journey with no qualified final reload. Original logs stay scoped
to their exact source; the earlier taxi/charter failures are not assumed to
reproduce on every run.

## Local resource custody

Initial inspected resources: about27GiB free physical memory; C: below1GiB,
E: about10GiB, J: over1TiB free. Existing unrelated native/rendered processes
are preserved. This source checkout is isolated under Codex worktrees; its
builds, copied runtime JARs, temporary data, worlds and evidence are on
`J:/CodexWork/Functional-Finish-20261209`. Shared Gradle dependencies are read
through the existing cache. Java21 is the existing Test Studio runtime.
Original test clocks and assertions are retained. No incomplete native run
counts as a pass.


## Additional finite control provenance before import

The exact bed-departure control from owner commit
`e236431a1c46a838ae80a6855fc485277b65d2ec` supplies an actual initial native
sleep/wake receipt before its one declared body placement. This establishes
the awake departure required by that component, with no clock edit, disabled
AI, later relocation or changed bound. Its earlier owner-added observations
retain Brain/home/pose/day data. Only this exact Java control file is imported
from that source; its freight/economy changes are outside this integration.
