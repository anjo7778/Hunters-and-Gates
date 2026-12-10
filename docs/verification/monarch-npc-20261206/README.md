# Monarch and NPC verification

This bundle accompanies `docs/MONARCH_NPC_OVERHAUL.md`. Its entry point is
`receipt.json`, which distinguishes completed gates, earlier failed or incomplete
attempts, source bindings, and remaining acceptance limits.

The implementation commit is
`c9da05efe7828c2e021795b45a9d2f8d2c08b1d5`. The complete native core and build
executed at `5d199100af46e2a45ecd12e0af2e81d5478363ff`. The later diagnostic
qualification is `a02f433f7b0b74c5daacf88df7bf7b59e7025c56`.

`source-binding-5d199100-to-a02f433f.json` identifies their sole difference:
read-only packet/source/geometry diagnostics in `SansRemoteCueGameTests`, with
its original warning timing and safety assertions retained. The complete core
and build receipts keep their actual earlier execution identity. The complete
Society-absence profile exercises the later committed snapshot.

`source-binding-c9da-to-a02f433f.json` checks the actual Git diff and per-file
manifests from implementation through qualification: only four native GameTest
files changed. Production code, client code, catalogue inputs, and all 263 files
under `tools/` and `tests/` are identical. Some Python checks also inspect Java
sources; the full Python receipt therefore stays at its original execution
commit, with the changed GameTests listed. The generation and targeted runtime
package-isolation checks retain their own recorded execution commits.

## Evidence scopes

- `rendered/` contains the original focused gallery result, losslessly archived source manifests,
  strict validator output, screenshot hashes and all 30 original PNGs. It
  verifies 19 paid player casts and two separately qualified native NPC Shadow
  casts, with 332 checks across 807 rendered frames and 554 world frames.
- `python/` contains the complete 1,067-test Python run on the implementation
  commit, including its original log and hash.
- `native-core/`, `build/` and `without-society/` contain the terminal receipts
  for their named profiles. The top-level receipt records their actual outcomes
  and counts; one profile is not substituted for another.
- `prior-attempts/` preserves compact failure and incomplete-run provenance.
  Those results are historical diagnostics, not passing acceptance evidence.
  Repeated full source manifests are stored as deterministic gzip files; their
  index records both the packaged and original hashes and extraction commands.
- `fixture-followup/` preserves the concrete Destruction placement failure,
  its subsequent passing focused case, the three passing Plague scenarios, and
  the two passing Sans diagnostics cases. Its archived source and patch identify
  the actual uncommitted diagnostic inputs. Neither is a full-suite result.
- `visual-review.json` records the limited manual inspection separately from
  the automated gallery verdict.
- `execution-notes.md` records the original local commands and runtime limits.
  Its scratch-helper paths describe the verification environment; they are not
  installed product commands. `external-archive-index.json` preserves the
  original archive inventory, including files intentionally not duplicated here.
- `qualification.bundle` preserves the actual local execution commits and their
  history after the repository baseline. `qualification-bundle.json` records
  its prerequisites and integrity. Remote publication preserves exact Git trees;
  the authenticated Git API creates its own commit identities.

The gallery's original source tag is `local`. Its before/after content manifests
are identical and bind the capture to the implementation commit. HEAD moved
from the earlier checkpoint to that commit during the capture, without changing
any source input. The original metadata is retained rather than relabeled as an
exact-commit launch. The subsequent four-fixture delta is recorded independently.

Native XML counts include every executed testcase node. Some existing
unprefixed methods have the same display name in different holders; duplicate
names are recorded separately rather than discarded or renamed.

## What these tests establish

The qualification fixtures supply explicitly synthetic earned-state prerequisites
and then exercise real native selection, ownership, payment, cooldowns and
effects. Material and route cases operate on original inventories, Commerce
records, saved routes and actual damage or movement. These are component and
integration tests, not evidence of a complete natural progression playthrough.

The focused gallery checks exact authored techniques, native resource spending,
the actual caster, production render channels and current-frame manifestation
markers. The separate manual review confirmed that the final Void frame visibly
contains its tilted orbit ribbons after the double-sided winding correction.
Judgment framing, overlapping cohort labels and partial NPC Shadow retainer
occlusion remain presentation limitations.

The automatic `human_visual_acceptance: false` and
`complete_client_acceptance: false` flags remain unchanged. The bundle does not
claim complete visual polish, every camera angle, full reconnect/installed-pack
acceptance, every optional-dependency combination or measured endgame parity
with the native Shadow Monarch.

## Recheck the focused gallery

From the repository root at the recorded code inputs:

```sh
python tools/verify_monarch_gallery.py \
  --evidence docs/verification/monarch-npc-20261206/rendered/client-evidence \
  --source local
```

The original source manifests and result files retain their recorded workspace
paths. The top-level artifact index identifies the copies in this bundle and
their exact SHA-256 hashes.

Full source manifests use lossless gzip where indicated. The corresponding
compression index also records each original JSON hash, so the original bytes
can be recovered and checked without changing the source tag or execution
metadata. Gallery verification reads the unchanged `client-evidence/` files.

## Reproduce the recorded local commits

The incremental Git bundle requires baseline
`83018d47e24310c6add022f7ed8db5d2216584bb` to be present in the clone. Verify
its SHA-256 against `qualification-bundle.json` before importing. From a clone
that contains the baseline:

```sh
git bundle verify docs/verification/monarch-npc-20261206/qualification.bundle
git fetch docs/verification/monarch-npc-20261206/qualification.bundle \
  HEAD:refs/heads/verification/monarch-npc-qualification
```

Use a separate worktree at the desired execution commit to reproduce a gate.
The recorded local qualification commit and published code commit have the same
Git tree; the final evidence-only publication is linked in `publication.json`.
