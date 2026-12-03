# Story, eras, temples and voice production

This is the working plan accepted when the user asked us to handle the story,
era progression, Double Dungeon and voice-over expansion. Development starts
from main `d720e76bd64d4cbbfe2e4fda9c7fdd85fd1d8cee` on the isolated
`feature/story-era-voice` branch. The development version is
`0.6.0-story-dev.1`; it is not a new managed release.

## What this branch implements

The first integrated chapter is a private story journal, opened from
**Hunter Tablet > Story** or `/hunterstory`. The journal supports explicit
start, pause/resume, an optional investigation lead, deferral/reopening,
cautious/bold narrative approaches, readable dialogue and a record of observed
milestones. These choices change the journal and its dialogue, not native power,
rank, money, reputation or encounter outcomes.

The server reads the existing initial Cartenon route and the later return trial.
It remembers only a permitted gate the player actually sees nearby. Its saved
location is labelled last seen when the gate is no longer visible. Native
System ownership, native selection decline and return-trial completion remain
separate facts. Existing System users can start the journal without receiving
invented past raid victories. Unsupported save versions remain untouched.

The voice presentation supports optional resource-pack recordings, complete
text fallback, private playback, bounded queues, cancellation and persistent
client audio preferences. It supplies stable NPC voice-assignment and cache-key
contracts. The assignment ledger is not yet connected to native NPC save data;
current journal dialogue uses explicit voice-role profiles. Dynamic speech is
not implemented. No new spoken recordings or voice models are bundled.

The seven-arc catalogue and four starting-era introductions are authored in
`CampaignCatalog`. The later five arcs are specifications awaiting their real
gameplay integrations. A catalogue entry is not a playable boss, cinematic,
branching quest chain or world-development system.

## Starting eras and world history

Keep the existing shared history owner and its four saved identifiers:

| Starting era | Story tone | World requirements |
|---|---|---|
| First Awakening | Confusion, first expeditions, the first practical discoveries | Ordinary modern cities, government, transport and civilian services remain. Hunter-specific institutions develop through actual events. |
| Developing | Early guild formation, emerging standards, competition over discoveries | Organizations and facilities match the saved society's development. |
| Established | A recognized profession with unanswered mysteries | Existing guilds, academies, markets and public rankings supply context. |
| Veteran | An old Hunter world with surviving consequences and unfamiliar threats | Pre-world history is distinguishable from the player's live achievements. |

The journal reads `NativeChronicleRuntime.configured(server)` and
`WorldChronicle.initialEra()` when the separate history implementation is
present. The starting era is bound to a player's journal once it is confirmed.
Main does not yet contain that history integration; absent it, the journal uses
a neutral introduction and says that the starting era is not recorded.
There is no second era setting or silent Established fallback.

Regional current eras, society maturity, institutions, NPC ambitions and
political outcomes remain owned by the history/society systems. This branch
does not advance regions on a timer or freeze their simulation while the
journal is paused. First Awakening is not a medieval reset. Starting late
does not grant the player past clears, System access, equipment or wealth.

Calamity, Transcendence and Divine are proposed story/crisis stages. They are
not new values inserted into the existing saved-era enum, and they are not
automatic global outcomes for every region.

## The two temple routes

### Initial System selection

The initial encounter is owned by SLR's `CartenonTempleManager`, not the
dungeon expansion's later Architect return. The native game already has a
scripted introduction and a normal progression route. An active native
introduction takes precedence over the journal's ordinary-expedition advice.

On the normal route, eligible native D/C/B/A/S/snow dungeon boss completions
feed the native Cartenon progression record. Newly initialized native progress
uses a saved target of one to three distinct qualifying dungeon tags. Tags can
identify individual runs; this is not a requirement to clear different ranks
or different dungeon types. The public API does not expose its saved counter,
so this journal does not invent a progress bar or promise every expansion
dungeon contributes.

The native owner offers and creates the player's gate. The journal can discover
it within 32 blocks when it is loaded, visible, permitted to that player, and
matches the initial offer instance. The player enters the real gate and makes
the real temple choice. Only the original game may enable the Player System.
Nothing here requires waiting for the next world era or reaching the later
return-trial level. Sans or another awakened family remains independently owned.

