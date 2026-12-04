# Story, starting eras, the Double Dungeon and voices

The expansion now contains a private story journal, a seven-chapter expedition campaign, three persistent companions, three visitable endings, recorded dialogue and an original adaptive score. The starting era supplies the world's Hunter history and the initial state of its Hunter institutions. Your personal awakening and temple choices still happen through the original game.

This guide describes the implemented behavior. Full fresh-world, native encounter and rendered client acceptance remain release requirements; the presence of code, recordings or focused tests does not establish that every end-to-end playthrough has passed.

## Starting and using the story

Open **Hunter Tablet > Story** or use `/hunterstory campaign`. The existing `/hunterstory` commands continue to list public incident stories. The four journal tabs have different purposes:

| Tab | What it shows |
| --- | --- |
| Your lead | Your awakening and initial temple lead, observed native progress and any available continuation action. |
| Campaign | Your current original expedition, its real objectives, companions, choices and available actions. |
| Dialogue | Read or replay the selected journal or campaign conversation; use **Watch scene** when its location and actors are available. |
| Record | Your completed campaign outcomes, observed native milestones and journal decisions. |

**Start journal** begins your private record. **Pause journal** pauses its observations; the world and an active expedition continue. **Resume** reads your current situation again. **Later** sets aside the investigation lead, and **Revisit lead** brings it back. These journal choices do not answer the original temple's selection prompt.

In Dialogue, **Earlier line**, **Next line** and **Replay line** provide explicit playback. The **Campaign lines / Journal lines** control selects the conversation. **Audio: on/off** changes your saved speech preference. Refreshing the screen or reconnecting does not start a recording by itself.

### Starting, finishing and resuming an expedition

1. Open **Campaign** and select **Begin campaign**. This creates your expedition record and starts the private journal if necessary; it does not awaken you or complete a chapter.
2. After your actual native awakening, stand on dry, unobstructed solid ground, on foot in Survival, and choose **Enter expedition**. Combat expeditions require Easy, Normal or Hard difficulty. Finish or leave an active native introduction, temple encounter or pending temple choice through its own controls first. The server records your safe return location before moving you.
3. Complete the displayed objectives in the physical room: defeat its registered opponents, interact with the marked lodestones, and escort any living companions to extraction. Read the Campaign tab for current counts. Chapters that offer a route, allegiance or ending decision require that choice before entry.
4. When the objectives are resolved, open **Campaign** and choose **Record outcome and continue**. This archives the actual result and unlocks the next chapter. The original **The Architect** expedition requires current native System access or a recorded native decline; the first landing expedition cannot supply that native outcome.
5. To pause an expedition, use **Leave expedition** or `/hunterstory leave`. After leaving or rejoining, choose **Resume expedition** to continue the same unfinished attempt. **Restart unfinished encounter** resets that attempt's opposition and objective counters while retaining named companion identities and permanent losses. Death uses the native respawn rules before manual resumption.

After the final outcome is recorded, **Visit aftermath** returns to the resulting place. **Replay archive** cycles completed chapter briefings, newest first; open **Dialogue** with **Campaign lines** selected to listen. **Current scene** restores the current briefing. Archive replay does not reopen a completed combat operation or repeat its outcome.

## What the starting era changes

**Creation availability:** when Hunter Society is installed, the new-world screen offers **Hunters & Gates → Society and era settings**. New local worlds default to **Original / First Awakening / Small (1,000)**, including when that editor is not opened. Its existing mode control retains an explicit **Legacy** choice. The era behavior below applies to a world actually created with that saved original founding policy; opening Story cannot select an era or convert an existing world. Release still requires source-matched fresh-world and rendered acceptance.

All four settings describe a **modern civilian world**. First Awakening retains ordinary cities, roads, transport, government, homes, civilian trade and public services. Its early condition applies to Hunter organizations and specialist services.

For newly generated original societies using the current founding policy:

