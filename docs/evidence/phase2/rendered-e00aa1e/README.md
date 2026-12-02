# Corrected Phase 2 rendered evidence — e00aa1e

The original synthetic controls, Appearance panel and render-budget captures
are accepted within their recorded scope. This is implementation commit
`e00aa1e2f8aa7c28ad411046caeaf0e93f2b2c8d`, tree
`5d9a2fbef1e1b1b8b8995d32e5e95bd7d8af5745`.

[Push run 46956167716](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46956167716),
client job `143731200949`, passed **2,733 checks and 8,495 rendered world frames**.
Original artifact `15648228361` is **60,360,902 bytes**, SHA-256
`bc56222210116289b77aeab7c8be0fb661662cdaefffdf69e09e70fd0d5ea48a`.
It contains **309 general and 39 Phase 2 framebuffer captures**, plus five
synthetic input PNGs that are not framebuffer evidence. Both independent
verifiers passed against the exact source after download.

The [compact checkpoint](checkpoint.json) retains source, archive, report,
verifier and capture hashes, actual binding excerpts, native rendering counters
and the subsequent assistant visual reviews. The eight PNGs here are
byte-identical originals; none was resized, sharpened, regenerated or retouched.
The full archive, logs, report and unrelated captures are not copied into Git.

## Accepted controls correction

All three original controls captures show sharp custom titles, action labels,
current/proposed bindings, overlap reasons and status text. The wide view fits
eight rows at logical 960 × 540, page 1 of 3. Compact logical 480 × 270 fits two
rows, with separate original captures of pages 1 and 2 of 9. Navigation and
footer controls do not clip or overlap the reviewed text.

The native receipt contains **94 bindings**, **17 reviewed proposals**, and
**23 affected mappings**. Sprint and ParCool Fast Run retain Left Ctrl/NONE in
all seven snapshots and every saved Apply/Undo/restoration map. The corrected
proposal changes **Enable ParCool from Ctrl+P to Ctrl+End** because its primary
P overlaps native Social Interactions; Undo restores Ctrl+P. It never proposes
moving either running binding. Other modifier conflicts remain checked.

Actual native Apply/Undo persistence, stale-preview rejection, later personal
Journal unbind preservation, duplicate-inventory recovery, native editor
navigation and complete original restoration passed. These are synthetic
native-widget/KeyMapping transitions in a disposable world, not physical input.

| Original capture | Evidence |
|---|---|
| [Wide controls](phase2_controls_wide.png) | Eight readable proposed changes; native editor and Appearance links |
| [Compact controls](phase2_controls_compact.png) | First two proposed changes and complete footer at GUI scale 2 |
| [Compact second page](phase2_controls_compact_page2.png) | Actual pagination to the next proposals at GUI scale 2 |
| [Appearance panel](phase2_appearance_panel.png) | Readable title, active-skin line, chest depth and status after the native background pass |

The `157e0c2` blurred controls captures and Fast Run relocation remain rejected
historical evidence. This corrected-source result establishes the fix.

## Accepted synthetic rendering behavior

The dense 1024 synthetic skin makes one native preparation and one bounded
connected-wall fallback while retaining the shaped body and textured clothing
surfaces. The next **30 observed torso frames** reuse that result without
another preparation or fallback. Turning contour and layers off yields
**five observed frames** with zero submitted outer-layer vertices. Restoring
the selected synthetic project yields **five recovery frames** with its
connected clothing edges and no additional fallback or failed preparation.

| Original capture | Evidence |
|---|---|
| [Bounded fallback](phase2_render_budget_fallback.png) | Actual native body/clothing retained when connected-wall budget is exceeded |
| [Cached fallback](phase2_render_budget_cached.png) | Same bounded rendering after 30 additional observed torso frames |
| [Hidden outer layers](phase2_render_budget_hidden_layers.png) | Contour-off exploration with imported outer layers disabled |
| [Recovered project](phase2_render_budget_recovered.png) | Restored synthetic project and ordinary connected clothing edges |

