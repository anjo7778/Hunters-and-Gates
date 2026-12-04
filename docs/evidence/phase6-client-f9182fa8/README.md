# Combined client failure at f9182fa8

This is a preserved failed acceptance result, not a qualification of the candidate.
Run [47162755180](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47162755180),
job `144454493498`, checked out `f9182fa891d68eddec50366dff4e50169483ae5e`.
Its tree `8d513c2ae5ea43ff0ee097f210125e3af34fdb73` exactly matches PR head
`2978b98cfd25ae67502e6a6187fcdcc910671f3a`.

The original report completed 3,483 checks and recorded 398 primary captures before
timing out at the actual inside-Sanctuary rejoin. The original inside-disconnect and
practice-body cleanup receipts passed. The subsequent player logged in at the saved
inside position, but the final original frame shows the Overworld arena. The strict
owner, checkpoint, vault and practice-lease assertions after the dimension guard
were not reached.

This bundle preserves the complete original `result.json` and the original failure
frame, byte for byte, from artifact `15754408638` (70,038,034 bytes; SHA-256
`155324700a6debfa13753604d4bae969cf923073ffce75841aa8b307da58a63c`).
The original archive's size and SHA-256 were checked; its directory lists 446 members.
The other images and full logs from that archive are not duplicated here.
`receipt.json` is a separately labeled derived review with the original-file sizes,
SHA-256 hashes and Git blob identities.

The original result cannot distinguish missing owner authority, unavailable
physical signature chunks, loaded signature mismatches or unsafe position recovery.
The review records the unloaded-signature possibility as a hypothesis only. The
subsequent read-only observer at `a009c70baaa0005ee1fb6e2e328937b0140bdfe8`
(run `47170430418`) is a separate experiment; its result must be interpreted on its
own source. Neither a later pass nor a repair changes this original failure.
