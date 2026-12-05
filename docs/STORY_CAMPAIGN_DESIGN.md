# Story campaign, starting eras and temple progression

## Delivered scope

The Story tablet now has two cooperating owners. The private **Lead** journal
observes existing native awakening and temple progression. The **Campaign**
service runs seven original physical expeditions, persistent companions,
branching objectives, and three visitable endings. A catalogue entry alone is
never evidence that an expedition was completed.

The campaign uses one dedicated `huntersgates:story_realm` dimension. Each
player receives a permanent, collision-free room allocation. The room is
rebuilt into a different physical environment for the next operation; the
final aftermath remains visitable. These are bounded original expedition
spaces, not modifications to the player's city, house or ordinary world.

The scope is a complete, concise personal expedition campaign. Its local
breach and expedition factions do not impersonate the world simulation's
national crises, governments, diplomacy, casualty lists, construction queues,
news or independent NPC raid resolver. None of those public records is forged
by a conversation or quest ending.

Existing native owners retain awakening, classes, System access, Authority,
rank, level, mana, money, power families and God qualification. In particular,
finishing this story does not grant Sans, remove a cap, assign a second System,
or claim a God qualification that the current progression owner has not
implemented.

## One world history, four starting contexts

| Persisted identifier | Starting context |
|---|---|
| `FIRST_AWAKENING` | Modern civilian civilization when Gates emerge; Hunter institutions begin from their early conditions. |
| `DEVELOPING` | Early Hunter groups, Associations and guilds develop into organized careers. |
| `ESTABLISHED` | Mature Hunter institutions, markets, guilds and public records. |
| `VETERAN` | Decades of pre-world Hunter history and surviving institutional consequences. |

The journal reads the authoritative starting-era identifier. It cannot select
an era, advance the world clock or regenerate people/property. Missing native
era history produces a neutral introduction and an empty era identifier. A
later verified identifier can bind that previously unknown context once.
Existing bound context is not rewritten by later configuration changes.

First Awakening retains modern cities, roads, transport, government and civilian
services. Calamity, Transcendence and Divine describe possible crisis or power
stages; they are not new saved-era ordinals. Starting in any era supplies no
invented player victories, family, System access, equipment or money.

## Getting from the starting era to the Double Dungeon

The first original landing expedition can be entered after real Hunter
awakening. It is separate from native dungeon-clear prerequisites and does not
pretend to satisfy them.

The initial personal temple belongs to SLR's `CartenonTempleManager`,
`CartenonProgressSavedData` and native `Player` flag. In the pinned native
implementation, qualifying ordinary boss victories in the eligible D/C/B/A/S
and snow dungeon routes can build the invitation. Native selection uses a
saved target of one to three distinct qualifying dungeon tags; those tags can
identify different runs of the same dungeon type. There is no imposed rule of
three E-rank raids, three different dungeon types, or waiting for a later world
era. The journal does not invent an exact remaining count when the native
owner has no safe public read API for it.

A permitted live Cartenon Gate sighting, actual initial temple presence, and
native accepted/declined records remain distinct facts. The Lead tab rechecks
current native availability. Remembering a past Gate does not prove it is still
there. Its explicit native continue/recovery action delegates to the real
owner: it can resume a proven pending native choice or route, or restore an
eligible earned offer only under the native recovery adapter's validated
conditions. Merely reopening a journal lead cannot spawn an unearned portal.

The later Architect/Statue Trial belongs to Dungeon Expansion's
`StatueTrialHandler` and its separate Authority/completion data. Its native
level requirement, unlock, admission, victory and reward remain intact. It is
an optional later journey; it is never substituted for initial System selection.

### The early campaign is not locked behind the return trial

After the landing, **current native System ownership is enough** to open the
original Architect record-recovery expedition. A late-joining System player
can therefore continue without a fabricated initial-temple victory. A real
terminal native decline opens a separate mortal investigation. An already
cleared native return can be acknowledged as additional existing evidence,
but a level-60 return requirement does not block the early personal campaign.

The journal's `ACCEPT`, `DEFER` and `REOPEN` decisions concern interest in an
investigation. They are not the native System choice. The real initial temple's
resolved decline is terminal under the current native rules; neither journal
reopening nor quest retry reverses it.

## The seven playable expeditions