| Starting era | Hunter society at the start | Specialist services |
| --- | --- | --- |
| First Awakening | Gates and organized Hunter work are new. The initial Hunter population begins without pre-established native guilds. | Provisional registration and native awakening/examination remain reachable. Formal licensing, academy teaching and advanced Hunter commerce develop from real activity. |
| Developing | Early organizations and qualified founding personnel are present. | Formal licensing and academy services are available initially. Advanced Hunter commerce still needs a real industry milestone. |
| Established | A mature Hunter profession with established organizations and specialist provision. | Licensing, academy services and advanced Hunter commerce are available initially. |
| Veteran | A mature Hunter society with a wider span of adult generations and explicit pre-world context. | The mature specialist services are available initially; your own achievements still begin with your playthrough. |

The frozen founding settings govern new original society generation. Existing worlds, older generation settings and established people are preserved. Choosing a later era does not give the player past victories, System access, equipment, money or an invented family history.

New original founding Hunters can receive ages and initial experience appropriate to the selected context. That context is recorded separately from events that actually happen during play. Native rank, class, awakening power, power ceilings and the owners of those systems remain authoritative.

### How early institutions develop

In First Awakening, an actually awakened and assessed player can obtain provisional registration. This also works when an older awakening was not witnessed by the new history tracker; it does not manufacture a missing historical event. Provisional access retains the original game's rank and power eligibility. There is no extra era rank cap and no requirement to wait for another era before entering ordinary eligible Gates.

Formal regional licensing and academy availability grow from both a genuinely staffed Association and a real regional field outcome, such as a committed Hunter raid clear or rescue. Advanced Hunter commerce becomes available after the region has licensing and a completed Hunter-specific trade or paid manufacturing outcome. Buying ordinary civilian supplies does not count as this discovery.

The advanced boundary applies to reviewed high-grade Hunter equipment and processed specialist goods. Civilian trade, ordinary supplies, lower-grade progression, existing deliveries, refunds and already committed work continue. The specialist service tells the player which prerequisite is missing. This creates a route through early equipment and field work instead of requiring the advanced service to unlock itself.

These are regional, durable outcomes. Reading a journal line, waiting at a menu or clicking a client button does not create them. Pre-world biography entries also cannot unlock live milestones. The more detailed rules and preservation guarantees are in [Era founding policy](ERA_FOUNDING_POLICY.md) and [Era institution services](ERA_INSTITUTION_SERVICES.md).

## Reaching the initial Double Dungeon from First Awakening

You can reach the first temple while the world is still in First Awakening:

1. Follow the original game's awakening and assessment route. For Society registration, open **Hunter Tablet > Hunter Society > Association**, find **Your Hunter license**, and choose **Register**. In an eligible First Awakening region this records provisional registration; **Collect license** provides the physical credential when you have an empty inventory slot.
2. Enter ordinary Gates for which your actual native rank and power qualify. Complete their real dungeon encounters.
3. When the original game creates your initial Cartenon offer, open **Story > Your lead** and approach its actual gate. The journal can record a permitted visible gate within 32 blocks. Move within **six blocks**, keeping the gate visible, to use **Continue temple**, or interact with the gate through its original control.
4. Follow the real temple encounter and make its original selection choice when earned. **Continue temple** can reopen an already pending choice inside your matching temple; it cannot skip the encounter or answer for you. Only the original native selection can enable its Player System.

On the ordinary route, SLR's initial Cartenon progression uses a saved target of **one to three distinct qualifying dungeon tags**. Qualifying native D/C/B/A/S or snow dungeon completions contribute through that original owner. Different tags can represent separate runs of the same eligible dungeon type: this is not a requirement to clear three different ranks or types. The journal does not expose an invented remaining-clear counter or promise that every dungeon added by another mod contributes.

The original game's scripted introduction is another native route. When that introduction is active, it takes priority over ordinary expedition guidance.

The journal recognizes the initial gate only when it is loaded, visible, permitted to you and linked to your actual offer. Nearby discovery is bounded to 32 blocks. A saved landmark becomes **last seen** when the gate is no longer visible; it is not proof that the gate was destroyed.

Neither the later return trial's level requirement nor a change of world era is required for the initial selection. Starting with an awakened family, including Sans, does not bypass the native System choice or replace that family's own progression.

