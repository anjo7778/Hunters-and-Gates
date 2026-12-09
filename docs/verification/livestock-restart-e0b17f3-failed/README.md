# Failed original livestock restart attempt at e0b17f3

**This native attempt failed overall. Only the first process ran; no recovery
process or successful restart is claimed.** The original host receipt retains
`status=failed` and `failure="Invalid bounded native region size"`.

The immutable execution source was
`e0b17f329afabd901020aa83c3b2ecfedc954ad2`. The normal dedicated-server first
process reached the intended Food-only retirement boundary and halted with
code **73 after 42.060 seconds**, without a timeout or graceful shutdown. The
host retained its original cut files, then rejected the old entity-region
file before launching process two. There are no resume PID/command fields,
resume report, stopped receipt, recovery XML, or second-process log in this
attempt.

The original fault receipt remains `status=cut_ready`, `passed=false`, with
`graceful_shutdown=false`. Reaching this boundary is preparation for a
restart test; it does not qualify recovery. The separate
[ordinary build](../regional-build-e0b17f3/README.md) passed at the same source.

## Original checkpoint retained unchanged

The first process commissioned the normal 19-site Food district at
`(4096,192,4096)` in the existing bounded 56-chunk component fixture, seed 606.
Its actual cow moved from chunk `(259,256)` to `(258,256)`. The original Food
primary then retired that cow's roster identity before the original paid
harvest job could credit output. The report records seven active land animals,
sixteen fish, two remaining cows, and zero beef/leather output at the cut.

The retained eleven original cut files match both the fault receipt and the
host's captured hashes. All non-Food hashes are unchanged from the preceding
complete native checkpoint, including the original entity and block region
files and `level.dat`. The Food hash changed from the before-retirement
primary to the cut primary, and both exact original primaries are retained.
The actual fixture witness and original pre-cut `level.dat` copy are also
retained. No cut byte was repaired, padded, substituted, or reused for another
native attempt.

Region files are stored as deterministic `.mca.gz` copies to reduce size.
Decompression yields the exact original file bytes and hashes, including the
three original zero-byte entity-region files. This folder does not duplicate
the entire world.

## Reproduced reader defect and separate comparison defect

The original `entities/r.8.8.mca` is **17,320 bytes** long, ending in a
936-byte partial sector. The e0 reader required the entire region file length
to be a multiple of 4,096 and therefore rejected it. The requested old-cow
entry starts at sector 3, uses one allocated sector, and declares a stored
length of 1,078 bytes. Its complete compressed payload ends at byte **13,370**,
inside the unchanged file. Bounded decompression succeeds.

Independent typed-NBT inspection verifies the original cow UUID, entity type,
old chunk position, Food stock marker and original livestock-site tag. The
decoded cow compound also matches the fixture's complete `saved_cow` witness
exactly. This demonstrates a host-reader format refusal, rather than a missing
or truncated requested cow payload. It does not demonstrate what a second
native process would have done.

A separate read-only call to e0's original `verify_scheduler_only` also rejects
the before/cut pair. The native scheduler advances from 4,100 to 4,200. The
raw ledgers show three business `nextWork` changes, 120 citizen `nextRoutine`
changes, 22 citizen activity changes, and five changes each to hunger and
`nextHunger`. The original generic equality comparison did not model those
citizen routine transitions. This is a second checker correction needed for
the test contract, discovered after the actual host stopped at the MCA
reader. It is not a second native failure or a recovery result. The retained
diagnosis changes no acceptance gate and suppresses none of these fields.

## Provenance and reproducibility

The exact original host receipt, launch argument files, fault report, fault
console log, preparation receipt/log, four witnesses, run marker, and cut
files are retained. `prepared-source.json.gz` binds **3,463 source files,
5,825 compiled classes/resources, 15 native runtime artifacts**, and both
prepared argument files. Their original execution-checkout bytes were
independently matched before retention. The original host manifest hash is
`00b05d7de9000714e73ee763f65de542acb50dab4aa5cdca6e75f652365e534d`.

`original-acceptance-inputs.tar.gz` retains eleven exact source inputs,
including the original launcher/readers, their required Python dependencies,
native fixture/bridge and checker tests. Each member is bound to the original
prepared source manifest. The original checker log records **25 passing
synthetic Python controls**; those controls did not catch the actual native
partial-sector and citizen-routine cases.

Production Java and ordinary JUnit sources are unchanged from e0 to
`005fb13544fb863a969135554950bb41fa6add3c`. The Python checker tests did change
from 25 to 30 and were separately rerun at 005. The e0 build and checker
results remain attributed to e0; neither is relabelled as a later execution.
The original execution revisions are preserved in the separate
[source bundle](../regional-execution-source-005fb13/README.md).

[captured-inputs.json](captured-inputs.json) records original paths, byte sizes,
uncompressed hashes and compression. The read-only
[check_retained.py](check_retained.py) verifies retained bytes and reproduces
both original reader failures using the exact archived Python sources. It
decodes temporary file copies only; it launches no JVM and never writes an
original world. Its deterministic result is
[diagnostic-checks.json](diagnostic-checks.json).

From the repository root:

```sh
python docs/verification/livestock-restart-e0b17f3-failed/check_retained.py > /tmp/livestock-e0b17f3-failed-checks.json
cmp docs/verification/livestock-restart-e0b17f3-failed/diagnostic-checks.json /tmp/livestock-e0b17f3-failed-checks.json
cd docs/verification/livestock-restart-e0b17f3-failed
sha256sum -c SHA256SUMS
```

Every retained file except `SHA256SUMS` itself is checksum-bound. Logs end in
`.log.gz` and all checksum members are compatible with normal Git tracking.