Same-frame native draw counters and original screenshot hashes passed the
strict verifier. Root and independent controls and appearance/render-budget
reviewers cleared these originals within the stated synthetic scope. This
does not establish the private Kuro model's native appearance or human playtest
approval of combat, camera feel or clothing in every possible pose.

## Other corrected-source gates

| Gate | Result and retained receipt |
|---|---|
| Local build and tests | 347 Java, 302 Python, client-test compilation, 440 full native and 288 optional-absence tests; [original local checkpoint](../local-e00aa1e/README.md) |
| Hosted PR build | 302 Python, 347 Java, 440 full native and 288 optional-absence tests; collector/package/upload succeeded; [build receipt](build-checkpoint.json) |
| Hosted exact-e00 build | 302 Python, 347 Java, 440 full native and 288 optional-absence tests; original job log, collector and package metadata corroborated; [exact-source build receipt](build-e00aa1e-checkpoint.json) |
| Rendered cities | 474 native city tests; 58 client checks, 839 world frames, five original captures and same-world save/rejoin; [city receipt](city-checkpoint.json) |
| Independent city-order seed 3 | Two fresh worlds, 98 matching full-height chunks, 196 explicit FULL requests, six captures, 467 checks and 5,366 frames; [strict verification receipt](city-order-seed3-checkpoint.json) |
| Independent city-order seed 23 | Two fresh worlds, 98 matching full-height chunks, 196 explicit FULL requests, six captures, 467 checks and 5,431 frames; [strict verification receipt](city-order-seed23-checkpoint.json) |
| City-disabled order control | Diagnostic completed: 98 compared chunks, **97 differing block hashes and counts**; **`city_audit_acceptance=false`**; [diagnostic receipt](city-disabled-diagnostic.json) |

The PR build and both independent seeds used actual merge checkout
`933baf9aaf2585b31d09913721c8cc9aa3c8bf1c`, independently confirmed to have the
same tree as `e00aa1e`. Their original report source identities are preserved;
they are not relabeled as the feature commit. The direct push build used
`e00aa1e` itself in job `143731200505`, run `46956167716`. Its original log
corroborates all four test totals and successful collection/packaging. The
addon artifacts were inspected through packaging logs and provider metadata;
no public release/JAR installation acceptance is inferred.

The rendered-city verifier independently checked the
fixed seed 9 world, frozen terrain, profile, geometry, all five saved block
hashes and road topology. It explicitly reports generation-order comparison
`not_run`. The two separate strict seed artifacts now establish opposite
regional discovery and explicit FULL request orders in two fresh normal
worlds per seed. Their complete build-height block registry-ID hashes/counts
match across 98 sampled chunks. This does not test every internal scheduler
ordering, mutable block-state properties, complete foundations/shorelines,
outside-rim smoothing or human transport/visual acceptance. The city-disabled
diagnostic remains separate and does not substitute for either strict seed.

## Remaining acceptance and release limits

By the independent verification receipts at **20:32:40 UTC** (seed 3) and
**20:33:25 UTC** (seed 23) on December 2, 2026, **all distinct automated
development gates had passing evidence**. PR run `46956181459` produced seed-3
job/artifact `143731216715` / `15650400567` and seed-23 job/artifact
`143731216539` / `15652020038`. Both exact-source strict verifications exited
0 and left every original artifact file unchanged. The earlier queued
observations are retained as history in the checkpoint. At the **20:44:26 UTC**
final check, the complete exact-source push workflow `46956167716` had succeeded:
all six required jobs were successful and publication was skipped for this
feature branch. The [final workflow snapshot](workflow-status.json) preserves
that result separately from duplicate PR jobs that were still pending.

The private Classic/Cinematic Kuro model still needs a display-capable private
native run using the [reviewed Windows procedure](../../../PHASE2_PRIVATE_WINDOWS_CHECK.md)
and exact original project checksum. Physical keyboard/mouse and subjective
camera/combat acceptance are also separate. Eye blinking remains optional under the user's acceptance and
is not a blocker. The active managed pack is still **0.5.0-alpha.5**; its
successful compatibility run `46956181451` does not certify publication or
activation of development **0.5.0-phase2-dev.2**. No source merge, release
publication, installed-pack acceptance or Test Studio activation is claimed.