### Continuing an interrupted initial offer

**Continue temple** appears only when a valid native continuation is available. Depending on the real state, it can reopen an already pending native choice, use your existing nearby permitted gate, or recover a gate whose permanent removal was actually recorded.

Restoring a verified lost gate creates that same invitation nearby; it does not enter automatically. Approach the restored gate and use its native interaction or **Continue temple** again. A **last seen** landmark alone does not make the recovery action available.

Recovery preserves the original offer, audience and instance. It does not grant a new offer or repeat a reward. An unloaded chunk, an unseen location or an unverified old save is insufficient evidence to spawn another gate. If the old gate was lost before its identity and audience were recorded, the journal retains truthful guidance rather than inventing that missing information.

Selecting **Later** in this journal remains reversible. Declining the **actual native System selection** is a separate terminal decision; journal replay and recovery do not reverse it. An existing System user can begin the journal without being credited with a temple victory that the journal never witnessed.

## The later Architect return is a separate encounter

SLR Dungeons owns the later Statue/Architect trial, its Commandments Tablet, arena, admission, cinematic, voices, music and completion. Its usual native requirement is **level 60**, read from the installed rule.

This return trial grants its native **SystemAuthority** outcome. That outcome is separate from the initial SLR **Player** flag and from other power-family Authority or God qualifications. A construction request or waiting outside the hall is not recorded as having entered or completed it.

The new expedition's Architect chapter is an original investigation. It does not replace the dependency's Architect, perform the native return trial for you or require that optional return encounter to finish the expedition campaign.

The precise native routes, continuation checks and known recovery limits are documented in [Native temple routes](STORY_NATIVE_ROUTES.md).

## The seven original expeditions

The campaign is a concise personal expedition with physical objectives, actual opponents and lasting companion outcomes. Its rooms are in a dedicated story dimension, separate from your ordinary city and home. Each player receives an owned space that changes for the next operation; the final aftermath remains visitable.

| Chapter | Playable operation and consequences |
| --- | --- |
| The First Gates | Secure a landing yard, defeat its actual opposition and activate a relay. It becomes available after real awakening; completing it is not a substitute for a native dungeon clear. |
| The Architect | Investigate an archive, defeat its guardians and recover relay records. Your actual System state or recorded native decline determines the permitted investigation route. |
| Abnormal Gates | Cross an overgrown site and choose how to balance rescuing Mara Vale with research. The choice changes opposition, objectives and when she can follow you. |
| Forgotten Realms | Search archaeological pavilions and escort Ivo Ren through the operation. Reaching the extraction area together matters. |
| National Catastrophes | Defend a local evacuation lane and shelter through successive waves, with Sera Holt and any surviving earlier companions at risk. |
| Dimensional War | Choose the Wardens' defensive approach or the Seekers' exposed survey route. The selected route changes cover, opposition and relay work. |
| Beyond Divinity | Clear the final court, face the Threshold Sentinel after its guards, and resolve the chosen ending's objectives. |

The final choices leave three different places to revisit: the Guardian's sealed sanctuary, the Seeker's observation outpost, or the Vanguard's broken crossing.

The chapter titles describe this expedition's stakes. They do not silently create a worldwide war, national casualties, diplomatic treaties, government decisions or public crisis records. The campaign's ending also does not grant a new power family, remove native progression caps or confer God qualification.

### Companions and persistence

Mara and Sera use real native Hunter bodies; Ivo uses a real Villager body. They are original expedition characters with persistent identities, names and saved voice assignments. Their live interaction dialogue is available through the actual living nearby actor.

Rescues require the companion's physical presence and extraction. A conversation alone cannot complete an escort. Named deaths and missing companions are retained; retrying does not replace a lost person with a fresh identity. Earlier rescues remain part of the record if the person is later lost.

Expedition progress and the return location are saved. Death or logout withdraws the current attempt, and the next entry resumes through the campaign's explicit controls. Departure and recovery respect the original game's death and respawn behavior. Unknown future save formats are retained; the direct leave route remains available for escape.

