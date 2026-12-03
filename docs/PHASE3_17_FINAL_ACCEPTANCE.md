# Phase 3.17 final acceptance candidate

Status: **assembled; exact-source acceptance required; not published**.

The current managed pack remains the previous release. This branch retains accepted main b0b7cced6e407ecad6a3328b5ddba0fcda18ccd5 and prior Phase 3.17 integration work. It does not supersede unrelated development lanes. See [assembled checkpoint](PHASE3_17_ASSEMBLED_CHECKPOINT.md) for provenance and scope boundaries.

| Requirement | Last observed evidence (predecessor sources) |
| --- | --- |
| Core chronology, public/private records, legacy, regional eras and causal stories | Independent rules passed; native full and optional-absence suites passed |
| Connected-client history/phone and save/rejoin | 2821 checks, 321 screenshots, strict history verifier passed on PR #134 checkout |
| Public civilian treatment | [47003248789](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47003248789) passed native focused fixture |
| Public rescue | [47005081335](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47005081335) passed native focused fixture; controlled relocation only |
| Public reconstruction | [47005621162](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47005621162) passed native focused fixture |
| Generated-city autonomous reconstruction | [47018456774](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47018456774) passed, 52/52 blocks, 73 checks, 5 frames, causal save/reopen |
| Generated-city evacuation and park memorial | Corrected loaded-observer diagnostic [47018817650](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47018817650) pending |
| Full transport journeys | Latest PR #134 failed native passenger-flight boarding; native air-dispatch correction staged with separate regression pending |
| Dependency compatibility | [47008157491](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47008157491) passed 378 regressions and published-pack dedicated-server boot/tick/save/shutdown |
| Inactive combined pack template | [47008934910](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47008934910) passed; not an installed combined binary |
| Actual starting-era world founding | Await Phase 3.16 acceptance; original-world experimental guard remains enabled |

## Completion policy

The feature/phase317-final-acceptance branch executes ordinary powers jobs, history-rule job, and both generated-history rendered jobs together. Require all mandatory exact-source checks to succeed; a skipped publisher on this feature branch is expected and no publication is attempted. Preserve all original acceptance predicates, runtime ownership and timeouts. A focused pass or synthetic report cannot replace native rendered acceptance. In particular, the city fire scenario does not prove a continuously rendered physical evacuation route, naturally occurring ignition, or individual native Hunter death-to-memorial acceptance. A real starting-era world and outstanding broader native integration cannot be assumed ready from archive metadata. Reconcile newer accepted main and dependency changes before merge, then apply the existing new-version publication and separate actual packaged-pack compatibility/Windows delivery/activation gates. Do not fill an addon hash or size before published bytes exist.