### Later return trial

SLR Dungeons owns the later Statue/Architect trial, its Commandments Tablet,
arena, occupancy, camera, voices, music and native completion. Its usual
requirement is native level 60, read from its configured rule rather than
duplicated as a new journal requirement. Its SystemAuthority reward is not
the initial SLR Player flag and does not automatically confer the wider
family Authority or God qualification.

An entry observation requires the correct admitted occupant to be physically
inside the recorded hall. Waiting for arena construction is not recorded as
entering the temple.

### Deferral, death, absence and genuinely lost encounters

| Situation | Handling |
|---|---|
| Player selects Later in the journal | Reversible investigation deferral. Revisit restores the lead. |
| Player leaves the area or its chunk unloads | Keep the observed location as last seen. Do not cancel or recreate the native offer. |
| Player disconnects or dies | The private journal and landmark serialize through native attachments; copy-on-death is configured. Actual death/rejoin gameplay still needs client acceptance. |
| Player already has the System when starting this journal | Reconcile the current native state without claiming a witnessed temple victory. |
| Player declines the actual native System choice | Record the native terminal decline. A journal button does not reverse it. |
| Gate is genuinely lost or native offer is inconsistent | A reviewed recovery adapter is still required. Current native public APIs do not safely restore every ordinary-route offer. |

The earlier proposal of a guaranteed fallback route remains an unmet gameplay
requirement. Completing it must retain the original audience, instance,
eligibility and resolved status, prove the gate is truly lost, and avoid
repeating rewards. It must not respond to an unloaded chunk by spawning a
duplicate gate, or use private prologue recovery methods as unrestricted grants.

## Campaign content and dependencies

| Arc | Authored direction | Completion work |
|---|---|---|
| The First Gates | Introductions shaped by the starting era, awakening and preparation | Actual fresh-world era integration and full introductory playthrough. |
| The Architect | Initial Cartenon lead, System choice, later return and questions about its creator | Earned native encounter playthrough, lost-offer recovery, expanded original scenes and follow-up branches. |
| Abnormal Gates | Missing teams, Red Gates, intelligent monsters and investigation decisions | Native missing-team evidence, real rescue/exploration objectives and consequences. |
| The Forgotten Realms | Old civilizations, ruins, artifacts and competing interpretations | Physical realms/locations, licensed assets, encounters, discoveries and persistence. |
| National Catastrophes | Coordinated raids, evacuation, rebuilding and public memory | Integration with actual incidents, transport, aid and reconstruction; no fictional destruction receipts. |
| The Dimensional War | Ancient factions, the origins of Gates and conflicting agendas | Original factions, encounters, commitments, multiple resolutions and saved aftermath. |
| Beyond Divinity | Earned transcendence and conflicts beyond conventional ranks | Existing Authority/God qualification owner, real trials, balance and continuing world consequences. |

Original characters should come from the world's persistent roster and retain
their identities, relationships and voice profiles. A role such as expedition
leader is bound to a real actor before staging a scene. Text must not claim
that a randomly named NPC fought, died, betrayed someone or founded an
organization unless a corresponding event exists.

Use exploration, combat, survival and meaningful choices as the default quest
activities. Do not add long mandatory puzzle chains. Existing native temple
mechanics remain under their original encounter owner.

## Dialogue, cinematics, voices and music

Story actions are evaluated on the server. A client can request a current
journal choice, but it cannot submit a completion flag, System grant or reward.
Requests use the authenticated player and current journal revision. New native
evidence is reconciled before a choice is accepted. A new observation cannot
make an unavailable choice falsely report success.

Dialogue is read at the player's pace, can be revisited, and never advances
native progression merely because a line played or a menu closed. Subtitles
work without a recording. Explicit playback uses stable optional event IDs:

`huntersgates:story.<sceneId>.<lineId>`

For example, the actual `first_awakening_intro` scene uses its generated stable
line identifiers from `CampaignCatalog`. Resource packs define matching
`sounds.json` entries and corresponding OGG files; an absent entry falls back
to the displayed text. Plain catalogue voice roles map to namespaced profiles,
including `huntersgates:narrator` and `huntersgates:system`.

