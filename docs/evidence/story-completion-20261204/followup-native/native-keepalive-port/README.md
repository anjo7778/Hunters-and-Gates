# Native acquisition keepalive port

This bundle records the narrow port from integration commit
`8c67af3cf22750c44ac3f7c571f57cfcc20d9a42` into
`NativeSocietyGodAcquisitionGameTests.java` at story source base
`598e267053b0b743b6a6d7077454129df0151fb0`. The NPC acquisition fixture inherits
this shared transport loop.

## Exact scope

The port adds 33 lines and removes none. It observes only actual native outbound
keepalive challenges, queues their original IDs, and responds through the public
native `handleKeepAlive` method. The queue is bounded to two entries and the
response count to 32 within the existing acquisition wall limit. The passive
observer forwards every original packet and protocol-configuration message in
its original order. Cleanup removes only the owned observer and clears its
queue. The God evidence reports the response count; the NPC receipt separately
reports that inherited counter.

The original 180-second wall limit, 12,000-tick test limit, connected original
player checks, native combat, altar, original boss provenance, genuine drop,
acquisition, and lifecycle assertions remain. The port changes no native
keepalive challenge, timer, pending flag, disconnect rule, or player identity.
It imports none of the donor commit's unrelated native boss reload or acceptance
changes.

## Fidelity and evidence limits

`applied-keepalive.patch` contains the complete applied source delta.
`provenance.json` records the base and donor identities, complete file hashes,
and the exact five inserted blocks. Each block was compared byte-for-byte with
the donor. Removing only those blocks reproduces the source-base file exactly.
`git diff --check` passed.

The ported source SHA256 is
`d1490f2c1b6deb25c2dcf7b79d63ceacbd7297a6595a75f923e268f67110e346`.

This is source provenance and read-only review evidence. It does not claim a
compile, native acquisition pass, or hosted acceptance. Those outcomes require
separate receipts tied to the source actually executed. `manifest.json` hashes
all files in this directory except itself.