| Chapter | Physical environment and objective | Persistent consequence |
|---|---|---|
| **The First Gates** | Open landing yard, expedition crates, three real hostile creatures and a physical relay. | Actual deaths and the nearby relay interaction unlock the next chapter; no native dungeon victory is inferred. |
| **The Architect** | Archive aisles and cross passages, native System/decline entry evidence, three record guardians and two relays. | Archive the actual expedition and the precise native evidence used to admit it. Initial System, terminal decline and later return records remain distinguishable. |
| **Abnormal Gates** | Overgrown landing divided by a watercourse with dry crossings. Find the living native Hunter Mara Vale, clear opposition, inspect the chosen route's relays, and escort her to extraction. | Rescue versus research changes hostile/site counts, when Mara will follow, and trust on an archived rescue. Her actual death or disappearance has a different recorded outcome. |
| **The Forgotten Realms** | Three archaeological pavilions and broken colonnades. Inspect three relays and escort living civilian archivist Ivo Ren. | Real discoveries and Ivo's survival are separate evidence. Earlier companions keep their identity and history. |
| **National Catastrophes** | Local breach containment, an evacuation lane and field shelter. Three waves of actual hostile creatures threaten Sera Holt and surviving earlier companions. Inspect two relays and extract the party. | Actual survivors, losses and missing actors carry forward. This does not publish invented national casualties or reconstruct a city the operation never damaged. |
| **The Dimensional War** | Choose the expedition's Wardens or Seekers. The Wardens build a defensible route; the Seekers take an exposed survey with more opposition and another relay. | Allegiance changes real generated cover and required objectives. It does not rewrite native political diplomacy or territory. |
| **Beyond Divinity** | Final court, boundary spires, real guardians and the Threshold Sentinel. The Sentinel activates after its guard force is defeated. Complete the chosen ending's relays. | A Guardian sanctuary, Seeker observation outpost or broken Vanguard crossing remains physically visitable, with the actual campaign history and surviving companions. No rank or God qualification is granted. |

Marked lodestones are physical interaction objectives. The server checks the
owning player, current attempt, correct room, real block, reach and line of
sight. They are not text answers or long puzzle chains. Killing creatures,
inspecting places and escorting actual living people provide the evidence.

The Sentinel and later breach waves are registered real native hostile mobs.
Their waiting phases are invulnerable and have AI disabled until the preceding
opposition is actually defeated. There is no dialogue button that resolves
combat. Quest opposition drops no duplicate quest currency, equipment or
experience reward; ordinary native damage/progression handlers remain native.

## Original actors, voices and consequences

Mara Vale and Sera Holt are actual SLR `HunterEntity` instances, retaining the
native model, class/combat behavior and presentation integration. Ivo Ren is an
actual Villager civilian. They are original expedition actors, not duplicate
bodies or fabricated histories for an existing SLHS roster character. Campaign
creation never writes `hs_managed_presence` or a native society profile ID.

Each actor's real UUID and role are recorded only after a successful native
spawn. The actual entity carries its owner/role tags and the voice adapter's
versioned UUID/profile binding. Native save/load retains that identity and
voice. Display names are not used as identity or voice keys. SLR's routine
rank/class name refresh is followed by a narrowly scoped restoration of the
original campaign actor's display name.

Hunter follow-owner teleport goals and random strolling are removed only from
these owned escort actors, including on entity reload. Native combat and the
native rig remain. An authenticated nearby interaction asks the person to
follow; actual navigation, living presence at the extraction pad and the
player's nearby presence prove rescue. Talking alone does not record it.

A successful actor interaction supplies a private live conversation only while
that same living entity is present in the same level and nearby. The bound
profile supplies its actual packaged voice. Missing, dead or unrelated actors
cannot speak through that path. Opening a narrator briefing does not invent a
physical speaker.

A named actor is never recreated under a fresh identity after a recorded loss.
A body absent after loaded-world reconciliation becomes **missing**, not an
invented death or rescue. The operation can resolve with those losses rather
than becoming permanently blocked. Completed earlier rescues remain historical
facts if a companion is lost later. Narrative trust is committed once when a
proved chapter is archived; restarting an unfinished encounter cannot farm it.

## Progression, retry and replay

The player opens **Hunter Tablet > Story** or `/hunterstory campaign`, then
selects **Campaign > Begin campaign**. That action also starts the private Lead
journal when necessary. **Enter expedition** requires an actually awakened
player on foot in Survival, dry solid footing with collision-free space, and a
non-Peaceful difficulty for unfinished combat operations. An active native
introduction, temple encounter, pending native choice or return trial must be
finished or left through its own controls before campaign entry. The command
opens the journal; it is not an operator shortcut to a quest outcome.