Optional recordings currently share the line's text-derived playback window,
normally 6–40 seconds. Clips longer than that window can be cut short. The
production voice pass must check each recording against that timing; explicit
recording-duration metadata is not read by this implementation.

The first cast covers the journal narrator, System, expedition leader,
Association speaker and Architect role. Distinct profile IDs are not a claim
that five finished recordings, or forty to sixty unique voices, already exist.
Existing dependency voice clips stay in that dependency and are not replayed
automatically by the journal.

Production sequence:

1. Finish and playtest scene text, choices and interruption rules.
2. Select authorized original recordings or appropriately licensed synthesis
   models for the chosen cast; keep provenance with delivered assets.
3. Package prerecorded clips and test missing clips, muting, private routing,
   volume persistence, interruption and save/rejoin in Minecraft.
4. Add optional local dynamic speech with a real audio conversion/stream path,
   bounded asynchronous jobs, stable NPC assignments and a disk cache.
5. Connect speech activity to compatible face rigs and authored cinematic
   animation; verify the actual player/NPC model rather than assuming PNG
   skins support phoneme lip movement.

There is no paid service or cloud request required at runtime. Piper is a
candidate adapter, not an installed feature; its maintained engine and each
selected voice model need separate review. Details and primary links are in
[STORY_VOICE_PIPELINE.md](STORY_VOICE_PIPELINE.md).

Native dungeon camera and music playback keep control during their encounters.
The new journal does not claim a general camera director, soundtrack composer
or facial-animation engine. The later cinematic layer needs skippable scenes,
restored camera/input state on every exit, combat interruption, death and
disconnect handling, and tested coexistence with Epic Fight and the current
camera/appearance integrations.

## Remaining feature coverage

| Feature from the accepted proposal | Present in this branch | Remaining |
|---|---|---|
| Authored story arcs | Seven-arc catalogue, early/return journal dialogue | Later physical quests and outcomes |
| Era-aware story | Four introductions and read-only history bridge | Combined actual starting-era worlds |
| Double Dungeon access | Native route guidance, visible permitted gate discovery, saved landmark | Full earned playthrough and genuinely lost-offer recovery |
| Dialogue and choices | Readable scenes and private narrative approaches | NPC conversations, real relationship/faction consequences |
| Cinematics | Existing native temple cinematics respected | Original camera/animation sequences |
| Secret quests and foreshadowing | Authored direction in campaign catalogue | Real triggers, clues and discoveries |
| NPC personal arcs | Role/identity rules | Persistent actor binding, friendship/rivalry/betrayal outcomes |
| Multiple endings | Design depends on actual resolved conflicts | Implemented endings and saved aftermath |
| Story replay | Revisit current journal dialogue; journal records milestones | Archived cinematic replay without rewards |
| Voice-over | Optional resource-pack playback and text fallback | Original recordings and dynamic NPC adapter |
| Facial animation | Compatibility requirement recorded | Supported rigs and tested mouth/face animation |
| Adaptive soundtrack | Existing native ownership preserved | Original licensed music and scene transitions |
| Environmental storytelling | Real-history evidence rules | Native memorials, ruins, physical clues and art |
| Post-story progression | Native progression remains independent | Later arcs and continuing consequences |

## Verification and release boundary

The consolidated verification receipt is
[evidence/story-era-voice/verification.json](evidence/story-era-voice/verification.json).
It records the exact source identities and the checks actually run. Component
receipts under `evidence/story-campaign` are earlier source-specific evidence,
not acceptance of every subsequent integration.

Required acceptance still includes: all four actual starting-era worlds; earned
initial Cartenon selection with retained original powers; late return trial;
decline/deferral/death/rejoin; loaded versus unloaded gate landmarks; the
optional providers absent; rendered journal interaction at supported GUI
scales; a real matching voice clip and no matching clip; native cinematic
coexistence; and the established full branch regression gates.

Only after that review should this feature enter main and proceed through
[RELEASING.md](RELEASING.md). This branch does not modify the active pack lock,
manifest, user's saves or installed Minecraft instance.
