# Rendered 157e0c2 evidence — controls rejected

**The exact-source automated client passed. Its controls presentation and one
binding recommendation were rejected during review.** The seven original
captures here preserve that distinction; they are not evidence of a later fix.

## Source and original artifact

| Item | Identity |
|---|---|
| Implementation | `157e0c2c566b0ee88dc69f3dda47adcf1ecad189` |
| Git tree | `d463dea528490c71141900ca2d1d5970485f6f6e` |
| Push run | [46948313681](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46948313681) |
| Successful rendered job | [143702541932](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46948313681/job/143702541932) |
| Original artifact | [15643198402](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46948313681/artifacts/15643198402) |
| ZIP bytes | 60,042,398 |
| ZIP SHA-256 | `337477c0fc76134e0749b61e6de6dde36122fe2471aef5522c4f9341f2fefd0c` |
| Original `result.json` SHA-256 | `7d600760a66ed6592ef4e8d5200e0f5d07fceb24f5efa1d60d5fd3e65bf41d37` |

The complete original artifact passed both independent verifiers from this
exact implementation, with the exact expected source SHA. It records **2,729
checks, 7,588 rendered world frames, 309 general framebuffer captures and 38
Phase 2 framebuffer captures**. Five additional PNGs are synthetic fixtures,
so the artifact contains 352 PNG files and 355 files overall.

The [machine-readable checkpoint](checkpoint.json) records the source,
archive, report and verifier hashes, native audit rows and full SHA-256 for
each retained image. All seven PNGs are unmodified byte-for-byte copies whose
hashes match their original report entries. No image was cropped, resized,
retouched or regenerated.

## Controls: rejected

| Original capture | Recorded layout |
|---|---|
| [Wide controls](phase2_controls_wide.png) | GUI scale 1; 960×540 GUI; 8 rows; page 1 of 3 |
| [Compact controls](phase2_controls_compact.png) | GUI scale 2; 480×270 GUI; 2 rows; page 1 of 9 |
| [Compact second page](phase2_controls_compact_page2.png) | GUI scale 2; 480×270 GUI; 2 rows; page 2 of 9 |

The custom title, explanations and proposal descriptions are blurred while
native widget labels stay crisp. The images therefore fail readability review
despite passing the older layout, hash and native interaction assertions.
Rendering order/flush and the double-blur defect are being corrected.

The receipt also contains the exact rejected proposal: **Fast Run, left
Control → End**, with reason “Shares input with Enable Parcool”. Native Sprint
also uses left Control, and Enable Parcool is Ctrl+P. The deliberate shared
Sprint/FastRun carrier must be preserved. The correction must review Enable
Parcool's primary-key overlap with Social Interactions on P while keeping
unrelated native modifier conflicts detectable.

The original test observed 94 registered bindings and 17 proposed changes.
Native Apply/Undo, file persistence, personal-edit preservation, stale-preview
rejection, navigation and restoration passed. These structural results do not
override either rejection. **New exact-source native evidence and readable
wide/compact/paginated captures are required. Never accept these old controls
captures as proof of the fixes.**

## Render budget: cleared for these synthetic cases

| Original capture | Native result supported by the receipt |
|---|---|
| [Bounded fallback](phase2_render_budget_fallback.png) | Shaped body and outer clothing continue; connected walls omitted; one preparation and one fallback |
| [Cached fallback](phase2_render_budget_cached.png) | 30 further rendered torso frames; no repeated preparation or fallback |
| [Hidden layers](phase2_render_budget_hidden_layers.png) | 5 contour-off/layers-hidden frames; base draws continue and outer vertices remain zero |
| [Recovered selection](phase2_render_budget_recovered.png) | 5 recovery frames; original synthetic project and connected clothing edges return |

All four original image hashes and native draw/caching assertions passed.
Assistant inspection cleared the visible fallback, hidden-layer and recovery
states within this synthetic fixture. No private Kuro artwork was rendered,
and no human playtest, physical-input or subjective camera/combat acceptance
is claimed. Controls corrections still need their own combined-source run.

## Retention and re-verification

Only these seven selected captures and the compact receipt are retained in
Git. The complete 60 MB ZIP, full report and raw logs are not copied here.
This reduced subset cannot rerun the complete client verifiers. For a full
recheck, retrieve the original artifact while available, verify its recorded
ZIP digest, and use the verifiers from exact source `157e0c2` with that exact
expected source. Do not attribute later verifier requirements or post-fix
outcomes to this historical run.

Current-source city completion, private-profile rendering, human feel,
publication and Test Studio activation remain separate gates. Continue from
the [Phase 2 handoff](../../../PHASE2_NEXT_CHAT_HANDOFF.md).
