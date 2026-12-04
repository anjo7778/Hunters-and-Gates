# Original Phase 6 preflight attempt — d9f63ea8

This bundle preserves the first preflight attempt on source
`d9f63ea8931cc8e4d7614caf3db3be11f8bd1c36`, tree
`6c37101c5bfc0e960ba60a69738298e091f5aa47`.
The original Linux lane failed; the original Windows lane passed. The separately
authorized single Linux retry is outside this bundle.

| Original execution | Job | Native workshop cases | Genuine acquisition originals | Provider units |
| --- | --- | --- | --- | --- |
| Linux | 144686736697 | 54/55; one required failure | Player 1/1 and NPC 1/1 | Not included in this artifact |
| Windows | 144686737254 | 55/55; zero bad or missing cases | NPC 1/1 | 9/9, actual Windows provider |

The Linux failure is
`nativetankerusespaidwornwarhammerwithoutrankgrant`. Its unchanged 700-tick bound
ended with two observed false native hit returns and no registered native hit.
The original report and both original compressed archives remain unchanged.
This preservation/data review does not supply a production fix or replace that
failed result.

## Exact originals and independent verification

The two files in `originals/` are the complete original Actions ZIP bytes:
Linux artifact `15785076880` (2,592,254 bytes; 25 members) and Windows artifact
`15784398382` (2,300,982 bytes; 17 members). `manifest.json` records their full
SHA-256 and Git blob hashes. Both archives were independently hashed and every
member CRC checked locally after the separate hosted backup had done the same.

The hosted backup ran as [47235162560](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47235162560),
job `144712219147`, from
`0e88f8b22ba1ad7539958662487666c690d63fb4`, tree
`e06c03696b9475ef30a44003be948b20be90f927`. That commit has exactly one parent,
the original d9 source, and adds only its reviewed backup workflow. It ran no
native test and changed no original run, release or repository ref.

The independent backup artifact is `15787838725`, 4,913,748 bytes, SHA-256
`a70fd87cc02367cdb97e5dfe214524967b1cd2046a39bcb624fb63042df95cca`,
with API expiry `2027-03-04T00:18:39Z`. It contains both unchanged original ZIPs,
the backup provenance and four original API response bodies. All seven outer
members and all nested original CRCs were independently verified.
`backup-provenance.original.json` and `original-api/` preserve those exact
hosted files. `backup-job.original.log.txt` preserves the connector's complete
decoded job log, including its original leading BOM; raw HTTP log bytes are
not claimed.

## Scope of the local data replay

`original-data-replay-review.json` was produced by `review_originals.py` using
the unchanged verifier functions from clean d9. It reproduces the original
Linux failure, Windows 55/55 and 9/9, and the retained genuine acquisition
results. It rechecks all original custody-input hashes and independently
matches all 2,958 player source files and 2,959 NPC source files to the exact
checkout. The actual Windows evidence identifies Java 21,
`sun.nio.fs.WindowsFileSystemProvider`, NTFS, real delete-sharing denial and
recovery, with original bytes preserved.

The source manifests declare the original compiled-class hashes, and their
original hosted verifiers checked the compiled workspace. Those compiled bytes
are not contained in these preflight artifacts, so this independent replay does
not claim to have rehashed them. Temporary alias directories map the exact
archived inputs to the verifier's expected filenames; they are not new game
worlds. No JVM, Gradle, Minecraft or new native execution was used for this
review.

`local-archive-review.json`, `backup-peer-review.json` and
`backup-terminal-api.json` are separately identified derived reviews/snapshots.
The backup and local replay do not confer release or pack-activation acceptance.
