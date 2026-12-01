# Association, civil law and public information

The Phase 3 civic extension uses the existing Hunter Society population, native identities and daily clock. It persists its bounded civil records inside `HunterSocietySavedData` through `SocietyServicesStorage`. It does not create another Hunter roster, guild owner, power/XP calculation, salary system or personal wallet.

## Owner settings and ordinary play

The world owner can configure each existing country's license requirement, recognition of neutral countries, public power rule, protection of actual property and enforcement of supported warrants. Bilateral recognition uses the same native country IDs and current border relationships. A closed border cannot be bypassed with an old license-recognition agreement. Ordinary independent Hunters can obtain licenses and enter Gates without joining a guild.

Defaults preserve ordinary entry: licenses are optional, neutral licenses are recognized and public power use is allowed. Crime intensity starts at **0**. This disables new criminal encounters, offense intake, investigations, bribes and warrant enforcement while retaining already saved history. The owner can choose intensities 1–3. These affect bounded criminal opportunities, never the evidence threshold for a warrant. Public raid competitions have their own **disabled** default.

Player registration is an explicit action available to natively awakened Hunters. Repeating it cannot clear a suspended, retired or deceased license. Observing a reported incident can create an internal identity with `UNREGISTERED` status; this does not grant a license or publish a player in the public roster. Concealment removes the identity from public roster, leaderboards, memorial projection and paid intelligence. Anonymous new reports omit both the public name and subject UUID. A formally supported public warrant identifies its subject even when ordinary achievements are concealed.

## Actual enforcement and due process

`CivicGateEntryMixin` intercepts native `GateEntryManager.beforeGateEntry` and the native new-entry actions before their payments or party allocation. `CivicPartyStartMixin` also checks actual lobby members after native party validation. Existing committed raids and instance-return paths remain available so a later law change cannot strand a player. These checks add legal authorization; native rank, composition, Gate ownership and resource checks still decide ordinary eligibility.

`CivicHunterAuthorizationMixin` applies supported legal restrictions to the native `SocietyHunterProfile.isAvailable` and `isAvailableForPublicContract` methods. It only restricts new idle selection. Existing operations are not cancelled, and the native NPC identity, guild membership and equipment remain authoritative.

An investigation needs one of the following before a real assigned available investigator can issue a warrant:

- Two distinct canonical witnesses to the actual event.
- An authoritative native reported-incident decision, which already handles the native combat incident and reporting rules.

A report alone never becomes a warrant. Repeating one witness does not produce corroboration. Each available investigator can work on at most one case in a committed day. Unsupported reports are dismissed after seven days; warrants expire after thirty days. Owner review can dismiss or resolve a real case. Supported corruption can reopen the original case with the original evidence and event ID.

The production evidence sources are narrowly defined:

| Source | Authoritative event and limitations |
| --- | --- |
| Assault or killing | `CivicReportedIncidentMixin` consumes the positive return from native `HunterReputationManager.recordReportedIncident`. It does not charge every damage event or apply a second native reputation penalty. |
| Public power use | An actual visible construct or decoy spawn with a discoverable nearby owner and actual nearby line-of-sight witnesses. Multiple effects from the same owner in a 100-tick observation window form one incident. An observed hostile targeting the caster supports the emergency exception. No ability family, potential, System state or private power calculation is queried. |
| Property damage | The authoritative breaker in a committed `BlockDropsEvent` for an explicitly surveyed, owned native guild HQ territory, with actual witnesses. The next server tick must confirm the block state changed. A cancelled break attempt, unchanged block, unrelated terrain or unloaded chunk produces no charge. Cancelling item drops does not erase an actual removal. Phase 4 general city/property ownership is not invented. |
| Off-screen theft | An enabled, committed transfer of existing native NPC gold during a same-city encounter. Only a noticed encounter produces a victim report; a third resident is a witness only when that actual abstract encounter includes that participant. Server knowledge of an unseen transfer is not automatically published. |
| Corrupt payment | A real 200-gold payment by the accused player to a nearby receptive native investigator. Only actual nearby line-of-sight observers report the payer and official. |

