# Actual Linux and Windows save-provider qualification

Source `9ee4d68665de504f12877f465778bc0db249f129` (tree
`ef4c16a07378df36521db1e971945d6a8df14f30`, parent `2978b98c`) passed
[diagnostic run 47167030277](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47167030277).
These are nine ordinary Java 21 save/checkpoint unit cases on each real host,
including native NBT, real file handles/locks and separate JVM retry. This is
not the full addon suite, native GameTest matrix, six-cut workshop gate or a
release acceptance.

The prior Windows-only annotation skipped one case in the Linux full suite,
which the unchanged publisher correctly rejected. The reviewed three-file
correction renames that case to
`nativeDeleteSharingPolicyPreservesOriginalAndAllowsRetry` and executes the
actual host's policy without an OS skip:

| Host | Original observed proof |
| --- | --- |
| Linux / ext4 / Java 21.0.13.1 | 9/9, zero skips/errors/failures. The real provider rejects `NOSHARE_DELETE`; the original bytes/inode remain intact. Atomic publication then succeeds while the original channel and lock stay open, preserving the old handle and a complete replacement path; ordinary retry succeeds. |
| Windows Server 2025 / NTFS / Java 21.0.13.1 | 9/9, zero skips/errors/failures. The original `NOSHARE_DELETE` sharing denial, preserved original bytes/file identity and successful retry remain intact. The unchanged strict Windows proof requirements pass. |

Each provider directory retains its original artifact ZIP, all three original
JUnit XML reports and the original `qualification.json`. All member bytes,
including line endings, were checked against the verified ZIP. The independent
XML rechecks equal the hosted results; eight source hashes match the reviewed
source and six compiled-file hashes are recorded by the hosted receipts.

`receipt.json` is the derived review and artifact/Git-object mapping; it is
explicitly separate from the original runner JSON. The diagnostic workflow and
its helper are not included in the canonical-source port. Production save code
and publisher zero-skip enforcement are unchanged. Only Linux and Windows are
qualified here; full combined-source validation remains required.
