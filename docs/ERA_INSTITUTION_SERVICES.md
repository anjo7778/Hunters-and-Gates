# Era-dependent Hunter institutions

This implementation consumes the frozen `EraFoundingPolicy` in the existing native Society generation record. `EraInstitutionAvailability` is a read-only projection; it does not select an era, own a second world clock, or save another milestone ledger. Version-one founding settings and worlds without the new frozen policy retain their previous service behavior.

## Starting conditions

| Saved starting context | Formal Hunter licensing | Hunter academy | Advanced Hunter equipment services | Initial original-founder ages |
| --- | --- | --- | --- | --- |
| First Awakening | Developing; provisional credentials available | Develops from actual regional evidence | Develops from actual regional evidence | 18–35 |
| Developing | Available | Available if a qualified instructor actually exists | Develops from a completed Hunter industry transaction | 18–45 |
| Established | Available | Available if a qualified instructor actually exists | Available | 18–65 |
| Veteran | Available | Available if a qualified instructor actually exists | Available | 18–85 |

Availability does not generate a worker, grant a lesson, fill a stockroom, or award a player money, equipment, experience or a clear. Every existing native eligibility, ownership, wallet, staffing and resource check still applies. Mature starting contexts may assign an initial profession to an aptitude-qualified, independently affiliated, original saved founder through the existing Life owner. The saved founder identity and the native profile reference must match; canon, already enrolled people, dependents, operator overrides and existing guild affiliations are preserved.

The age range affects the first Life enrollment of a verified original founder only. A deterministic UUID-derived initial age is then retained by the existing biography. Loading a saved person does not reroll an age, family, career, native power or history. Veteran starting ages represent a broader age distribution, without inventing a parent-child relationship or a real-world birth year.

## The First Awakening route remains playable

A living, natively awakened player with a valid native assessed rank can register a provisional Hunter identity before formal institutions mature. The same registration action and physical credential service remain reachable. The credential identifies itself as provisional until the regional licensing milestone is satisfied.

Provisional registration does not add an era rank cap to native Gate eligibility. Native rank, power, party, ownership, payment, border and suspension checks continue to apply. An existing committed Gate return remains reachable under the original return rules. Neither awakening examination nor the original native Cartenon progression is postponed until an academy exists.

The continuous awakening observer requires a real observed unawakened-to-awakened transition. A player who is already awakened but lacks that retained witness can still obtain provisional registration from their current native state. This recovery path does **not** synthesize a missed awakening receipt, change the native Player state, or advance institutions. A repeated registration cannot clear a suspended license.

## Actual regional milestones

The existing `WorldChronicle` committed receipts remain the only durable source of institution development. `hasMilestone` reads its existing indexed public evidence in constant time. Pending observations, private reports, rumors, generic market activity and generated backstory do not satisfy these rules.

| Regional development | Required evidence |
| --- | --- |
| Formal licensing and academy authorization in First Awakening | `ASSOCIATION_STAFFED_OBSERVED` from an actual qualified worker assigned to the existing regional office, plus an actual `HUNTER_RAID_CLEAR` or `HUNTER_RESCUE` receipt |
| Advanced services in a region with licensing | `HUNTER_INDUSTRY_OBSERVED` from an actual funded sale of a reviewed Hunter item/material, or completion of a reserved, paid Hunter manufacturing commission |

The staffing adapter verifies the actual living native profile and profession. Association workers need the existing high morality/reliability aptitude; instructors need level 15, discipline 65 and reliability 65; research and medical specialists have corresponding aptitude checks. A qualified original NPC may choose early Association work after an actual successful native field operation through the existing autonomous career owner. This choice neither grants past success nor schedules a guaranteed future outcome.

The academy still needs an actual available local instructor. Regional authorization alone does not create a teacher or waive fatigue, injury, location, qualification, curriculum or tuition checks. Both NPC mentoring/paid lessons and player enrollment/examinations use the availability guard. Withdrawal remains available for an existing enrollment. Earned certificates and existing biographies are preserved.