## Departments, councils and existing guilds

Each existing country has registration, evaluation, research, Gates, investigations, emergency response, medical, training and intelligence departments. Staff are existing native Hunters whose actual life careers fit the department. No synthetic employees or salaries are created. An unavailable, retired, deceased or wanted investigator cannot provide a new available work slot. Case work and paid information work update the existing life professional-work checkpoint once per day.

Councils consist of actual public, active S-rank-or-higher Hunters with suitable native reputation and conduct. A quorum of at least two available uninvolved members can allocate one existing investigation slot to a serious actual report. Killing, official corruption and assault take precedence over lesser property or public-use cases. This affects which case the existing investigator works; it does not create staff, gold or a new law. The owner-selected country policies remain authoritative. Public council notices omit private case identities.

Repeated supported criminal conduct can suspend new public operations of an existing NPC guild. The threshold is at least three active supported warrants involving at least two actual native roster members, including the authoritative living leader returned by `GuildOrganizationService.leaderId`. An isolated member's offense is insufficient. The guild's existing native owner, roster and treasury are preserved. Resolving or expiring the supporting warrants lifts the derived restriction. Player-owned guild leadership is not replaced by this mechanism.

## Real contracts, optional criminal groups and conserved value

An authorized participant in a private reported case can fund an investigation bounty with 1–1,000,000 actual native gold. The gold leaves the player's SLR wallet and remains escrow in the same native society save. It is paid once to the actual native investigator after subsequent case work, regardless of the verdict. This avoids paying for convictions. Unworked escrow can be cancelled and refunded once; an expired, cancelled or disabled investigation keeps its refund claim for the sponsor. The public portal reveals a contract only to its sponsor or the world owner.

A corrupt official must be an existing assigned investigator with suitable native conduct, physically present within six blocks and in line of sight. The accused player chooses the 200-gold payment. Acceptance transfers real native money and dismisses the real case. Witnessed corruption creates independent reports. A different available investigator can establish a supported warrant against the official, remove that official's staff allocation, and reopen the tainted case. The original evidence is retained. A bribe never edits hidden powers or native crime counters.

Enabled criminal cells contain two to four existing, idle, noncanonical native Hunters in one existing city. Their native traits can influence whether they cooperate; those traits are not evidence of an offense. At most two cells receive an opportunity check per committed cycle, with a 3%, 6% or 9% opportunity probability. A failed opportunity, missing victim, insufficient wallet or full ledger creates no crime and no reward. Loaded physical Hunters are excluded from these abstract wallet encounters.

Cell purposes drive actual decisions:

- Rogue cells can take a bounded amount from another existing NPC's native `marketGold`, crediting precisely the same amount to the thief. Player wallets are not targets of autonomous theft.
- Private-market cells can buy an already stored, owned, unequipped lot through `CommerceService.purchasePrivateLot`. The original item NBT moves to the buyer; the actual sale funds the seller's existing escrow claim. No black-market item is fabricated.
- Secret research cells can pay an actual native researcher to study their recorded transaction history. This is real native money and professional work, not a new power or free equipment. A group with completed study stops funding itself through fallback theft when it cannot commission another study.

Noticed theft creates the victim's real life relationship betrayal event. Private cell membership, transfers and research records are not a public omniscient crime feed.

Public intelligence brokers are available native researchers. A disclosed Hunter report costs 25 native gold, which moves from the player's SLR wallet to that researcher. A same-day retry returns the saved report without charging again. It summarizes registered rank and disclosed recorded accomplishments. Payment cannot reveal a concealed identity, hidden potential, unique System or undisclosed ability. Clients cannot submit arbitrary evidence, discoveries, money balances or item payloads.

## Public history, standings and voluntary competition

Public news follows actual recorded changes: registered re-evaluation, migration, retirement, death, native guild operation success/failure, successful emergency response, supported warrants and case outcomes. Initial adoption of an established native identity does not replay old events. Memorials preserve actual observed deaths and recorded accomplishments. The retained news feed is bounded; unreadable or future data is quarantined by the shared native storage layer rather than replaced with an empty world.