The quest phases are `READY`, `ACTIVE`, `WITHDRAWN`, `CLEARED` and `ENDED`.
`START` allocates a personal room and an empty expedition record. `ENTER`
checks current prerequisites and safe return conditions before constructing or
resuming the operation. Choice actions are offered only at their authored
chapter and lock when committed.

Every attempt registers the real hostile UUIDs and relevant companion UUIDs.
Only an observed death of registered opposition, a validated physical relay
interaction, or a proved living extraction changes objective evidence. Repeated
observations are idempotent. Missing/deleted hostile entities interrupt the
operation; removal alone is not counted as victory.

`CONTINUE` archives only an already `CLEARED` attempt. It cannot supply missing
objectives. Its button is **Record outcome and continue**; merely resolving the
objectives does not archive them or move the player to the next operation.
The seven chapter records must be contiguous and complete before
`ENDED`. Finale choices change both requirements and the actual remaining
structure: a sealed boundary, a contained observation window or a broken gate.
Post-ending `ENTER` revisits that aftermath without replaying rewards or native
temple decisions.

`LEAVE` preserves observed progress. `ENTER` can resume the same withdrawn
attempt; `RETRY` rebuilds only unfinished opposition in the player's own room.
It retains named actor identities and permanent loss/missing states. Restarting
an attempt removes its prior kill/site counters, so old events cannot complete
the new attempt. The corresponding controls are **Leave expedition**,
**Resume expedition** and **Restart unfinished encounter**. `/hunterstory leave`
and `/hunterstory campaign leave` both expose the same safe departure action.
After the ending, **Visit aftermath** revisits its persistent result.

`REPLAY_PREVIOUS` cycles through archived chapter briefings, newest first.
`REPLAY_CURRENT` restores the present scene. Replay selection is ephemeral:
there is no state revision, chapter, actor, history or reward mutation. Archived
narration has no present-day actor anchors, and entering an operation, making a
real choice, advancing, talking to a real actor, or disconnecting clears the
selector. Listening, skipping, muting or cinematic completion is never evidence
for an objective. Players use **Replay archive** or **Current scene**, then open
**Dialogue** with **Campaign lines** selected. Replay does not make earlier
completed combat rooms independently revisitable; the current operation and
final aftermath are the physical destinations.

## Save, rejoin, death and safe return

The quest ledger is a native persistent player attachment with copy-on-death
semantics. A separate return attachment is written **before** any cross-world
entry. It contains the actual owner, dimension, safe position and orientation.
Returning validates collision, liquids, solid support, build limits and the
world border. If the old position is no longer usable, a bounded safe search
near the normal world spawn is used. A failed safety search retains the return
record for another attempt.

Leaving, disconnecting and actual player death withdraw the active attempt.
Login restores safe external placement before manual resumption. Native
respawn outside the story realm is respected; story recovery does not drag a
respawned player away from their native spawn or refund native death costs.
Per-player chunk tickets are released on exit/disconnect and re-established on
entry. A short loaded-world settling period precedes missing-entity decisions.

Emergency escape does not depend on being able to decode the quest ledger.
Unreadable quest data still permits `LEAVE`; the native command integration
also supplies a direct escape route. Unknown or malformed quest/return/room
ownership records are preserved verbatim and are never silently reset.

The original Lead journal is still version 1 with at most one receipt per
milestone and the latest 32 narrative entries. Its codec accepts at most 32,000
characters. The independent quest codec accepts at most 48,000 characters,
seven chapter records, three named actors and twelve registered hostile UUIDs
per attempt. Both codecs reject unknown schemas/fields/enums, duplicate keys,
coerced types, fractional integer fields, overflow and unbounded nesting.
A foreign player's quest payload is rejected by its saved owner UUID.

The shared room SavedData maps at most 4,096 player UUIDs to unique dense room
slots. UUID hash collisions cannot allocate the same room. An unknown/corrupt
allocation map is quarantined intact. Terrain writes are restricted to the
allocated 45-by-45-by-14 volume in the dedicated story dimension. The ordinary
world is never used as a quest construction site.

## Integration API

`com.huntersandgates.story.campaign` retains the pure Lead journal API:
`CampaignState`, `CampaignRules`, `CampaignCodec` and `CampaignCatalog`.
`CampaignRules.observe` accepts trusted server observations; it is not an
arbitrary-client completion boundary. Snapshot receipts report what native
records prove on the observation day, never an invented original event date.

