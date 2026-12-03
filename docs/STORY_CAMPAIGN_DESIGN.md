# Story campaign, starting eras and temple progression

## Scope and status

This component adds a private, optional campaign journal and original narrative
content around existing native outcomes. It does not own a second awakening,
System, rank, mana pool, currency, NPC roster, raid resolver or world clock.

The first two catalogue arcs have narrative and observation contracts for real
native progression. The remaining five have authored premises, requirements,
choices and consequence contracts, and are explicitly
AUTHORED_PENDING_INTEGRATION. Catalogue inclusion does not make those quests,
locations, enemies, cinematics or endings playable.

This work was reconstructed and staged through GitHub after an execution
environment interruption. After access returned, the exact six Java source
blobs in commit 8d9cdea1ab6c3daeb50e3c18f550e7476488b65b compiled with JDK 21,
Gson 2.10.1 and JUnit 5.11.4. All **17 pure campaign tests passed**, with zero
skips or failures. The [source-bound receipt](evidence/story-campaign/pure-rules.json)
records Git blob/SHA-256 identities and both process exit codes.
This is component verification, not native or rendered gameplay acceptance.
The [consolidated verification receipt](evidence/story-era-voice/verification.json)
records successful compilation of the combined branch and 47 targeted tests.
It also tracks the remaining native and rendered acceptance separately.

## One world history, four starting contexts

The canonical persisted identifiers remain:

| Identifier | Context |
|---|---|
| FIRST_AWAKENING | Modern civilian civilization at the emergence of Gates; Hunter institutions develop from early conditions. |
| DEVELOPING | Early guilds, Associations, specialist businesses and organized Hunter careers. |
| ESTABLISHED | Mature Hunter institutions, markets, guilds and recorded public rankings. |
| VETERAN | Decades of pre-world Hunter history and surviving institutional consequences. |

The journal reads an authoritative starting-era identifier. It cannot select a
world era, advance the world's history or regenerate existing people/property.
If authoritative history is unavailable, the journal uses a neutral
introduction with an empty eraId. It may bind a confirmed era once afterward.
A later configuration change cannot rewrite the bound starting context.

First Awakening preserves ordinary modern cities, transport, governments and
civilian services. It is not a return to primitive infrastructure. Calamity,
Transcendence and Divine remain proposed crisis/power developments, not new
ordinal values inserted into saved starting-era data. Each region's actual
development remains the responsibility of the existing history/society owner.

No starting-era selection grants the player past raid victories, money,
equipment, a native class, mastery or System access. The journal never
manufactures pre-world achievements.

## Two different temple encounters

The previous design discussion conflated the initial selection encounter with
the later Architect/Statue Trial return. The implementation must keep their
native state and rewards separate.

| Encounter | Native authority | Journal behavior |
|---|---|---|
| Initial personal temple | SLR CartenonTempleManager, CartenonProgressSavedData and the native Player flag | Observe an eligible personal Gate, actual initial temple presence, accepted System access or a resolved decline. |
| Later Architect/Statue Trial return | Dungeon Expansion StatueTrialHandler and its distinct Authority/completion state | Observe current return-trial eligibility/presence and recorded completion separately. |

The native initial route can arise after qualifying ordinary dungeon victories;
its selection uses distinct eligible native dungeon tags. It is not a rule
requiring three E-rank raids, a ten-year world wait, or an invented guaranteed
story-spawned portal. Live discovery and eligibility belong to the native
adapter and must be rechecked before an action.

Existing System ownership is recorded as current native evidence. That alone
does not prove the player cleared a Cartenon temple during this journal,
defeated the later Architect, received a particular power family or earned a
God-class qualification.

The later return trial retains its own current level requirement and native
unlocked/cleared rules. The campaign does not lower them, grant its Authority
reward, or turn that trial into early System acquisition.

### Deferring an investigation versus declining the System

These are different decisions:

- Journal ACCEPT means follow an investigation lead. It does not press a
  native temple acceptance button.
- Journal DEFER pauses interest in the lead; REOPEN makes that journal lead
  available again. These choices do not create/recreate portals.
- The real initial temple choice is handled by its native interaction.
  A native resolved decline is terminal under the current native rules.
  Journal REOPEN cannot reverse it.
- A remembered Gate sighting remains historical information. The route screen
  must consult current native state before claiming the Gate is present.

Any future retry design for an expired physical Gate or terminal native choice
requires a separately reviewed extension to the native owner. It is not
implemented by this journal's recovery choices.

## Original arc catalogue

| Arc | Present component scope | Required later gameplay integrations |
|---|---|---|
| The First Gates | Four era introductions, neutral fallback, awakening observation, voluntary investigation and cautious/direct approach dialogue. | Real contextual NPC conversations and organization-specific introductions. |
| The Architect | Initial temple and later return kept separate; native System/decline and trial receipts; private guidance. | Full encounter staging, original scene animation and native rendered playthrough. |
| Abnormal Gates | Authored rescue/survey and publication choices. | Genuine anomalous/Red Gate events, missing-team evidence, rescue, relationships and news. |
| The Forgotten Realms | Authored research/exploration paths. | Real locations, discoverable artifacts, research transactions and supported ownership consequences. |
| National Catastrophes | Authored raid/evacuation/relief paths. | Actual crises, autonomous outcomes, evacuation, casualties, reconstruction and public history. |
| The Dimensional War | Authored faction/negotiation/independence paths. | Faction identities, reasons to act, diplomacy, territory and real battle resolution. |
| Beyond Divinity | Authored post-conflict choices and endings contract. | Genuine Authority/God qualification, supported trials and consequences from the owning progression systems. |