`CivicRaidOutcomeMixin` captures native raid counters before `HunterLifeSimulation.recordRaidProfiles` and publishes only changed actual participant outcomes. `CivicPlayerClearMixin` observes actual `RankerCareerManager.recordGateClear` counter changes, respects explicit player disclosure and deduplicates Gate event identities. Neither hook adds another native raid or reward.

National and international leaderboards use existing recorded native counters: NPC successful raids, disclosed player solo/party Gate clears, native Ranker emergency responses, guild successful raids/clears, and native guild `emergencySuccesses` for successful rescue operations. Civil rescue/discovery standings use disclosed verified event records. Standings never compare private power or potential. Public titles follow recorded rescues, discoveries, future public raid achievements and actual competition victories.

The pinned native mod has no competition/tournament counter. The extension therefore offers optional voluntary seven-day raid challenges. Existing willing, available, public Hunters accept one challenge at a time. Starting snapshots their actual native raid and win counts. Both must subsequently complete actual native raid activity. Successful clears during the challenge determine a winner; equal real results produce a draw. Inactivity, withdrawal, a counter reset, disabled competitions or a missed evaluation day cancels the challenge. Historical power and pre-challenge victories cannot produce a winner. A completed challenge can create a title, a public competition standing and a life competition memory; it awards no XP, gold or equipment. At most sixteen challenges can be active and one autonomous pair is offered per seven-cycle interval.

## Persistence and bounds

The civic checkpoint uses strict JSON with exact field sets, canonical UUIDs, typed finite integers and booleans, duplicate-key rejection, bounded strings/depth/collections and schema validation. A malformed module causes the containing shared native checkpoint to be preserved in quarantine. Processing cursor and committed native cycle are persisted; a restart resumes the unfinished population pass, and elapsed real-world time creates no simulated days. A larger native population never evicts retained civil identities or crashes its owning tick: existing records take priority, new identities use the remaining slots, and `untrackedPopulation` records the omitted native identities. A player registration that fills the last slot during a pending pass is also handled as a counted skip.

| Record | Bound |
| --- | ---: |
| Civil identities | 16,384 |
| Investigations | 2,048 |
| Replay receipts | 8,192 plus an older-event rejection floor |
| Public headlines | 512 |
| Department staff | 4 per department/country |
| Council members | 5 per country |
| Private cells | 64, with 2–4 existing members each |
| Private transfer receipts | 1,024 |
| Paid information contracts | 512 |
| Investigation bounties | 256 |
| Corrupt-payment receipts | 128 |
| Retained raid challenges | 256, at most 16 active |
| Encoded civic checkpoint | 64 MiB |

The field-width proof covers every logical record cap together, including full memorial history, case evidence, private receipts and all competition winners. Its conservative maximum is 32,684,352 bytes, including six-byte JSON escapes for each UTF-16 character and 4,096 bytes for wrappers and checkpoints. Representative maximum-width records and the aggregate bound are regression-tested without allocating a maximum-sized world.

Native items and all money movements are performed on the owning server thread. Preflight validation precedes debit/credit; receipts, escrow and native wallets share one save owner. No client request can assert a successful raid, choose a witness, overwrite a wallet or manufacture crime evidence.

## Verification

`CivicStateTest` covers permissive defaults, explicit registration, recognition and borders, report/witness thresholds, available staff, expiry, concealment, event replay, native-cycle restart, full-registry recovery, the complete encoded-size bound, strict malformed-data rejection, overflow preflight, private transaction receipts, council work allocation, bounty settlement, exposed case reopening and future-only competitions.

`NativeSocietyCivicGameTests` exercises the transformed native entry and reported-incident paths, actual awakening and suspension guards, actual conserved NPC wallet theft and save/load, paid native-wallet intelligence and concealed memorial redaction, funded real investigator work/refunds including work committed on the funding day, actual physical witnessed corruption, existing-guild sanctions and their reversal, native raid/solo leaderboards and a competition resolved from real native raids without extra progression. Full-pack and optional-dependency verification is coordinated by the root build and release gates.
