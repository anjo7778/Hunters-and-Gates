# Phase 4 release and activation completion audit — pending

This is a read-only audit and execution checklist, **not acceptance, a release
receipt, or activation approval**. It was prepared on December 2, 2026 against
combined source `77a48087d77b7fca2b4acbb3b1cf0e102160f371`, tree
`00ce0b1a075969e95d711c9c5c615d337c9846be`. Root owns the continuing normal-journey
investigation and final source publication. No Gradle/Minecraft process, remote
mutation or root-worktree edit was performed for this audit.

## Authenticated state at audit

| Item | Observed state |
| --- | --- |
| Remote `main` | `0ee7d04ae382e763f98d4ac86c9cdd319c1bb141`; no drift from the saved baseline |
| Remote feature head | `1f9b9114d3ffc38682be0a6b2aadcd5064e204d3` |
| Source [PR #52](https://github.com/anjo7778/Hunters-and-Gates/pull/52) | Open, draft, mergeable; base is that same main; its description still names the old candidate |
| Superseded [PR #38](https://github.com/anjo7778/Hunters-and-Gates/pull/38) | Open, draft; close only after accepted PR #52 is merged |
| Durable checkpoint at audit | `a3017aec904e4b051c71a59bba13ffcffd0db442`; root is continuing to preserve newer work |
| `release/huntersgates-v0.6.0-alpha.1` and matching tag | Neither exists |
| Current active definition | `0.5.0-alpha.5`, lock schema 2; [activation PR #50](https://github.com/anjo7778/Hunters-and-Gates/pull/50) is actually merged |
| Alpha.5 public release | Release `465874781`, source `e5af6e83639a168f9cc7299a0aeb35e7fe5e845d`; JAR 2,676,633 bytes, SHA-256 `922dac72af6c16052c4a89a270d743e6b9c4168fb019317d1550f3ae3768d419` |
| Studio prerequisite | [v0.5.2](https://github.com/anjo7778/Minecraft-Test-Studio/releases/tag/v0.5.2) remains published from `597ce243ebad10f3e7d4a1bfc654cb1532f4e937`; authenticated sizes/digests match the saved candidate receipt |

The current root manifest and lock still have their original alpha.5 hashes:
`1f86c574bba07152a9eda5b335d28fe4bedb067676292d1157db4716e63a2820` and
`e9b562231c2ea1a9f47cf3f4e244ad0ca9662441f5e71723b794c9691d383f14`.
The dependency lock, `packlib.py` and `patch_automobility.py` hashes still exactly
match `docs/release-candidates/0.6.0-alpha.1/activation.json`.

## 1. Finish and publish the combined source candidate

Complete the demonstrated normal-journey issue and its bounded verification;
retain the accepted road, diagnostic no-load and terminal-alighting corrections.
Reconcile current continuation headers and the 18-row scope ledger with original
evidence. Keep the active root manifest/lock at alpha.5 during source review.

Publish the combined tree to `feature/phase4-final-acceptance` using the existing
Git Data publication mechanism. Preserve the current remote ancestry, lease the
ref update against its actual observed head, and authenticate the published
commit's complete tree against the intended local tree. Git Data commit IDs can
differ from local IDs; identical content must be established by the tree.

Update PR #52's concrete changes, exact published head/tree, actual test results,
known limits and remaining gates. It stays draft until the final source gates
and original-artifact review pass. The current old push/PR and isolated
diagnostic successes do not accept a newer combined source.

### Eleven required powers jobs

The leaf jobs in `powers.yml` and its three reusable workflows are:

| Job | Required evidence / strict check |
| --- | --- |
| `build-and-test` | Python regressions, licensed assets, Java build/unit tests, ordinary native and Society-absence suites, full current family/Society coverage, isolated runtime outputs, exact-source release bundle |
| `client-smoke / rendered-client` | Original ordinary rendered evidence and `verify_client_smoke.py`, including retained concurrent Phase 5 and Monster Society behavior |
| `city-smoke / rendered-cities` | Actual city-native XML, generated city client/save/rejoin, `verify_city_smoke.py` |
| `city-smoke / independent-city-orders (3)` | Original independent world report/frames and `verify_city_terrain_audit.py --expected-seed 3` |
| `city-smoke / independent-city-orders (23)` | Same strict independent city comparison for seed 23 |
| `city-smoke / city-disabled-order-control` | Both original control reports plus `compare_city_order_control.py` |
| `modern-smoke / native-modern` | Full modern unit/native and actual Society-absence XML, source receipt, runtime-profile switch/isolation checks, measured terrain/coarse survey records |
| `modern-smoke / rendered-journeys` | Complete generated seed-24 paid/public/private/aircraft journey and actual same-world reopen, `verify_modern_journeys.py` |
| `modern-smoke / rendered-coastal-ferry` | Seed 70 / 8 countries / size 4096 / 3 regionals; both original paid ferry legs, original captures, pause and reopen; `verify_modern_ferry.py --require-clock-pause` |
| `modern-smoke / independent-modern-orders (24)` | Fresh forward/reverse worlds and full-height original block results; `compare_modern_generation_order.py` |
| `modern-smoke / independent-modern-orders (29)` | Same strict independent modern comparison for seed 29 |

The normal job remains 60 minutes / 48-minute client, coastal 45 / 35 minutes,
and modern order 60 minutes / 24 minutes per independent process. Preserve all
existing assertions and timing. The standalone environment-visuals workflow is
not an additional release prerequisite in this pipeline.

Require completed successful jobs for the actual final candidate push and its
reviewed PR checkout; resolve their commit/tree identities explicitly. The
source PR also triggers compatibility and Windows delivery because its diff
changes `packlib.py` and the transformation helper. While both root definitions
still select alpha.5, these two jobs exercise that published pack and the updated
delivery library, not the candidate addon or the eventual twelve-archive pack.
They remain applicable PR checks and must pass; the later activation runs test
the actual new selection independently.

Download original artifacts promptly: core/client/city retention is 7 days;
modern retention is 14 days. Retain source/run/job/artifact IDs, original ZIP
hashes, logs, XML counts/failures/errors/skips, strict validator results and
original captures. Inspect the actual rendered views. A successful job badge,
collected-only diagnostics, a focus-filtered native run, or a reconstructed image
cannot replace a required original acceptance lane.

## 2. Merge accepted source, then publish the addon

1. Re-read main and PR #52 immediately before merge. If main has advanced,
   integrate its changes and rerun the affected exact-source gates; preserve UI,
   Monster Society and Phase 5 work. The audited no-drift result is a snapshot.
2. Mark PR #52 ready after evidence reconciliation, then merge with its exact
   expected head SHA. Authenticate the merged main tree. Close PR #38 as
   superseded only after this accepted merge.
3. Create `release/huntersgates-v0.6.0-alpha.1` at the reviewed main commit. Its
   **push** triggers all eleven jobs again plus `publish-prerelease`; manual
   workflow dispatch cannot satisfy the publisher's push-only context.
4. Keep main's complete tree unchanged until publication finishes.
   `publish_verified` re-reads current main and refuses publication when the
   release source tree differs, including documentation or manifest changes.
   Prepare later activation on a separate branch without merging it early.
5. The publisher alone has `contents: write`. It downloads the exact successful
   build artifact by artifact ID, verifies it against independent build outputs,
   creates/resumes only a matching draft prerelease, uploads the addon and
   `SHA256SUMS`, verifies uploaded asset sizes/digests, and publishes.

`publish_power_release.py` rejects another source/tag target, published version
replacement, unexpected draft assets, changed draft body or JAR identity. Its
bundle contains the JAR, `SHA256SUMS` and `release.json`; only the first two are
public release assets. The source receipt remains in the Actions bundle.

After publication independently read release/tag metadata and download the
actual public JAR plus `SHA256SUMS`. Check source SHA/tree, tag target, release and
asset IDs, filename, bytes, SHA-256, checksum contents and sole NeoForge mod
`huntersgates` version `0.6.0-alpha.1`. Reuse `inspect_jar` and the pack metadata
validator on those bytes. Keep a permanent release receipt; a CI JAR is not the
public artifact. Public release download access was checked during this audit
using the real alpha.5 checksum URL and its release-assets redirect.

## 3. Finalize the schema-3 candidate and create a separate activation PR

The prepared directory is `docs/release-candidates/0.6.0-alpha.1/`. Only the
addon's size and SHA-256 are unresolved in its lock template. Do not invent
either value. Copy the complete `first_party` record emitted by the successful
publisher, after independently verifying the public bytes:

```json
{
  "name": "Hunters & Gates powers",
  "repository": "anjo7778/Hunters-and-Gates",
  "modId": "huntersgates",
  "version": "0.6.0-alpha.1",
  "tag": "huntersgates-v0.6.0-alpha.1",
  "filename": "huntersgates-0.6.0-alpha.1.jar",
  "url": "https://github.com/anjo7778/Hunters-and-Gates/releases/download/huntersgates-v0.6.0-alpha.1/huntersgates-0.6.0-alpha.1.jar",
  "size": null,
  "sha256": null,
  "side": "both"
}
```

The null fields above are **pending placeholders**, intentionally rejected by
the production validator. The finalized size is a positive integer; SHA-256 is
64 lowercase hex characters. Source/run/release provenance belongs in a receipt,
not invented CurseForge fields on this first-party pin.

Promote `manifest.candidate.json` and the finalized lock to root `manifest.json`
and `pack.lock.json` on a new branch from released main. Preserve the distinction:

| Definition | Required final shape |
| --- | --- |
| Manifest | Version `0.6.0-alpha.1`, `manifestVersion: 1`, Minecraft 1.21.1 / NeoForge 21.1.259; exactly nine real CurseForge project/file pairs |
| Lock | `schema: 3`; nine `mods`, two `external_runtime`, one `first_party`; twelve managed archives |
| Added CurseForge runtime pins | Lost Cities project 269024/file 9730707, `runtimeGroup: cities`; MTR project 266707/file 8371973, `runtimeGroup: transport` |
| External runtime pins | Exact reviewed Automobility transformed `hg1` entry and Simple Planes Modrinth entry, both `runtimeGroup: transport`; no invented `fileID` |
| Automobility provenance | Keep upstream source hash/size and transformed output hash/size distinct, plus `automobility-client-entity-mixin-v1` |
| Overrides | Same six byte-exact hashes unless an independently reviewed configuration change is actually needed |
| Other schema fields | Dependency lock and activation receipt keep their own schema 1; changing pack lock schema does not change them |

`packlib._external_runtime` requires equality with its reviewed records.
`fetch_addon_dependencies.dependencies` rejects pack/development lock drift.
All three existing provenance hashes still match the prepared receipt at this
audit. The managed pack has twelve archives; the development fixture separately
contains WoM, which must not silently enter the active selection.

Validate the finalized root definition with `packlib.validate`, verify the
dependency merge without downloading, and run `python -m unittest discover -s
tests -v`. No new Studio release is needed: published Studio 0.5.2 already
contains the matching schema-3 delivery library and transformation helper.

### Activation gates

The manifest/lock PR naturally triggers **13 runnable checks**: the eleven
powers jobs again, installed-pack compatibility, and Windows delivery. The
release-only publisher is correctly skipped. Do not omit the powers checks just
because the addon was already published.

- `.github/workflows/compatibility.yml` runs Python regressions, installs the
  **actual released twelve-archive pack**, boots/ticks for 15 seconds, saves and
  cleanly stops a disposable dedicated server. Retain its `result.json`, JUnit,
  actual mod hashes/IDs and scrubbed logs; client gameplay is a separate gate.
- `.github/workflows/delivery-smoke.yml` checks out exact PR base and head SHAs on
  `windows-latest`. The base must still be the selected alpha.5 pack. It installs
  previous published bytes into a fresh cache, updates to the candidate, rolls
  back, resynchronizes, detects a missing addon and repairs it. It verifies exact
  JAR sets/pins, no incomplete transaction, and preservation of world markers,
  controls, loader-rewritten settings and another instance.
- Windows delivery produces authenticated job logs rather than a separate
  upload-artifact step. Preserve all six `PASS:` checkpoints, exact old/new SHAs,
  and printed `packlib.py` / `patch_automobility.py` blob IDs and SHA-256 hashes.

Re-read activation head/base and all final results, then merge with the exact
expected head. Re-read main's accepted manifest/lock and source provenance.
Document this as activation of the repository selection. It does not establish
that the user's own Studio installation has synchronized.

## Documentation still requiring final observed facts

Root is updating the two continuation headers; this audit does not edit them.
After actual source/release/activation results exist, reconcile:

- `docs/PHASE4_ACCEPTANCE.md`: all 18 rows with their actual final evidence;
  exact source/tree and suite counts; complete paid journey/reopen and original
  screenshots; publication and activation receipts. Keep genuine scope limits.
- `README.md`: current active release, modern-world capabilities, Studio 0.5.2,
  nine CurseForge + two external + one addon selection, updated launch/version
  instructions, final acceptance link. Preserve Phase 5 historical results while
  removing their wording that alpha.5 remains the current selection.
- `docs/ROADMAP.md`: current Phase 4 completion/activation status and evidence,
  without promoting unrelated future phases or aspirational vehicle types.
- `docs/PHASE4_PLAYER_GUIDE.md`: observed published/active status and actual
  displayed versions; preserve opt-in new-world creation, automatic ordinary
  services, geography-dependent ferry/island admission and native ownership.
- Transport/road/clock/terminal/no-load audits and runtime-cost record: final
  combined evidence references, measured cold-generation and native timetable
  limits; retain earlier failed artifacts and distinguish synthetic controls.
- Candidate README and `activation.json`: finalized public pin, source/release/
  asset/run IDs, actual verification and activation PR/check receipts; retain
  initial alpha.5 baseline hashes as historical provenance rather than claiming
  the live definition remains unchanged after promotion.
- `WORK_CONTINUATION.md` and `docs/PHASE4_NEXT_CHAT_HANDOFF.md`: final task status,
  accepted source, release and activation links, current main/pin, remaining real
  limitations. Preserve original checkpoint history and prior Phase 5 delivery.
- PR #52 and the activation PR descriptions: concrete final heads, passing gates,
  original evidence links and observed limitations. Do not require a file to
  contain its own future commit SHA; accepted PR/head/merge receipts supply that
  provenance without a self-reference.

## Available tooling and boundaries

The authenticated GitHub connector supplies read-only refs/commits/PRs/runs/jobs/
artifacts/logs/releases and Git Data blob/tree/commit operations, leased ref
updates, branch creation, PR editing/readiness and merge with expected head.
Those existing tools are sufficient for the authorized sequence. Branch/ref
publication triggers the configured workflows; no new diagnostic workflow or
permission flow is required for the release itself. The successful release job
owns the write token for release/tag/assets. Shell HTTP download access supports
independent public artifact verification; do not print temporary signed URLs.

This checklist leaves normal diagnostic diagnosis to its assigned owners and
does not change any production, observer, verifier, workflow or active pack file.