The new dialogue is original and uses a journal/narrator rather than inventing
a named NPC who may not exist in the saved world. Future original character
arcs should bind real persisted NPC identities, memories, relationships and
availability. A dead or absent character must not deliver an unsupported live
conversation.

No mandatory long puzzle chain is introduced. Future temple presentation can
use exploration, combat, clear survival instructions and optional investigation
without replacing the native encounter's mechanics.

## Branching and consequence boundaries

In this first component, cautious versus direct approach changes the briefing
and private journal. The selected approach is persistent. Deferring, reopening,
pausing and resuming are also persisted. These are actual narrative choices,
but they do not yet change NPC reputation, faction relationships, raid success,
world events or rewards.

Later consequential branches must call the existing owner of each operation.
A conversation can request an eligible rescue or research contribution; only
that operation's committed outcome can record success. An ending summarizes
actual choices/outcomes. It must not force a war, remove independent NPC
agency, guarantee a human victory, or shut down post-story simulation.

Story replay and skipped/muted dialogue are presentation only. They cannot
replay rewards or complete an encounter. Voice availability, animation
completion and subtitles must never be used as achievement evidence.

## Public API

Package: com.huntersandgates.story.campaign

- CampaignState: immutable version-1 state; canonical era context, enablement,
  investigation choice, approach, bounded native receipts and recent journal.
- CampaignRules.start(state, authoritativeEraId, worldDay): opt into or resume
  the journal. An empty era ID means unknown authoritative history.
- CampaignRules.bindEra(...): fill unknown context once from real history.
- CampaignRules.setEnabled(...): pause/resume; paused journals ignore
  observations and choices.
- CampaignRules.choose(...): ACCEPT, DEFER, REOPEN, CAUTIOUS, BOLD. These mutate
  only the journal and never stand in for native System acceptance.
- CampaignRules.observe(state, Observation): trusted server-only native
  evidence. Never construct observations from client "complete" packets.
- CampaignCodec.read(raw): Optional.empty for unknown, malformed, oversized or
  semantically invalid saved content. The attachment owner must preserve those
  raw bytes, refuse mutation and show an unavailable state.
- CampaignCodec.write(state): bounded serialization of validated state.
- CampaignCatalog.introduction(eraId), currentScene(state),
  nextObjective(state), journalText(state, entry), arcs(): narrative projection.

Milestones are AWAKENED, ORDINARY_GATE_ENTERED, ORDINARY_GATE_CLEARED,
CARTENON_GATE_DISCOVERED, CARTENON_TEMPLE_ENTERED, NATIVE_SYSTEM_OBSERVED,
NATIVE_SYSTEM_DECLINED, RETURN_TEMPLE_ENTERED and RETURN_TEMPLE_CLEARED.

Ordinary raid entry/clear milestones require an actual supported live
observation. NATIVE_SNAPSHOT cannot claim those historical outcomes. Other
supported snapshots record what the native state proves at observation time.
Their worldDay is the observation day, not an invented original event date.

Receipt source IDs are stable bounded strings from authoritative server
adapters. Player attachment ownership and authenticated network identity remain
the integration's responsibility. The core API is not itself an authorization
boundary for arbitrary callers.

## Persistence and bounded work

The journal is opt-in. Its immutable lists contain at most one receipt per
milestone and the latest 32 narrative entries. Repeated observation/reconnect
does not duplicate a receipt or change its first provenance. Trimming recent
display history never drops milestone evidence or the persistent chosen
approach/invitation state.

The codec bounds input to 32,000 characters, nesting depth, object fields and
array entries. It rejects duplicate keys, unknown fields, numeric overflow,
fractional integer fields, coerced boolean/string types, unknown schema and
unknown enum values. Invalid bytes are not replaced by an empty journal.
Only a literal empty attachment means new state.

The journal records historical facts. A previously observed Gate, trial
presence or System state is not a substitute for a fresh availability check.
The native route projection must make that current distinction.

## Required acceptance

The included pure tests cover all four starting contexts; one-time era binding;
journal choices versus native selection; recoverable journal deferral versus
terminal native decline; imported System ownership without fabricated clears;
snapshot provenance; distinct return-trial completion; replay/save round trips;
pause/resume; bounded history; immutable collections; invalid saved state;
strict JSON types/duplicates/unknown fields; and the catalogue's pending scope.

Before release, verify the consumer with actual native state and rendered
client screens. Include a fresh unawakened player, an already awakened player,
a returning System player, a permitted and an unauthorized Gate, a disappeared
Gate, initial temple entry and decision, a native declined path, later
return-trial eligibility/entry/clear, pause/resume, malformed attachment
preservation, real save/rejoin and voice-disabled operation. Existing native
rank, power family, money and System ownership must remain unchanged by
journal choices and replay.

The root design constraints remain the repository's
[Phase 3.16/3.17 roadmap](ROADMAP.md). Runtime acceptance of the original starting
world and independent world-history systems is separate from this component.
