# Alpha.2 activation preparation — incomplete

This isolated directory is not a usable or accepted pack candidate. Do not commit
or apply `runtime-additions.INCOMPLETE.patch`, rename the incomplete JSON files
into a launcher definition, install them, or dispatch delivery/native tests now.
The alpha.2 first-party release pin is deliberately absent: the draft preserves
the exact alpha.7 first-party record until a real published alpha.2 JAR exists.

## Frozen preparation

- Active definition: main `e0acb790c8fb7a35e0bcaa21a1b3b491ce120b28`, pack
  `0.5.0-alpha.7`, Minecraft `1.21.1`, NeoForge `21.1.259`.
- Preserve all ten original CurseForge records, in their original order, and all
  six override records and files exactly. `base/` contains those original bytes.
- Add CF Lost Cities `269024/9730707`, MTR `266707/8371973`, and Curios
  `309927/6529130`, copied from the reviewed dependency lock.
- Add the complete approved Automobility and Simple Planes records to
  `external_runtime`, including transformation/source hashes and provenance.
  They have no invented CF file IDs and do not enter the CurseForge manifest.
- Planned schema 3 set: **13 CF + 2 external + 1 first-party = 16 archives**.
  The upstream Automobility input remains a separate verified cache object,
  not a seventeenth installed archive.
- `vendor/packlib.py` and `vendor/patch_automobility.py` are exact copies of the
  reviewed source and published Studio 0.5.2 commit
  `597ce243ebad10f3e7d4a1bfc654cb1532f4e937`; no Studio rebuild is needed.

`incomplete/manifest.incomplete.json` has the intended alpha.2 pack version.
`incomplete/pack.lock.incomplete.json` has schema 3 and the added runtimes but
still has the untouched alpha.7 addon pin. Neither file has a launcher-recognized
filename. The preview patch is **incomplete** for the same reason.

## Finalize only after actual publication

1. Finish final source qualification, merge the reviewed alpha.2 source and
   publish through `release/huntersgates-v0.6.0-alpha.2`. Keep main's entire tree
   unchanged while that release qualifies; the publisher checks tree equality.
2. Verify the actual GitHub release is published at the reviewed source. Obtain
   its publisher-emitted first-party pin, JAR byte size and SHA-256, and compare
   the release asset metadata and `SHA256SUMS`. Download the actual JAR from:

   https://github.com/anjo7778/Hunters-and-Gates/releases/download/huntersgates-v0.6.0-alpha.2/huntersgates-0.6.0-alpha.2.jar

3. Refresh a separate checkout from current main. Its active manifest, lock and
   six overrides must still match the frozen alpha.7 definition. If they differ,
   reconcile the current definition before finalizing; do not apply stale pins.
4. Fill the following arguments from the actual published release. These are
   placeholder argument names, not guessed release values. The helper performs
   no network request and cannot establish publication provenance by itself.

```text
python -B /home/agent/phase6-alpha2-activation-prep/finalize_activation.py \
  --base-root CURRENT_REVIEWED_MAIN_CHECKOUT \
  --released-jar DOWNLOADED_PUBLISHED_ALPHA2_JAR \
  --published-sha256 ACTUAL_PUBLISHED_SHA256 \
  --published-size ACTUAL_PUBLISHED_JAR_BYTES \
  --output /home/agent/phase6-alpha2-activation-ready
```

The helper refuses an existing output directory or output inside the base
checkout. It checks actual JAR size/hash and its sole native mod ID/version,
preserves the old ten CF records and six override files, verifies the closed
external-runtime records, and runs the reviewed pure definition validator.
It writes the final two JSON files, unchanged overrides, a verified pin receipt
and `activation.patch` into the new directory. It does not copy the JAR, mutate
the checkout, publish, install, commit, push or dispatch CI.

## Review and validation after finalization

Review `activation.patch`; only `manifest.json` and `pack.lock.json` change.
Apply it only to the separate activation checkout. The original override
files are carried for validation and must have no diff.

```text
git apply --check /home/agent/phase6-alpha2-activation-ready/activation.patch
git apply /home/agent/phase6-alpha2-activation-ready/activation.patch
git diff --check
python -B -c "from pathlib import Path; import sys; sys.path.insert(0,'tools'); import packlib; m,l=packlib.validate(Path('.')); assert len(packlib.all_mods(l))==16; assert l['first_party'][0]['version']=='0.6.0-alpha.2'"
python -B -m unittest discover -s tests -v
```

Those commands are for the future activation checkout; they have not been run
against a fabricated alpha.2 pin. Definition validation is not native or delivery
acceptance. The actual released-pack server command used by CI is:

```text
python tools/compatibility.py --output test-results --accept-eula
```

Run that only after the real release exists, on the appropriate disposable
activation runner. Require the canonical Windows delivery job rather than
substituting a Linux-only delivery simulation.

## Exact workflow triggers and gates

| Workflow | Activation trigger and source | Required behavior |
| --- | --- | --- |
| `.github/workflows/compatibility.yml` | Every pull request; also main pushes, dispatch and weekly schedule. PR checkout is the merge source. | Full Python tests, then actual released-pack NeoForge boot/tick/save/stop. Ubuntu, 20-minute timeout, contents read. |
| `.github/workflows/delivery-smoke.yml` | Pull requests changing `manifest.json` or `pack.lock.json` (also listed override/delivery paths). Reads exact PR base and head separately. | Actual Windows install, upgrade, rollback, resync and missing-addon repair; preserve saves, controls, loader-written settings and neighboring profile. Windows, 20-minute timeout, contents read. |
| `.github/workflows/powers.yml` | Both changed JSON paths are in its PR path filter. | Existing build/native/player/NPC/client/city/modern groups remain required. Publication is disabled for pull-request events. |
| Phase 6 preflight/restart | Restricted to matching `integration/phase6-` PR branches and their own source/test paths; manifest-only activation does not invoke them. | Final addon source must already have its separately accepted two-provider workshop results. |

Open the separate activation PR against current main after finalization. Do not
use a `release/huntersgates-v...` branch for a pack-definition change. Wait for
the actual activation jobs and review their exact sources/artifacts before
merging. A published source release or a locally prepared definition does not
establish that any user installation has synchronized the pack.

## Preparation checks already performed

The source definition and all six overrides were read and hashed; the ten old
CF records and original first-party record were preserved exactly; the three
CF additions and two external records were copied unchanged from approved pins.
The draft has sixteen planned records and the two delivery helpers match Studio
0.5.2. Only syntax and offline structural checks apply to this unfinished prep.
No released alpha.2 bytes, install, server boot, Windows delivery or CI pass is
claimed. Root checkout and remote refs remain untouched.