The first regional industry receipt is captured only after the original market custody and funded payment commit, or after the paid production order becomes ready. A quote, listing, unfinanced offer, canceled order or repeated purchase cannot unlock it. The receipt retains the original lot/order source identity privately and the actual producer region; a transaction in one country does not unlock another. A stable regional receipt identity prevents subsequent trades, including same-tick pending observations, from filling the history archive with repeated milestones. Generic `MARKET_TRADE_OBSERVED` receipts are deliberately insufficient because ordinary coal, goods and civilian commerce already use that channel.

The history survives the native Society save/load together with the frozen founding record. Institutions do not regress merely because a worker is temporarily busy, injured or unavailable; each operation still checks its current staff separately. Source observations retain their actual date and replay protection. Generated historical context is separately labeled backstory and cannot replace a committed operation.

## Concrete service boundaries

Policy version 1 treats explicitly reviewed **B-grade and higher finished Hunter weapons, armor, artifacts, components, runestones and refined ingots** as advanced regional products. The exact existing `EquipmentMarketValue` catalogue determines classification. Item-name guesses and arbitrary third-party items do not acquire new restrictions.

`CommerceService` enforces the boundary before a new listing, funded fixed purchase, auction bid, private Hunter purchase, or applicable paid crafting/enchantment/repair commission mutates custody or money. The same new-listing guard applies to ordinary autonomous relisting of reviewed advanced Hunter equipment. Existing auction settlements, claimed items, cancellation, refunds, seller proceeds and already accepted work remain serviceable.

Unprocessed ores/raw materials, E–C reviewed products and ordinary supplies/trade remain usable. Native personal crafting, discovery, extraction and equipment use remain governed by their native owners. This integration governs the addon’s existing regional Hunter commerce/services; it does not claim to control every independent third-party workstation or market UI.

The existing Hunter Association council waits for formal organization. Advanced paid Hunter intelligence brokers wait for advanced regional service availability. These are Hunter institutions. Ordinary civilian government, physical buildings, transport, roads, city services, shops, medical services and civil law records remain with their existing owners and behavior.

## Verification and scope

`EraInstitutionAvailabilityTest` and `EraHunterIndustryTest` provide nine focused tests covering the four initial contexts, legacy behavior, regional scoping, codec round trips, replay rejection, exclusion of rumors/private evidence/backstory/civilian trades, deterministic age bounds and the reviewed equipment boundary.

`EraInstitutionNativeGameTests` supplies three controlled fixtures on the actual native Society owner:

- Provisional registration with a deliberately absent awakening witness, ordinary legal Gate authorization, unchanged history and preserved suspension handling.
- An actual qualified office assignment followed by the native clear-accounting transaction, then actual instructor admission and one paid native lesson without currency creation.
- Actual funded civilian and Hunter-item sales through the commerce owner, rejection before item removal, regional unlock, duplicate rejection, advanced listing and the native save/load codec.

These fixtures exercise production owner seams and mutation rules. They do not claim to be a fresh-world generation run, a combat playthrough, or a rendered user acceptance session. The separate earned-dungeon route fixture and fresh founding tests cover those other boundaries. Full production compilation and native test execution remain part of the combined integration gate; the focused nine-test suite has also been run with the pinned mapped native dependency classpath.

Implementation references: [frozen policy](../addon/src/main/java/com/huntersandgates/society/generation/EraFoundingPolicy.java), [derived regional availability](../addon/src/main/java/com/huntersandgates/society/civic/EraInstitutionAvailability.java), [Civic owner](../addon/src/main/java/com/huntersandgates/society/civic/CivicService.java), [Life owner](../addon/src/main/java/com/huntersandgates/society/life/LifeService.java), [reviewed Hunter commerce boundary](../addon/src/main/java/com/huntersandgates/society/commerce/EraHunterIndustry.java), [committed history capture](../addon/src/main/java/com/huntersandgates/history/NativeChronicleRuntime.java), and [native acceptance fixtures](../addon/src/gameTest/java/com/huntersandgates/test/EraInstitutionNativeGameTests.java).
