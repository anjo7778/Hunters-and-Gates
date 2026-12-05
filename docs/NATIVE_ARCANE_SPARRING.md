# Paid Fire sparring and subsequent ARCANE learning

## Scope and original owners

This component is prospective and requires both existing `NPC_GROWTH` and
`NPC_TALENTS` settings at admission, an already adopted continued native Hunter
profile, and a genuine original `TRAINING` tournament bout. It does not create a
training event, admit an opponent, change a skill, or create an XP balance.

The first authored exercise is specifically the two existing Fire techniques
`fire_1` (Cinder Lance) and `fire_2` (Flame Front). Both use their original NPC
fatigue, global action delay, ability deadline, family ownership, target policy,
and effect owner. Lightning is not claimed: its ordinary mantle is a buff, and
the present typed-hit observation does not authenticate a later buffed weapon
hit as a second paid Lightning technique.

| Boundary | Existing owner | New observation or consumer |
| --- | --- | --- |
| Admission and time | `TournamentService.begin`, exact `TournamentState.Match`, real server game ticks | Capture the exact two original NPC profiles, physical bodies, cast sessions, rules and saved owner before any useful outcome |
| Payment | `NativeCastCommits.Receipt` from `NativeSocietyPowerBridge.performCast` | Require the same lease's positive `MANAGED_FATIGUE` commit, with canonical ability and current holder |
| Useful practice | Original `LivingEntity.actuallyHurt` health write inside typed `PowerTargets.hit` | Observe finite, positive, nonlethal HP loss against the exact opponent; score, a canceled Pre event, absorption alone and the tournament's direct knockout health assignment are insufficient |
| Completion | Original successful `TournamentState.resolve` | Require the exact already captured match, reciprocal participation, both distinct Fire techniques and at least 40 actual ticks; disqualification, cancellation and restart do not qualify |
| Persistence | `NativeDisciplineTalents` inside the existing `NativeEvolutionState` on the original `SocietyHunterProfile` | Store a bounded terminal source receipt and improve only ARCANE earned efficiency by one |
| Gameplay consumer | Original paid compatible academy lesson, `NativeLessonEvidence` and `NativeEvolutionState.awardLesson` | The later lesson uses the previous stored ARCANE efficiency for its one original award; sparring itself grants no XP, training counter, rank, family or ability |

Both contestants must contribute an actual paid Cinder Lance hit and an actual
paid Flame Front hit. Each recorded technique must remove at least one actual
health point. A repeated pulse or a second use of the same technique does not
replace the other technique. Participation is bound to the same two canonical
native identities throughout this one match. Neither merely entering the ring
nor winning a one-sided exchange creates learning.

The receipt is recorded at most once per original Society simulation cycle per
Hunter. That cadence limits repeated practice; it is not a second daily clock.
No old tournament result or cumulative combat counter is scanned to invent
prior learning. Policy changes observed during the bout permanently disable its
learning benefit, while an otherwise valid completed source remains consumed.
An observed profile/body/session replacement, invalid saved owner, changed
growth or training/raid/win counter, changed power holder or changed exercise definition retires
the observation. Restoring the earlier value cannot revive it. A fresh later
match can acquire a fresh observation.

## Persistence and numeric compatibility

Existing talent schema 1 stays byte-for-byte unchanged while the new receipt is
absent. Nested talent schema 2 is used only after a real observed completion;
the enclosing native growth schema and original XP curve are unchanged. Exact
field names and NBT types, source identity, chronological bounds, two fixed
techniques per actor and four distinct paid invocation identities are checked.
Unknown or malformed fields use the existing original-growth quarantine path.

The new source calls the existing `Aptitude.improve()` operation. It introduces
no talent category or new permanent ceiling. That existing owner stores
`earnedPermille` as a nonnegative `long` and preserves `Long.MAX_VALUE` rather
than overflowing or resetting. Its existing runtime projection is
`legacyPermille * (initialPermille + min(10_000_000, earnedPermille)) / 1000`,
clamped to the original supported 1–10,000 native learning-efficiency range.
An additional stored improvement need not change a projected rate that is
already at that boundary. This is a finite representation/consumer limit, not
evidence that every amount of continued learning has a distinct native output.

