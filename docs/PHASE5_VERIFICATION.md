# Phase 5 verification

**0.5.0-alpha.5 is published, independently verified and selected by the pack
definition.** [Source PR #46](https://github.com/anjo7778/Hunters-and-Gates/pull/46)
merged the verified tournament, city and Monster Society integration. Its
[release workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46819386983)
passed all six prerequisite jobs and publication. The public JAR was downloaded
and independently checked against the recorded size and SHA-256 below.
[Activation PR #50](https://github.com/anjo7778/Hunters-and-Gates/pull/50) records
the selected pin; its required delivery checks must pass before merge.

## Source and gate acceptance

| Identity | Verified value |
| --- | --- |
| Reviewed candidate | [`2281b764cdd2798c8d3dc84de77c1b27dc648867`](https://github.com/anjo7778/Hunters-and-Gates/commit/2281b764cdd2798c8d3dc84de77c1b27dc648867) |
| Merged release source | [`e5af6e83639a168f9cc7299a0aeb35e7fe5e845d`](https://github.com/anjo7778/Hunters-and-Gates/commit/e5af6e83639a168f9cc7299a0aeb35e7fe5e845d) |
| Candidate/release tree | `ee564a7654bd63ab2bfe09fdf94d4898c2318265` — exact tree equality verified. |
| Durable local client8 capture source | `eabcbbdf81de5f33e2d95524a1d6d78cbd6429b8` — same tree, retained under its actual local identity. |
| Exact-head source workflow | [46817863029](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46817863029) — all jobs passed. |
| Source PR workflow | [46817869670](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46817869670) — all jobs passed. |
| Release workflow | [46819386983](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46819386983) — all six prerequisite jobs and publisher passed at the release source. |
| Existing-pin compatibility | [46817869615](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46817869615) — passed with alpha.4 selected; alpha.5 delivery requires its separate activation check. |

| Verification | Result |
| --- | --- |
| Production, unit, GameTest and client-test compilation | Passed. |
| Java tests | **309 passed** locally; exact-head hosted core count matched. |
| Full native GameTests | **433 passed** locally; exact-head hosted core count matched. |
| Optional Hunter Society absent | **281 passed** locally; exact-head hosted core count matched. |
| Python tests | **249 passed** locally; exact-head hosted core count matched. |
| Required method collector / licensed assets | **76/76 required methods; 38/38 asset records passed**. |
| City-native GameTests | **467 passed locally**; hosted city-native gate passed. |
| Complete ordinary rendered client and strict verifier | **2,462 checks, 309 original captures and real save/rejoin passed**; exact-head hosted client counts matched. |
| City native/rendered save/rejoin | Passed in the exact-head and PR workflows with the optional Lost Cities runtime. |
| Independent city generation order | Both **seed 3 and seed 23 passed** in the exact-head and PR workflows. |
| City-disabled order control | Passed; retained as a diagnostic control alongside both city-enabled audits. |

The native tournament tests observe real native AI damage against the drawn
opponent and exercise nonlethal knockout, a living loser, no assault/death
rewards, surrender, ring-out, limiter release, live equipment checks, bystander
protection, medical reservation, restart cancellation and conserved refunds.
Additional coverage preserves God-ranked player assessment and rejects invalid
unassessed ranks. Actual native Fighter sword/shield passives qualify only with
the reviewed class, equipment and bounded effect shape. The
[acceptance matrix](PHASE5_TOURNAMENTS.md#acceptance-matrix) names these tests.

## Rendered observations

Client8 used the actual Hunter Tablet, native widgets and authenticated packets
to build a physical arena, create an E-ceiling event, enter and withdraw. The
server then issued and cleared a temporary lease through the real client
payload. The observed native APIs and HUD cache were:

| Value | Before lease | During E lease | After lease |
| --- | ---: | ---: | ---: |
| Native maximum mana | 11,000 | 1,000 | 11,000 |
| Native HUD cached maximum mana | 11,000 | 1,000 | 11,000 |
| Native effective intelligence | 100 | 5 | 100 |
| Fixture movement attribute | 0.6 | 0.12 | 0.6 |
| Current, already-spent mana | 275 | 275 | 275 |

The restored movement value is `0.6000000014901161`. Entry and withdrawal
preserved native and civic **S rank**, the **10,000-gold wallet**, and the
participant's existing country **5**, matching the venue's country. The limiter
changed effective power without changing identity, citizenship or progression.

The fixture temporarily paused its saved native regeneration deadline for the
isolated mana comparison, then restored it. Separate reconnect preparation
refilled resources **after** this proof; the unchanged 275-mana claim applies to
lease application and clearing. Real save/rejoin and the integrated Monster
Society gallery remained in the full run, including eight species, survivor
identity, retained injury, native escape and the public Association response.

Four **unaltered 960 × 540 PNG originals** from that local run are retained:

| Original | What it records |
| --- | --- |
| [Physical arena](evidence/phase5/tournament_arena.png) | The actual packet-built ring, galleries and recovery area after client geometry synchronization. |
| [Hunter Tablet navigation](evidence/phase5/society_tournaments_tablet.png) | Access to the authoritative tournament page from the real tablet app. |
| [Compact tournament view](evidence/phase5/society_tournaments.png) | The entered event, division information and available actions. |
| [Wide tournament view](evidence/phase5/society_tournaments_wide.png) | The same page at the desktop layout scale. |

The [capture checkpoint](evidence/phase5/capture-checkpoint.json) records their
individual SHA-256 values, exact local source/tree, strict-verifier result and
measured tournament/Monster Society observations. The complete local report's
SHA-256 is `50dc27351240fdf0516fee700a643173401a50a8e34cf09f2174012a5ded566b`.
The linked hosted workflows retain their own full reports and original-image
artifacts. The local capture identity is not rewritten as a hosted commit.

The rendered flow proves arena construction, UI actions and client limiter
behavior. Physical bracket outcomes are established separately by native tests.
Sponsorship tests seed recorded results as fixture setup, then exercise actual
wallet and gate-based payout paths; those seeded records are not fight evidence.

## Published artifact identity

The release branch passed its own core, ordinary-client and all city gates
before publication. The following values identify the verified public download.
The [release procedure](RELEASING.md) forbids replacing the bytes of an existing
published version.

| Field | Value |
| --- | --- |
| Version / release branch | `0.5.0-alpha.5` / `release/huntersgates-v0.5.0-alpha.5` |
| Release source | `e5af6e83639a168f9cc7299a0aeb35e7fe5e845d` |
| Release workflow | [46819386983](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46819386983) — passed, including publication. |
| Tag | `huntersgates-v0.5.0-alpha.5` |
| Published release | [Alpha.5 prerelease](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.5.0-alpha.5); release ID `465874781` |
| Addon asset | [huntersgates-0.5.0-alpha.5.jar](https://github.com/anjo7778/Hunters-and-Gates/releases/download/huntersgates-v0.5.0-alpha.5/huntersgates-0.5.0-alpha.5.jar); asset ID `820840147` |
| Published JAR SHA-256 | `922dac72af6c16052c4a89a270d743e6b9c4168fb019317d1550f3ae3768d419` |
| Published JAR size | **2,676,633 bytes** |
| Checksum asset | [SHA256SUMS](https://github.com/anjo7778/Hunters-and-Gates/releases/download/huntersgates-v0.5.0-alpha.5/SHA256SUMS); asset ID `820840188` |

The public JAR's independently measured size and digest match the release and
the selected `pack.lock.json` pin. The release contains the JAR and checksum;
the source workflows and durable captures retain the separate test evidence.

## Pack activation receipt

The manifest and lock select the published **0.5.0-alpha.5** artifact.
[PR #50](https://github.com/anjo7778/Hunters-and-Gates/pull/50) is the activation
review and receipt. Published-pack compatibility and Windows delivery are
required before merge; the linked live checks record their actual outcomes.
Source/release passes do not substitute for those delivery checks.

| Activation evidence | Status |
| --- | --- |
| Selected pack definition and review | [Activation PR #50](https://github.com/anjo7778/Hunters-and-Gates/pull/50) |
| Compatibility using the published alpha.5 JAR | Required before merge; [PR #50 checks](https://github.com/anjo7778/Hunters-and-Gates/pull/50/checks). |
| Windows install/update/rollback/resync/repair | Required before merge; [PR #50 checks](https://github.com/anjo7778/Hunters-and-Gates/pull/50/checks). |

Activation is accepted when PR #50 is merged with its required checks passing.
Studio can then synchronize the selected definition from `main`.
That receipt does not establish installation on a particular user's computer.
Historical [Phase 3 evidence](PHASE3_VERIFICATION.md) remains separate;
[WORK_CONTINUATION.md](../WORK_CONTINUATION.md) provides the completed release handoff.
