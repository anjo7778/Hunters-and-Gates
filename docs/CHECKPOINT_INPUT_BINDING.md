# Published checkpoint input binding

`tools/capture_infinite_evolution_checkpoint.py` binds one checkpoint execution
to its published source and actual compiled inputs. It is shared by the whole
checkpoint; feature-specific readers consume the relevant source subset and
their actual native outputs.

Run `capture` after the existing unit/compilation phase, including
`:classes :compileGameTestJava :processGameTestResources`, and before launching
`:runGameTestServer`. The requested source must equal actual Git HEAD. Any
tracked change, staged change or nonignored untracked input rejects the
published-source claim. Every tracked file is hashed, including inputs outside
the feature's immediate Java package. Empty tracked files remain legitimate.

The default native profile is exactly
`pack-no-cities-no-transport-society-no-tacz`. Class inputs come from:

- `addon/build/classes/java/main`
- `addon/build/classes/java/gameTest-pack-no-cities-no-transport-society-no-tacz`

Processed resources come from the original Gradle `main` and `gameTest`
resource directories. A guessed generic GameTest class directory is not
accepted. The primary mod, native Epic fixture and existing PvP fixture classes,
both mod metadata files and the required core/optional mixin resources must
exist. Linked inputs and oversized inventories are rejected.

The dedicated public transport job selects the second supported profile,
`pack-cities-transport-society-no-tacz`, with `--runtime-profile` on both
`capture` and `verify-unchanged`. It binds the original main output and the
actual `gameTest-pack-cities-transport-society-no-tacz` output. The original
transport service, calendar admission, public city terminal, native transport
fixture and original road fixture classes must all exist. Default-profile
classes cannot substitute for this compilation. The verifier's independently
requested profile must match the captured manifest; the manifest cannot
choose a different profile or arbitrary output directories.

The manifest contains source mode `published_commit`, exact HEAD, original
source hashes, all selected class hashes, and processed-resource hashes. It is
compatible with the independent Epic reader. Capture can append its exact
manifest SHA-256 to the GitHub step output file, allowing the later stages to
bind the unchanged manifest itself as well as the source and compiled inputs.

After the native JVM, `verify-unchanged` checks that same manifest hash and
commit, then inventories the same source, class and resource sets. Changed,
added or removed outputs fail the gate. Neither the initial manifest nor an
earlier receipt is overwritten; retries need separate output paths. Ignored
build output and `test-results` do not become untracked source inputs.

The tool captures inputs and detects drift. It does not claim that a native
case ran or passed. The existing checkpoint XML verifier must still require all
named cases, and `verify_epic_physical.py` must verify the default complete set
of five actual Epic journeys. The raw native proof directory, actual XML,
capture manifest, unchanged-input receipt and independent reader report must
be retained together. Original compiled classes and processed resources can be
uploaded once with the checkpoint for direct inspection.

The focused 28 controls use disposable local Git repositories and bounded
binary placeholders only to exercise source/output identity checks. They run
no Java or native server, do not mutate the main repository, and do not establish
a gameplay qualification claim. Six controls cover the optional transport
profile, required fixture presence, wrong-profile substitution and changed
compiled inputs. The dedicated transport job still requires both actual native
cases and independent decoding of their original ticket, route, wallet and
physical arrival files.

## Native mana and independent component outcomes

The default Society checkpoint now also requires the actual compiled native mana
fixture, payment verifier and single-match quote observer. Its exact four native
journeys run alongside the existing expansion cases, with both arithmetic and
percentage compatibility unit suites. The independent mana reader receives the
same frozen published-source manifest and verifies original owner/payment NBT,
native XML and unchanged compiled/resource inputs. All four untouched proof
files are uploaded with those inputs.

After successful input capture and unchanged-input verification, each component
reader runs even if an unrelated native case or another component reader failed.
The aggregate required-case check still requires every selected native case, and
any failure still fails the job. This preserves useful component results without
treating changed source, missing observations or a partially successful checkpoint
as complete acceptance. No reader runs under this rule when input verification
failed.

## Authored Ashglass suppression checkpoint

The default full-pack checkpoint additionally requires all three original
Ashglass native cases, the `SuppressionGatePolicyTest`, `SuppressionGateRuleTest`
and `SuppressionGateProfileTest` suites, and the 58 existing independent-reader
corruption controls. The three exact native method names are:

- `originalAshglassCombatAwardsXpAndRestoresFireAfterNativeReturn`
- `originalAshglassEscapeAndFileReopenKeepSuppressionUntilActualExit`
- `unadoptedForeignAndDelayedAshglassAdmissionCannotSpendOrCreateARecord`

The default compiled profile requires the actual suppression runtime, authored
profile, native-entry and Society-entry mixins, and native holder classes.
Processed-resource capture also requires the authored Ashglass dungeon JSON and
NBT structure, which are common main resources in both supported profiles.
This class/resource requirement does not claim transformed execution: the three
actual XML cases and original-file reader remain separate gates.

The original-file reader runs only after both published input capture and
verify-unchanged succeed, even when an unrelated native case or component reader
fails. It reads the original `world/suppression-gate-evidence` directory and
actual GameTest XML. It does not accept the artifact-upload outcome or aggregate
process exit as gameplay proof. Its report is
`test-results/infinite-evolution/suppression-gate.json`; the unchanged source,
compiled and resource manifests bind the reader's enclosing execution.