The terminal match and profile remain two existing saved owners. There is no
new multi-file transaction claim: a crash does not reconstruct an unfinished
fight or retrospectively replay its result. Ordinary tournament cleanup,
original prizes for other event kinds, native recovery, paid-cast costs and
the actual native save path remain their existing owners.

## Qualification plan

The model gate must cover strict schema-1 preservation, valid schema-2
round-trip, every source/type/chronology/identity boundary, duplicate and
same-cycle completion, paused consumption, exact previous-efficiency lesson
arithmetic, and the existing finite numeric envelope. Synthetic model controls
will be labeled separately from native gameplay.

The native gate must create and admit a real training event through the
original organizer/enrollment/start routes, use original registered native
profiles and physical actors, execute the two genuine paid Fire techniques
for both opponents through the original native bridge, and allow the real
tournament to resolve. A later paid ARCANE lesson must show the real tuition,
native fatigue, one training checkpoint and exact canonical fractional-XP
difference attributable to the previously earned efficiency. Initial history,
funds, family and compatible instructor are disclosed prerequisites; no
learning receipt or measured XP is seeded. After reciprocal participation and
the minimum real duration, a disclosed original `Entity.move` input may cross
the ring boundary into its existing clear safety aisle. The native collision
result must actually reach that supported endpoint. This bounded terminal
input makes no navigation or movement-learning claim. Medical release and
fatigue recovery remain ordinary original ticks; no recovery field is reset.

Diagnostic callbacks latch their first failure and report it through the
GameTest owner on the next real fixture tick. They do not throw assertions
across the native effect/payment callback or substitute a gameplay result.

The first three native journeys cover terminal replay, paused learning,
observed canonical profile replacement followed by restoration and cancellation,
and a fresh later admission. Strict source/model controls also require reciprocal
participation and each positive paid HP write; the zero-input native owner
probe cannot fabricate another useful hit.
Original SavedData must be written and reopened with the same IDs and receipt.
This is not a two-JVM claim unless a separate restart fixture proves it.

The independent reader will consume untouched native NBT, original tournament
JSON, profile/growth tags, actual native payment/resource/HP observations,
lesson owner snapshots, XML and the source/classes/resources manifest. It will
derive source UUIDs, schema fields, exact float HP loss and native fractional-XP
math itself. In-process identity assertions remain source-bound observations;
serialized UUID/value equality does not independently prove Java object
identity. No diagnostic expected scalar will be accepted as an owner input.

An observation-only test hook copies the actual successful
`TournamentState.resolve` return's event, match, original tick, current Society
cycle and original tournament JSON synchronously. It returns the unchanged
original boolean and runs before the source receipt is issued. The reader binds
the receipt to this terminal cycle and requires it to be at least the admitted
cycle; a real bout may cross an ordinary Society cycle. A later GameTest phase
sample is not substituted for this exact terminal owner observation.

The independent reader's initial package had 42 passing synthetic source/type/payment/HP/arithmetic/XML
controls, including a real-cycle-boundary model and coherent receipt forgeries
that disagree with the observed original terminal owner. Their passing result
is reader validation, separate from gameplay. Isolated compilation and 61 Java
model/compatibility cases have passed for the frozen first package; the later
read-only admission preflight also compiled separately. The integrated original
main, GameTest and client source sets then compiled, and all 61 selected Java
cases in six suites passed in the 49.02-second first gate. This includes the
terminal observation hook's actual integrated compilation.

The first actual three-case native run failed all three journeys during venue
construction, before any sparring proof directory or paid practice existed.
Its unchanged source manifest is `native-sparring-integrated-first-source.json`
(`64fbf0cb2914010cc800bcd9b09ec9fa633d70af47816271d78e19ea880521bb`).
The complete failed original world remains in
`native-sparring-integrated-first-native-world.tar.gz`
(`372ce3e37de44b90339ecea9fe14674ae6e076778bb1f0c2e611ce87c485f92b`),
with every archived file read back and hashed. The native task took 56.62 seconds;
this failure is not a sparring gameplay or original-file acceptance result.

The fixture had queried the remote capital's height before loading its chunk.
The pinned original `Level.getHeight` returns the minimum build height for an
unloaded chunk, so the original builder correctly refused its physical survey.
Untouched region data retains the exact cleared 27-by-27 preparation footprint
at the world minimum and the original four-layer flat terrain immediately
outside it. The separate fixture correction loads that one actual capital
chunk through original `getChunk`, then reads its real height and checks the
unchanged build margins before calling the existing arena constructor. Original
arena construction, loaded-site checks, floor/headroom and medical/spectator
surveys remain intact. An arena preparation exception also closes the already
created Life fixture before the outer cleanup registration exists. The failed
world is preserved; the corrected fixture was then used in a fresh native run.