`com.huntersandgates.story.quest` supplies:

- `QuestProgress`: immutable version-1 state, bounded identities/evidence,
  authored decisions and validated transition rules.
- `QuestCodec.read(raw, owner)` / `write(state)`: strict serialization. Only a
  literally empty raw attachment means a new state.
- `CampaignQuestCatalog.chapters()` and `scenes()`: the actual operation
  definitions and complete stable-ID narrator/actor/ending speech catalogue.
- `CampaignQuestService.ATTACHMENTS`: registration of quest and safe-return
  attachments on the mod bus.
- `CampaignQuestService.view(ServerPlayer)`: private immutable presentation of
  the owning player's real state, objectives, choices, history and current
  scene.
- `CampaignQuestService.act(ServerPlayer, expectedRevision, actionId)`:
  owning-thread, authenticated-player, rate-limited actions. There is no
  client-complete, submit-kill, submit-rescue or grant-power action.
- `CampaignQuestService.sceneActors(ServerPlayer)`: at most four living actual
  owned actor UUIDs in the player's current level, near and visible. Archive
  replay returns none.
- `CampaignQuestService.progress(ServerPlayer)`: a read-only optional decoded
  ledger for private integration and explicit test assertions.

The root journal/network registers the service event handlers and attachments,
projects private state, authenticates requests and exposes dynamic options.
The native temple adapter continues to own native selection/recovery checks.
The voice/cinematic code consumes scene projection; it never supplies gameplay
completion evidence.

## Verification and acceptance boundaries

Initial component verification recorded 15 passing targeted pure tests. That
historical count is not the current combined release total. The suite exercises
all twelve route/faction/ending combinations,
contiguous complete histories, rejected fake evidence, replayed deaths,
pause/resume, initial System versus later-return/decline receipts, living
escort requirements, persistent loss versus missing identity, immutable prior
rescues, retry trust protection, and strict corrupt/foreign-save rejection.
The existing era/journal suite remains independent.

Native GameTests exercise actual spawned opposition and death events, physical
near/remote relay interaction, native player serialization, safe external
return, corrupt-record escape, actual native death/respawn and attempt
resumption, initial-System early access, native Hunter rig/UUID/voice retention,
removal of follow-owner teleport behavior, walking extraction, and archive
replay without progress mutation.

The `guardianJourney`, `seekerJourney` and `vanguardJourney` native cases each
completed all seven physical operations in a fresh native test world, with a
successful process exit and completed world saves. Their respective paths are
Rescue/Wardens/Guardian, Research/Seekers/Seeker and Research/Wardens/Vanguard.
They require actual registered hostile deaths, protected wave and Sentinel
activation, physical relay interactions, and the living companions' own
navigation to extraction. The same actor UUIDs and voice bindings carry across
chapters. Each journey leaves and resumes Ivo's unfinished operation with its
existing discoveries, defeats and actor identities intact, then completes its
chosen ending and revisits the matching physical aftermath without changing
the final attempt, room or campaign record.

These are controlled native journeys using explicit player movement and test
damage. Native progression is checked immediately around noncombat campaign
actions; ordinary combat remains under its native reward owner. The fixtures
supply a pre-existing native System context after the landing, so their early
access assertions do not prove earned initial selection; the earned Cartenon
route has its own independent native fixture. The entity/player NBT round trips
and Ivo's leave/resume sequence prove serialization and operation resumption,
not a fresh-server disk reload. Successful world saves likewise do not prove a
subsequent reload. These cases do not establish rendered presentation or human
combat balance.

The retained [initial journal verification receipt](evidence/story-era-voice/verification.json)
identifies base `d720e76bd64d4cbbfe2e4fda9c7fdd85fd1d8cee` and its tested source
blobs. It predates the physical campaign and packaged speech; it is historical
evidence, not the current combined build/native/rendered status. Current
workflow artifacts must establish their own tested revision and scope. Those
evidence classes remain separate, and a documentation update cannot complete
pending hosted gates. Required release coverage includes the actual
starting-era/temple routes, entry/exit and real save/rejoin, visible objective
and actor presentation, audible dialogue/subtitles and skip/mute/cancellation,
all three aftermaths, native progression preservation, and normal-game combat
balance. The source contract is [ROADMAP 3.16/3.17](ROADMAP.md); broader public
world-history acceptance remains owned by that simulation.
