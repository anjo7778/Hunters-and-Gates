# Preserved execution sources through `005fb13`

This Git bundle retains the original exact local execution commits against the
already published prerequisite `2167d0fbed5a3687189a2fd63a94b5bfc09d42c5`.
Authenticated connector publication may assign a new commit to the identical
final reviewed tree. That does not change or relabel these execution sources.

| Exact source | Retained observation |
| --- | --- |
| `04b4ef6bdafc711b75fc1d99a669eee7041a55d7` | Original mall metadata diagnostic; no new eligible pair, no physical acceptance |
| `e0b17f329afabd901020aa83c3b2ecfedc954ad2` | 1,712 ordinary tests and archive inspection passed; first livestock process attempt failed before resume |
| `005fb13544fb863a969135554950bb41fa6add3c` | Revised native fixture compiled; 30 Python controls and the fresh two-process livestock retirement cut passed |

Production Java and ordinary JUnit paths are byte-identical between `e0b17f3` and
`005fb13`. The latter changes the restart fixture, host/checker, checker controls
and protocol documentation. Later publication-preparation changes are limited
to documentation and retained evidence. Earlier tests are not relabeled as
executions of a later commit.

After cloning the published repository containing the prerequisite, verify and
import the original source ref without changing the current working tree:

```bash
git bundle verify docs/verification/regional-execution-source-005fb13/execution-sources.bundle
git fetch docs/verification/regional-execution-source-005fb13/execution-sources.bundle refs/heads/checkpoint/regional-execution-005fb13:refs/remotes/evidence/regional-execution-005fb13
git show 005fb13544fb863a969135554950bb41fa6add3c:tools/verify_food_livestock_restart.py
```

`source-revisions.json` records the exact trees, parents, prerequisite and
bundle checksum. `bundle-verification.txt.gz` retains the actual successful local
Git verification. The bundle preserves source history; the separate run
archives contain the actual process and test evidence.