The second integrated run compiled in 16.67 seconds with the same 61 selected
Java cases retained. Its 70.99-second native task executed all three journeys.
The earned-lesson journey passed (4.440 native seconds), and the observed-owner
replacement followed by a fresh match passed (5.798 seconds). The paused journey
failed (9.974 seconds) at the original 2,400-tick bout timeout. Its exact source
manifest is `native-sparring-integrated-second-source.json`
(`3e713c48d16537badbc00e23ad54908c649c9753cfcea272ccb4d6e90e9a22ab`);
the untouched world archive is `native-sparring-integrated-second-native-world.tar.gz`
(`0fa7055394e6c3ff5f45be8c9bd8afb729dfca4e0ba8135b795bbf531b06c972`).

That failed bout genuinely paid for both techniques, but each contestant's two
Cinder Lances was canceled by the original Fighter block. Each exact hit's
before/after native NBT shows the original defense counter becoming 24 and the
original 22-tick resistance effect, matching the pinned `HunterAIHelper.block`
and `tryDefensiveReaction` branches. No HP write occurred. Flame Front did
produce reciprocal actual HP loss. These blocked casts remain real paid failed
practice; neither a receipt nor learning is invented from their cost.

The holder's selected requests had run only on every fifth GameTest callback,
after that tick's original entities. All six successful paid invocations in the
failed bout came from the ordinary autonomous selection instead; the intervening
original Fighter skills consumed their normal fatigue and shared readiness.
The separate fixture correction requests the missing exercise at the same
canonical actor's actual `EntityTickEvent.Pre`, at most once per actor per real
game tick and at most 128 times in the whole fixture. It requests Flame Front
first, then the still-missing Cinder Lance. The original native bridge can
refuse every request, and the original AI remains active. The input does not
inspect or force a successful defense roll, change class or rank, clear fatigue
or deadlines, add an extra tick, or extend the original 2,400-tick bout timeout.
Every actual blocked hit remains unqualified. Callback failures are latched for
the next GameTest callback, and the scoped listener is removed on cleanup.
The existing independent invocation/receipt/HP snapshots retain the actual
outcomes; selecting a technique is not evidence that it was admitted or useful.

The first independent read exposed two reader assumptions. The actual unchanged
native growth curve has nine thresholds, E through EX, with values 80 through
20,480 and maximum award 100,000; X is its terminal human rank without a next
threshold. The reader now checks that exact original curve. The saved Society
owner also contains an unrelated Life-domain JSON byte array of approximately
1.58 MB. A local SavedData decoder preserves that array as raw bytes inside the
same bounded 16 MiB expanded document; it does not apply the generic numeric
array's one-million-element count to native JSON bytes or interpret that domain.
All integer/long-array, depth, duplicate-field, gzip and trailing-byte checks
remain in force. Fifty synthetic controls pass, including corrupt curve values,
unknown upper ranks, wrong NBT types, truncated/oversized byte arrays and
concatenated gzip inputs.

With those isolated reader corrections, the untouched completed EARNED and
OWNER proof NBT and their original Society/tournament files pass constituent
payment, HP-write, terminal, lesson and saved-owner checks. The diagnostic report
`native-sparring-second-correction/reader-second/unchanged-original-components.json`
(`00db06399579f0e6b06002bb8d47e08c4aaed4f7723eecd8973da80a3ef31e95`)
explicitly does not recheck runtime/source bindings or claim complete three-case
acceptance. The earlier reader rejection is retained. A fresh source-bound run
of all three journeys remains required.

Research, further disciplines, authored variants and breakthroughs remain
separate unfinished IE-03 work.

Both pinned original SLR and Society JAR hashes are checked on every readback.
When the local diagnostic manifest includes its complete native-JAR inventory,
the reader also rejects any addition, removal or changed file in that inventory.
The shared published checkpoint manifest records source, classes and processed
resources without that optional local inventory; its report uses a null
whole-JAR inventory count instead of claiming that broader check.
