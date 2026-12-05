# Rendered owner discipline inspection

This isolated client profile qualifies the existing owner-only talent card. It does not change the production growth, academy, permission, registration, wire or UI owners.

## Actual path

`runTalentClient` creates a fresh flat survival world through the native Create World screen and waits for normal native Society bootstrap. The genuine connected private-world owner enables ordinary NPC growth and discipline talents through the existing commands.

The disclosed prerequisite consists of two new original noncanonical Fighter records with levels 35 and 40, wallets 500 and 100, the same FRONTLINE specialty, and residence in an existing country. The original dossier initializer runs before the fixture sets its controls, and a second call must preserve the complete original record. Discipline 0 prevents autonomous mentor selection while the fixture waits for the **ordinary bounded post-tick bridge** to adopt the records. No growth continuation, talent, lesson receipt or XP award is inserted by the fixture.

The owner then invokes the existing instructor-career and compatible-mentor services and completes one real `LifeService.trainAtAcademy` transaction. Assertions retain the exact original pupil and teacher records, finite tuition transfer, both fatigue costs, one training checkpoint and the original paid lesson receipt. The one native XP award must use the prior effective rate; the earned improvement applies prospectively. The same-cycle replay is denied without changing either profile. The original mentorship owner ends the assignment after completion to prevent unrelated later lessons during UI capture.

The fixture saves the **actual integrated world's original Society and policy files**, waits for the native IO worker, and copies those exact files into evidence. It also retains unmodified `SocietyHunterProfile.save()` output for both actors. A new `DimensionDataStorage` using the original native factory reopens the copied save and checks identities, growth, wallets, fatigue and training. It never replaces the live canonical records with the reopened copies.

The client opens `SocietyClient`'s ordinary Hunters directory, enters the pupil name in the real search widget, clicks Filter, receives the authenticated network reply, and clicks the actual Open dossier button. It never constructs a response, card or detail screen. Read-only reflection observes the received row and the existing renderer's `lines`, `detailPage` and `visibleLines` fields. The fixture clicks More details and captures every page after four actual rendered frames, recording only the slice that the original renderer draws on that page.

The connected owner then disables `npc_talents` through the ordinary command, leaving NPC growth enabled. A new directory request supplies the paused card. It must display the same four stored rates and the explicit wording that they are currently not applied. Every screenshot comes from `RenderFrameEvent.Post` and `Screenshot.takeScreenshot` on the actual main render target. The integrated world then closes through its normal disconnect/save path.

## Independent evidence reader

`tools/verify_talent_client.py` binds the source, compiled classes and original provider hashes. It independently decodes the original NBT, finds each unique native actor in the full Society file, and matches it to the unmodified profile snapshots. It reconstructs the authored identity-only initial rates, validates the original lesson identity and exact finite payment/fatigue/training settlement, and recomputes the single XP award from the prior rate. It separately checks the current policy and unchanged stored rates after pause.

For the renderer, the reader requires complete consecutive page coverage, actual visible-line ranges, distinct sufficiently separated render frames, the exact four effective rates and frozen-base text, and the correct active or paused wording. It hashes and opens each PNG, validates dimensions and GUI scale, and checks for the original text color inside every reported visible line's bounded renderer region. Pixel checks are not OCR and do not claim a human visual review; the exact visible text comes from the actual original renderer observed in the source-bound client process.

The Python tests contain explicitly synthetic reader controls. They reject missing pages, hidden-line substitutions, stale identities, replayed frames, active wording on paused cards, changed rates, invented tuition/fatigue/XP, foreign receipt identities, blank text regions and changed screenshots. Passing those controls alone is not native or rendered acceptance.

## Execution and status

Use only the pinned full Society profile, without candidates, cities or transport:

```sh
python -m unittest discover -s tests -p test_talent_client_evidence.py -v
cd addon
./gradlew --no-daemon --max-workers=2 -PfullPackRuntime=true :runTalentClient
cd ..
python tools/verify_talent_client.py --source "$EXACT_SOURCE"
```

The preparer refuses an existing `addon/build/talent-client-world` and retains exact first-launch accessibility/tutorial settings, original pinned overrides, source/class hashes and provider hashes. Preserve earlier evidence before another run. The four changed client classes passed an isolated compile against the current native dependencies. After integration, the real pinned full-profile `:compileClientTestJava` task passed in 24 seconds and all 28 independent reader controls passed. The 3,832-file source snapshot remained unchanged throughout these checks. Hosted CI supplies the real virtual display and software OpenGL.

The corresponding native owner/privacy and wire cases are `NativeSocietyDisciplineTalentGameTests.ownerInspectionReadsOnlyAdoptedTalentRatesAndPreservesPublicRegistration` and `SocietyWireGameTests.ownerDisciplineInspectionRoundTripsBoundedTypedRates`. Both were included in the parent's successful 68-case native run (original XML SHA-256 `b400428b9b3dd082dae8cd7b39e1c4010c4cd49b679f9c059bfa9aac4afd8898`).

### Passed connected rendered run

Exact source `83283874bbaf7fe4a3bdb70953f951801f6fd81e` passed the actual client and independent verifier in [run 47471161067](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47471161067), job `145519785660`. The original artifact `15912337001` has SHA-256 `a3f4b16800ad6acdd84e7aa669b2f2a4c33108d31265e7a5b9ac09dbe47df946`.

The measured lesson transferred 45 gold, charged 8/2 fatigue and produced exactly one training checkpoint. Its 48 raw XP at the prior 1.144 rate became 54 XP with 912/1000 carried. The subsequent rendered rates were Physical 1.145, Weapon / technique 1.134, Arcane 0.934 and Healing 0.903, including the frozen 1.050 base. Pausing preserved these stored rates and all measured native balances while showing that the rates were currently not applied.

All six original 960×540 screenshots were retained and separately inspected by the assistant. Both active and paused states cover three consecutive pages, with 9/9/1 visible lines. The rates, frozen base and policy wording are legible; no clipped or overlapping text was observed. The original programmatic verifier receipt remains unchanged and still says `human_visual_acceptance: not_claimed`; this assistant image inspection is recorded separately. [The source-specific report](RUNTIME_VERIFICATION_8328387.md) records the original file and receipt hashes.

This bounded rendered owner-card gate is complete. Additional talent producers, research, sparring and breakthroughs remain separate IE-03 work.