[Campaign design and behavior](STORY_CAMPAIGN_DESIGN.md) describes the individual objective checks, branches, persistence and bounded campaign scope in detail.

## Voices, subtitles and scenes

The package includes **65 original English speech recordings across 27 scenes**, totaling **397.642 seconds**, plus **three original instrumental loops**. Coverage includes all four era introductions, the progression journal and its approach variants, seven chapter briefings, three endings and the six live interaction lines for Mara, Ivo and Sera.

These recordings were produced offline with reviewed released neural voice models. Ordinary playback needs no account, paid service, Python installation, model download or internet connection. The audio is synthetic; technical decoding and coverage checks are not a substitute for a human performance or pronunciation review.

New installations enable the packaged speech. An existing saved choice remains authoritative. Full text is available with audio on or off, and remains readable when a clip is missing or an optional speech request fails. Speech is private to the listener. Minecraft's **Voice/Speech** volume and the saved story speech setting govern it; music uses Minecraft's **Music** volume.

**Watch scene** adds a skippable presentation over the actual world and available actors. It uses subtitles, measured line timing and a camera that yields to the original dungeon director. **Auto: on/off**, **Next line / Finish scene**, **Return** and Escape keep playback under the player's control. Combat, invalid location or lost player state interrupt the owned presentation. Watching or skipping never completes an expedition objective.

The original exploration, danger and resolution loops fade according to the owned expedition's state and watched scene. They are limited to those story spaces and presentations. The native temple retains its own cinematic, voices and soundtrack.

Recordings retain their measured timing and are also observed through their actual native audio playback. The earlier text-estimate cutoff no longer truncates a clip at 40 seconds. Skip, scene closure, world changes and native cinematic handoff cancel the owned speech.

### Optional local speech for new lines

A separate, **default-off** adapter can generate an unrecorded line using a locally installed, compatible Piper renderer and a model selected by the client owner. It is implemented through native game audio, with bounded preparation, cache and cancellation. It does not download models or contact a speech service.

This option is unnecessary for the bundled English dialogue. Other languages, additional actors and altered scripts need appropriate recordings or a compatible locally configured model; they are not automatically supplied by the current package.

[Voice pipeline and production records](STORY_VOICE_PIPELINE.md) contains configuration, stable voice identity behavior, provenance, exact asset coverage and reproduction instructions. The three expedition actors are wired to saved native identities; universal recorded conversations for every existing city NPC are outside the delivered cast.

## Verification and acceptance scope

The [current draft pull request](https://github.com/anjo7778/Hunters-and-Gates/pull/203) records the tested revisions and their native, rendered and build receipts. Checks from an earlier source revision do not establish acceptance of a later candidate. A source review alone is not a passing hosted or rendered receipt.

The implementation includes unit coverage for campaign transitions, real progress requirements, persistence, voice queues, exact authored-line coverage, audio identity, duration and cancellation. Native fixtures exercise actual saved entities and service boundaries. Audio production checks decode the committed files and compare the exported script, sound events, hashes and measured durations.

Focused local checks have also exercised an actual optional Java-to-Piper request, its completed cache and cancellation. Asset and release checks require the exact reviewed recordings, metadata, notices and optional renderer wrapper; a broad audio-directory exemption is not used.

Combined release acceptance requires receipts tied to the tested source for the native route suite, all four fresh-world era starts, ordinary earned initial-temple access, representative campaign branches and rendered client behavior. Client acceptance must include readable layouts, real sound start/finish, mute and skip, camera restoration, death/rejoin and coexistence with the native temple. Human listening and pronunciation review remain distinct from these automated checks.

The retained [initial journal verification receipt](evidence/story-era-voice/verification.json) identifies base `d720e76bd64d4cbbfe2e4fda9c7fdd85fd1d8cee` and its original source blobs. It predates the physical campaign and packaged speech expansion; its counts and pending/incomplete fields are historical, not a current release-status summary. Current workflow artifacts must be checked for their own source revision and actual scope.

This guide explains implementation and player behavior. The draft pull request and its source-matched receipts report acceptance status; publishing a managed release is a separate action.
