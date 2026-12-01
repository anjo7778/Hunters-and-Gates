# 0.3.0-alpha.1 verification record

[Release](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.3.0-alpha.1)
was built from `a0d82cb629e9e1473fdb6c034ef6f5902cdbded2` after all required
[release workflow jobs](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46566124834)
passed. The published addon is 668,822 bytes, SHA-256
`2076e44c751e86a8cfa6539bb07f296a19f3fcad34620fe18f4bea41a4c0b131`.
GitHub's uploaded digest/size matched the build outputs before publication.

| Evidence | Observed outcome | Practical limit |
|---|---|---|
| Repository Python checks | 52 tests, one platform-specific fixture skipped on local Windows | Includes asset provenance/hashes, release safety, pack transactions and client evidence rejection cases |
| JVM rules | 24 passed | Includes a 200-family catalog, bounds, independent deterministic potential, NPC X/God policy and existing awakening/kinetic rules |
| Minecraft GameTests | 40 passed locally and in hosted release job | Includes original 33 native regressions and shared operators, real damage reduction, temporary summon save rejection, expiry, NPC persistence/resource failure and cast budget |
| Rendered client | 116 steps, ten actual framebuffer captures; Epic Fight and WoM both loaded | Synthetic native KeyMapping/network input, not human physical-input acceptance |
| Licensed art gate | 23 source/derived records and actual packaged notices verified | FxUndertale MIT; Quaternius/Kenney CC0. Unverified/restricted donor art excluded |
| Studio integration regression | 12 managed-project tests passed using Studio 0.5.1 source | Disposable fixtures, no existing profile |
| Real released-byte delivery | Studio's actual source-archive/download/validation/sync and rollback code passed on Windows | Used live pinned GitHub sources and released addons; third-party bytes reused only from verified official development downloads |

The real Studio adapter exercise used activation source
`0ba8c2bf475149eeaf730d26b385ded1e306c552`, upgrading the previous published pack
from `2e726956be00a112b22988cf05277b8232709f39`. It verified addon identity/hash/size,
removed the old managed addon on upgrade, verified the installed pack, rolled back
to alpha.2 and verified it again. Synthetic world, controls, loader settings,
SAO/MineColonies neighbor files and launcher-account sentinels stayed byte-identical.
No existing user installation or Studio runtime folder was involved.

[Pack activation PR #8](https://github.com/anjo7778/Hunters-and-Gates/pull/8)
requires the published-pack startup/compatibility check and Windows delivery smoke
before merging. The latter exercises fresh official downloads, upgrade, rollback,
resync, missing-addon detection and repair using the shared delivery library.
The fixture resolves Windows short temp paths; the redirect guard remains strict.

## Performance evidence

The local cast-budget GameTest rejected 1,000 additional casts with 12 constructs
in 10.6358 ms. This measures allocation rejection, not an entire server tick or a
large battle. The hosted rendered smoke is capped at 30 FPS and records frame
interval samples, mean, p95, p99 and max across setup and reconnect; those intervals
include load/transition stalls. No claim of steady-state FPS, 200 simultaneous
families or low-end GPU performance is made.

## Remaining acceptance

Seventy additional catalog families, actual God-class evolution, native NPC
mana/guard parity, NPC training/rank mapping, family-specific advanced forms and
domains, human camera/audio/physical combat review and large-battle profiling
remain work in the [roadmap](ROADMAP.md). Kenney sprites are a licensed library,
not enabled particle providers. The separate NPC-growth/appearance branches are
not included in this release. This record does not label the entire long-term
power platform or every family complete.
