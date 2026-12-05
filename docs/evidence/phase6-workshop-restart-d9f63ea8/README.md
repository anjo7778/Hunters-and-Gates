# Current Phase 6 native process restart evidence

This bundle binds both original six-cut restart qualifications to source
`d9f63ea8931cc8e4d7614caf3db3be11f8bd1c36`, tree
`6c37101c5bfc0e960ba60a69738298e091f5aa47`. The workflow explicitly checks out
and checks the PR head, so these are direct d9 runs. Workflow run:
https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47227833503

## Original archives and independent result

| Provider | Job | Artifact | Original bytes | SHA256 |
|---|---:|---:|---:|---|
| Linux / LinuxFileSystemProvider / ext4 | 144686737593 | 15786033255 | 6,109,708 | `01f51c633e825e3b0a3a51021159f235e5fd9f8b888487b71468f8000eee399e` |
| Windows / WindowsFileSystemProvider / NTFS | 144686737914 | 15784534909 | 6,100,135 | `d6e8682078f741e3c89ed1c9ac692e2e29ffc5711e50d6fa469f750c517fb8d0` |

Both original archives have 139 verified file CRCs. The unchanged canonical
`tools/verify_workshop_restart.py` passes all six cuts for the exact source and
required operating system. Each independent result equals both the original
`qualification.json` and `verified-provider.json`. The recheck reads the complete
original interrupted native owner/region files, fault and result NBT, startup
level bytes, original process receipts and all six recovery XML files. Each XML
contains one passing native recovery case with no failure, error or skipped node.
All original input/member hashes remain unchanged afterward.

| Cut | Native outcome | Production count | Linux resume ticks | Windows resume ticks | No-replay ticks |
|---|---|---:|---:|---:|---:|
| furnishing_intent | protected_incomplete_furnishing | 0 | 400 | 400 | 400 |
| fuel_witness | completed_exactly_once | 1 | 1701 | 1701 | 300 |
| staged_witness | completed_exactly_once | 1 | 1701 | 1701 | 300 |
| collecting_intent | completed_exactly_once | 1 | 1515 | 1501 | 300 |
| capture_witness | completed_exactly_once | 1 | 1701 | 1719 | 300 |
| released_markers | completed_exactly_once | 1 | 1579 | 1579 | 300 |

The original host records retain six distinct world UUIDs, separate original
fault/resume processes, fault exit 73, resume exit 0 and no host timeout per
provider. The existing strict verifier validates the actual custody and provider
relations; these summary rows do not substitute for that verification.

## Source and runtime binding

All 2,961 original prepared source rows per provider independently match the
clean d9 checkout. The exact original prepared manifests retain 4,790 compiled
class rows and 15 pinned native JAR hashes each. Those are hosted preparation
witnesses: this local review did not recompile classes or reverify loaded JAR
bytes. The canonical verifier and workflow hashes are recorded in
`independent-review.json`, along with the clean source status before and after.

Each `prepared-source.json.gz` is a lossless gzip of the exact original JSON;
`prepared-manifest-compression.json` records the original and compressed hashes
and the byte-equal decompression check. The provider JSON/XML files are unchanged
original bytes. `local-verifier-result.json`, `archive-verification.json`, the
API metadata and independent review are explicitly derived observations.

## Reproduction and storage scope

The complete original ZIPs remain outside the source tree because they include
native world snapshots. The artifact IDs and full member identities here locate
and authenticate them. Their computed Git blob IDs in the member manifests are
content identities only; they do not assert that the ZIPs or every native world
member was uploaded as a Git object. Only files listed in the final additive
upload handoff are uploaded for this compact evidence tree.

To repeat the strict review, obtain the exact original ZIPs and retain each under
`<evidence>/linux/original.zip` or `<evidence>/windows/original.zip`, extract its
original members under the corresponding `originals/` directory, and place this
bundle's archive manifests and local verifier results beside those directories.
Run the retained Python review against a clean exact d9 checkout:

```sh
python -B verify_originals.py --repository <clean-d9-checkout> --evidence <evidence> --output <new-review.json>
```

The local work used Python evidence checks and read-only Git only. No Java,
Gradle, Minecraft, native rerun, resource mutation or acceptance change was made.
The proof concerns abrupt native process recovery on the recorded Linux/ext4 and
Windows/NTFS providers. It does not establish hardware power-loss atomicity or
coverage of every storage provider.