The original evidence path is
`addon/build/gametest-world/world/suppression-gate-evidence/`, including
`/world/`. The checkpoint upload retains all three cases' original snapshots
and reports there. This source-only CI addition does not itself establish a
native or hosted pass, a cold JVM restart, universal skill suppression, or
non-kill dungeon completion. Existing mana, Epic, artifact, logistics, scouting,
transport and other component requirements remain in place.

## Original reciprocal Fire sparring checkpoint

The default Society checkpoint additionally requires the two
`NativeSparringReceiptTest` and `NativeSparringLearningTest` suites (22 model
cases) and these three original native journeys:

- `originalReciprocalPaidFirePracticeImprovesLaterPaidArcaneLessonAndReopens`
- `pausedOriginalPracticeIsConsumedWithoutBankingOrTerminalReplay`
- `actuallyObservedReplacedOwnerCannotReviveButFreshNativeMatchCanLearn`

Capture requires the actual production evidence/receipt/codec classes, both
original hit/health observation mixins, the Society native holder and all four
test-only observer classes in the exact selected GameTest profile. It also
requires processed Society mixin metadata, the test-mod metadata and the
sparring test-mixin JSON. The test-mod registration is conditional on the
original `hunter_society` provider. The no-Society source set excludes the
Society holder and its four observer classes; no core or production registration
loads those test observers.

The 50 synthetic reader controls exercise payment, useful native HP writes,
original terminal identity and cycle, paused/replay boundaries, and the
subsequent original paid lesson arithmetic. They do not stand in for native
execution. The reader requires all three actual XML cases and their untouched
`addon/build/gametest-world/native-sparring-proof/` directories, including
original SavedData files. It receives the same frozen published-source manifest
and expected manifest hash, with all selected class and resource inputs. Its
report is `test-results/infinite-evolution/native-sparring.json`.

The readback step uses `always()` only when both input capture and subsequent
unchanged-input verification succeeded. An unrelated case failure does not
hide independently available sparring observations, but all prior failures
remain failures of the checkpoint. Missing sparring cases, changed inputs or
incomplete original observations never qualify. All raw proofs, reports,
compiled inputs and processed resources are retained by the existing upload.
This registration has no native or hosted success claim; it preserves the
separate original artifact, mana, Epic, suppression and other required gates.

The sparring reader always checks the exact pinned SLR and Society provider
hashes. As with the mana reader, a local diagnostic's optional
`all_local_native_jars` map additionally requires the entire original inventory
to remain unchanged. The shared published capture schema has no such map; that
absence is reported explicitly and does not waive either pinned owner check.

## Bounded native selection

The published `769e281` checkpoint never began its native cases: the expanded
literal selection exceeded the test-only diagnostic filter's 4,096-character
limit. The launcher returned without native XML, and every downstream reader
correctly refused the missing originals. That invocation is not native gameplay
evidence, even though its Gradle launch task reported success.

The workflow now factors common literal prefixes into ordinary regex groups.
Its 113 alternatives retain exactly the same matching language and required
case list while occupying 3,971 characters, including the three locally qualified sparring
cases whose published-source acceptance remains pending. The native size guard remains unchanged. Before adding further cases,
check the final expression against that limit; a successful launcher never
substitutes for the existing required XML and original-file gates.


## Prospective physiology source gate

The checkpoint also requires `HunterPhysiologyStateTest`,
`HunterPhysiologyLifeTest` and `HunterPhysiologyEncodingTest` (31 cases),
alongside the existing Life/Civil and retired-owner suites. Source capture
requires the six actual physiology state, codec, server, bridge, carrier and
profile-mixin classes in the production output. The processed Society mixin
metadata remains an existing required input.

These gates bind the independently adopted default-off source and its strict
original-biography encoding. The complete local unit gate passes 1,847 cases
in 339 suites. A separate fresh working-tree native run passes the exact
original XML case and all nine original-file phases, including 3,600 actual
ticks, original condition/injury composition, hostile HP damage and the
same-process file-owner reopen. Its 47 reader controls pass. Published-source
CI remains a distinct gate. The physiology native case has its own fresh-world task and hosted job;
it is not appended to the concurrent calendar checkpoint selection. Its
guarded generator is absent unless the dedicated property is enabled.


The `npc-physiology` job captures the same exact published source and compiled
profile, runs `runNpcPhysiologyGameTest` in `gametest-npc-physiology`, and requires
unchanged inputs before its independent original-file reader. Capture also
requires the actual physiology native holder class. The artifact retains the
complete disposable original world, nine phase snapshots, XML, reader report,
source manifest and compiled/resource inputs. Missing or failed native XML is
never replaced by successful model tests or artifact upload.

## Fire research source gate

The checkpoint requires `NpcResearchPolicyTest`, `NpcFireResearchTest` and
`FireResearchDefinitionTest` (22 focused cases). Capture requires the actual
research model, definition, optional-provider facade, original party witness,
native evidence and both Society mixin classes, plus the processed canonical
power catalogue. The independently default-off policy, paid experiment
authentication and new technique are source/model integrations until their
dedicated original-world gameplay reader passes. Adding their unit gates does
not add a native case to the 3,971-character checkpoint selection.
