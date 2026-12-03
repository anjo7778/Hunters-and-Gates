# Hunter Network interface overhaul

Approved direction: retain the dark civic theme, replace the generic record
browser with task-specific applications, and use clear, high-resolution
typography without changing the global Minecraft font or requiring a
third-party text engine.

## Revision 1 — native typography, navigation and transaction forms

This source candidate adds three namespaced TrueType providers to the addon:
Inter for ordinary civic text, Rajdhani SemiBold for power settings headings,
and Orbitron for public rank labels. Society, Countries, Tablet, Power
Settings and the optional native tablet frame use the scoped body font. The
providers use 4x oversampling and a vanilla reference fallback. The native
Minecraft font object and HUD/chat/resource-pack defaults are not replaced.
The original font remains available when a custom font set is absent.
The unmodified upstream font files and OFL-1.1 notices are pinned to
google/fonts commit 659809eda7ec80537c26fcc286990c183a71dab0; the asset
manifest records individual SHA-256 hashes, license evidence and attribution.
Release packaging verifies the font binaries, provider definitions and
notices instead of bypassing the existing asset permission checks.
Inter and Orbitron are variable font files using their default face; actual
glyph loading, metrics, scale and appearance still require rendered testing.
No Modern UI or Caxton dependency is introduced.

Wide Society screens use a persistent left rail and a separate record
inspector; compact screens keep balanced native tab navigation. All nine
existing Society pages retain the server pagination, search, permissions,
current revision and action identifiers. Each has its own section title,
search prompt, inspector title, contextual help and category identity.
The existing Society page remains the combined overview/guild directory in
this revision, not a second new dashboard backend. Recognize provider,
contract, order, insurance, department and outbreak categories from
projected record types/actions, without revealing hidden colony strengths.
No new prices, guilds, statistics, licenses, records or rewards are invented.

Remove the persistent shared action value field. Actions that require a
price, duration, name, recipe, selection, tournament rules or UUID now open a
dedicated native form. Starting an auction and accepting a service quote
require explicit confirmation. The exact service offer terms are shown in
the contract review, with additional detail pages if needed. Closing a form
sends no request; input cannot leak into an unrelated action. The original
SocietyScreen is restored before its authenticated request is submitted, so
the existing server response and stale-revision checks retain authority.
Direct actions that do not consume a value send an empty value. The native
server remains the authority for price, materials, permission, quote expiry,
eligibility and every transaction. Client validation is only syntactic.
Original native Hub remains accessible.

The candidate includes geometry, action-form and page-profile unit tests,
plus updated rendered client steps exercising real native widget interaction
for arena creation, tournament creation, held-item escrow and insurance
acceptance. The original server-side assertions remain, including a second
zero-charge assertion while the contract review is open. The rendered test
also checks that the three custom font sets were loaded. No test results are
claimed until exact-source workflows actually finish. Inspect captured
screens at ordinary and desktop GUI scales, including long Unicode names,
text wrapping, button hitboxes, quote expiry, cancellation, fallback and
resize, before promotion.

## Workstream and completion requirements

| Stage | Scope | Revision 1 status |
|---|---|---|
| UI.1 | Native typography, adaptive layout, shared navigation and components | Initial source implementation; native/rendered verification pending |
| UI.2 | Dedicated overview, notification and alert dashboard | Existing public metrics retained; dedicated dashboard/alerts pending |
| UI.3 | Society and guild administration | Contextual directory; dedicated personnel, finances, logistics, diplomacy and officer workflows pending |
| UI.4 | Hunter dossiers and rankings | Contextual directory and rank typography; portraits and dedicated disclosed profile/ranking layouts pending |
| UI.5 | Academies | Contextual directory; dedicated course, exam, enrollment, mentor and certification workflows pending |
| UI.6 | Market | Dedicated auction/bid forms; item previews, inventory/price comparisons, transaction tabs pending |
| UI.7 | Services | Dedicated action forms and quote review; specialist catalog, equipment/material previews and individual contracts/history screens pending |
| UI.8 | Association | Dedicated contextual categories for emergency and departments; actual map/command center and operation details pending |
| UI.9 | News and history | Contextual report directory; dedicated article, archive and event timeline layout pending |
| UI.10 | Policies | Existing authenticated actions, scoped inputs; law/owner settings separation and country-aware policy layout pending |
| UI.11 | Tournaments | Dedicated creation/funding inputs; full interactive bracket/arena/spectator views pending |
| UI.12 | Tablet, phone and native UI unification | Scoped civic tablet/frame typography; remaining native subpages, HUD/skill interfaces and future Roboto/Noto Sans phone/dialogue typography pending |
| UI.13 | Native and rendered verification, accessibility and polish | Acceptance additions committed; actual runs and review pending |

Each later stage must reuse authoritative gameplay services, not create
parallel data stores, bypass native rights, infer undisclosed power or rank,
or fabricate physical facilities. Implement only supported actions; label
unsupported or planned features honestly. Do not mark the full UI overhaul
complete until all stage-specific implementation and acceptance gates are
satisfied. Do not publish or change the installed modpack pin based on
an unverified development branch.

## Revision 2 — source-classified subdirectories

Each of the nine applications now has typed sections derived from the
authoritative row producer, not guessed from titles or client-visible
strings. Society has overview, guilds and offices; Hunters has independent
and guild-member directories; Academies has institutions and a fallback
training guide; Market has auctions, warehouse and payments; Services has
specialists, work orders, contracts and insurance; Association has licenses,
departments, cases, councils and emergencies; News has reports, standings,
challenges, memorials and outbreaks; Policies has world settings, national
laws and recognition; Tournaments has events, venues, bouts, standings and
organizer management. Existing record projection, ordering, confidentiality
and native actions remain authoritative. No new data or functionality is
inferred from a page title. Academies do not gain an enrollment system and
tournament bouts remain record rows, not an interactive bracket.

The existing request packet accepts the read-only browse verb (section key
in target, search text in value). Validate a section against its page;
invalid choices leave the previous selection unchanged. Classify after
access-checked projection, filter the full list before slicing 20 records
per page, and preserve the current selection after native actions. Existing
read/filter semantics remain compatible; the legacy filter resets to All.
Each UI browse supplies its actual selected section and applied query.
The tablet home explicitly requests all public news. A genuine pending
service quote is pinned ahead of the filtered records, and a newly issued
quote returns page zero even when requested on a later page. It is still
bound to its real customer and expiry. The UI renders category controls in
the body when space permits, otherwise a compact native section picker.
No change to persistent world format or network payload layout.

Add unit coverage for source classification, misleading titles, sections
and quote filtering; extend native privacy, quote, contract and payment
tests and rendered insurance section selection. Also preserve the existing
optional venue name. Source-level candidate; exact-source native/rendered
verification remains required. First revision CI listing was empty when
checked, so no previous full build success is claimed. This continues the
dedicated tab organization, but detailed cards, physical facility routing,
full bracket/market previews, emergency map, actual enrollment and
news/archive layouts still need their separate milestones.

Local standalone OpenJDK 21 verification compiled SocietyDirectory,
SocietyView, CivicLayout, CivicTabs, SocietyNavigation and SocietyPageLayout.
The tested directory, navigation and page layout Git blob hashes match the
candidate sources. A standalone assertion harness passed source-category
classification, misleading names, whole-list filtering, pending quote
visibility, cross-page rejection, bounded Unicode case normalization and
191,754 page/viewport combinations (1,725,786 navigation bounds checks).
This is not a NeoForge build, a native transaction test, or rendered evidence.
The new JUnit and native/client test source is included for CI verification.

## Revision 3 — authoritative commerce previews and review workflow

The first candidate's build-and-test and four city jobs passed in
[46937735611](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46937735611).
The rendered client loaded the three custom font sets and captured the
Society overview, Hunters, Academies and Association before stopping at
"open dedicated arena form". The rendered helper assumed every visible
action immediately submitted a request; it erroneously called societyScreen()
after a modal replaced that screen. Retain the native widget and transaction
checks and verify that a review instead opens for the exact parent, record
and action without a pending request. The subsequent confirm still must
receive a real applied reply and pass the existing server assertion.
The old run did not complete; no complete visual acceptance is claimed.
The second revision has no reported CI run at this check.

The Market now receives a typed read-only preview of the actual visible
auction or the customer's own collectable warehouse lot. Decode at most
the twenty already authorized/paginated records and recheck live ownership
or auction status. Transfer only a bounded registry ID, count, damage and
maximum damage, never the native serialized stack, arbitrary components,
inventory NBT, private owner UUID or an item entitlement. Render a default
local stack as a type icon, and show the actual recorded count and remaining
durability separately. Invalid or unrecognized types fall back to the
ordinary record art. The exact escrowed stack remains in the server's native
commerce ledger; this is not a complete component/enchantment/rarity or
3D-model preview, nor an independent market.

Work orders now carry completed/required days for a conserved progress bar.
Specialist cards carry the actual public profession, while the existing
authenticated action buttons still indicate offered capabilities. Service
quotes carry the server-issued fee and days, and relevant held input and
off-hand snapshots for repair, enchant and brewing; crafting quotes carry a
recipe result preview. Insurance and non-item services do not disclose
unrelated held items. A held/off-hand preview describes what was present
when quoted, not a promise to consume that full count. Existing quote text,
inventory revalidation, current pricing, exact material checks, expiry,
escrow, revision and ownership rules still determine the actual outcome.
No new provider, quote, recipe or native inventory authority is created.

The action review uses these values and the native item-type icon, with
paged details. Canceling the review submits no request. Tests now include a
real rendered contract-review capture, cancel/reopen before charging, and
actual diamond-sword type/count/wear from escrow. The capture recognizer
accepts the real action screen, while existing capture checks remain.
Native tests check bounded card wire round trips, impossible condition,
exact quote terms and warehouse visibility. The row codec is version 2:
a matching client and server addon are required, with unchanged existing
page ordinals and request IDs. No saved-world schema changes.

Local OpenJDK 21 compiled SocietyView.java (exact tested blob
2ea2b245645914c78c744eec94073510366f191f); the standalone harness passed
537 assertions for item condition, work ranges, quote constraints, invalid
values and immutable row replacement. The full changed native integration,
network and client sources still require exact-pack CI. This is not a
complete UI.6/UI.7 acceptance or an installed pack release. Dedicated Hunter
dossiers, tournament brackets, geographic incident command center, advanced
academy and specialist workflows, actual service ingredient/output details,
and the other documented UI stages remain open.

## Revision 4 — disclosed Hunter dossiers and witnessed incident command

Add dedicated, read-only native detail screens reached from Hunter and
outbreak cards. A Hunter dossier shows the existing publicly projected
rank, career, specialty, affiliation and routine, alongside the
Association's disclosed country, license, title and recorded raids,
rescues and discoveries. A single-identity public-profile helper uses
the same concealment and registration checks and fields as the existing
public roster, without its top-N presentation limit. A visible Hunter
without a published registration has unavailable achievement counters,
not invented zero achievements. Concealed identities remain excluded.
Do not include private potential, System levels, hidden powers, private
wallets, broker-only history, or undisclosed biographies. Existing
owner-authorized row details and native actions are retained.

The Association and News outbreak records receive the existing reported
phase, assessed severity (1–6, not a Hunter rank), actual breach origin,
witnessed-area count, confirmed losses, cumulative Hunter deployments
and report day. The incident screen includes a summary and north-up
coordinate schematic plotting the original breach and up to 64 sorted
witnessed region centers, labeled with the displayed/total count. An
undetected incident does not produce markers. No unobserved colony
coordinates, hidden population, inferred terrain, borders, live troop
positions or fabricated coverage are sent. This is an observation map,
not a terrain map, a live tactical command interface or new dispatch
authority. It opens and closes locally without a transaction request.

The bounded presentation codec is now version 3, retaining the same
page ordinals and request identities; matching addon builds are
required. New tests check the disclosed profile against the actual
registration, concealment, private-value exclusion and typed packet
round-trips. Rendered test steps open a real public dossier and the
existing native breach fixture's summary/map. The map model handles
empty, nearby and extreme-coordinate samples. Local OpenJDK 21 compiled
the exact SocietyView (4793d6792948521d9ce97d17b23919f16a0951cc)
and IncidentMapLayout (4541bf496e9d549d4dc6cf7afc3ca6abb0a902f2)
blobs; a standalone harness passed 36,551 assertions covering record
bounds, immutable markers, duplicate rejection, unavailable counts
and viewport geometry. This is domain/layout evidence only, not
successful native or rendered execution.

At the start of this revision, revision 1 compatibility CI was green
(46939819397), revision 2's build workflow was canceled, and revision 3's
build/ordinary-client jobs in 46948979282 were queued while two city jobs
were running. The next branch push may supersede that run. Full
exact-source verification remains required. Portraits, complete public
career histories, dedicated guild administration, actual tournament
brackets, advanced academy and service flows, terrain-map integration,
remaining device fonts and rendered polish remain open.

## Revision 5 — tournament brackets and guild management

Tournament event rows now carry the bounded public view of their actual
native event: enrollment status, effective rank ceiling, entered names,
recorded round/slot positions, actual winner side, observed outcome and
contested flag, and champion if declared. Use the existing public-name
disclosure seam for each participant. Anonymous labels cannot change the
winning side. No concealed entrant UUIDs, true ranks, hidden abilities,
or new rewards are transmitted. Enrollment shows the actual entrants
without generating a bracket. After the server starts an event, the
viewer shows only recorded matches; a future position is explicitly
waiting for the prior round, or undrawn if cancelled. It does not invent
a draw, simulate a bout, change tournament state or bypass native entry
requirements. Finished draws have no invented champion; byes and
uncontested results remain distinguished.

The dedicated event screen supports entrant browsing, round navigation,
and paging. On wide displays a pair of feeder bouts connects to the next
round's recorded or undrawn slot; compact displays show a single round.
The snapshot is the last authorized directory response, not a streaming
live scoreboard; refresh the directory for updated results. The
ordinary native entry, organizer, spectator and settlement actions
remain on the event card.

Guild rows are enriched only after authorization and pagination. A
dedicated Overview / Personnel / Regional offices screen presents
recorded leadership, political outcome, disclosed active registered NPC
members and funded/suspended offices. Actual native guild ownership
(not world-owner privilege alone) controls the treasury projection,
management grade fields and office-close control. Concealed members do
not appear even in the new guild view. The public roster is explicitly
not an exhaustive private or unregistered membership list. The ordinary
guild directory no longer emits an explicitly concealed leader name.
Owner office creation/closure and eligible business sponsorship reuse
the existing native authenticated actions; closing an office has a
separate confirmation. No new treasury, hire, dismissal, promotion,
salary, procurement or officer-assignment authority is created.
The existing native Hub retains its operational controls.

The bounded row protocol advances to 4. All existing page ordinals and
request shapes stay unchanged; install matching client/server builds.
Test sources add guild owner versus stranger checks using the real native
treasury and a paid office; comparison of the projected champion and
winner side with a real native knockout; concealment of the winning
identity; full typed codec round trips; and rendered navigation to the
actual enrollment list. The rendered capture harness accepts the new
screens while retaining the original server-side mutation checks.
Completed and multi-round rendered gameplay evidence is still required.

Local OpenJDK 21 compiled the exact candidate SocietyView.java blob
891f2633fcc3dcb33c3990176166d61b0346cb20 and TournamentBracketLayout.java
blob 3778d358167e9b72b64eea32fd84a1d73b9314fc. A standalone harness passed
517,573 assertions over sizes 2–32, recorded advancement, identical
anonymous labels, draws, malformed rounds, immutable snapshots,
owner-only field constraints, and layout slices from 120 x 160 through
1000 x 720 logical pixels. This is model/layout verification, not native
Minecraft compilation or rendered verification. The previous revision 3
run was superseded; revision 4 CI was queued/pending when inspected.
Do not weaken the native or rendered checks or change the active pack
pin merely to avoid the queue. Dedicated academy enrollment/exams,
articles/archives, deeper authorized guild administration, remaining
device typography, full visual acceptance and other open milestones
still require work.

## Revision 6 — academies, article reader and tournament regression repair

The Academy directory now offers a permanent training guide, and real
academy rows carry a bounded view of listed instructor specialties,
mentored NPCs and completed lessons. The new overview and paged
instructor screen use existing LifeState and native profiles. Both
academy surfaces check current native residence and concealment;
instructors who moved abroad are omitted before the biography sweep.
Only the actual integrated world owner receives assignment targets.
The owner selects an existing listed instructor and enters one exact,
unambiguous NPC name. The server rechecks owner rights, life status,
academy membership, residence, disclosure, canonical status, and
the existing mentor service's experience, availability, specialty and
capacity rules. This is a native NPC mentorship assignment, not a player
enrollment, lesson completion, exam, certification or XP reward.
Actual paid lessons retain their existing native tuition, fatigue and
work-time conditions. No new academy population or curriculum ledger.

News report and memorial rows now carry a bounded article projection.
Reports retain the existing publication-day, region, topic, anonymous
at-publication flag, verification status and published text (ordinary
safe text normalization only). Sort the archives by society day,
preserving reverse publication order for ties. The read-only article
screen supports paging long text and browsing previous/next articles
on the currently authorized directory page. Use directory search and
pagination for older records. Memorials are labeled recorded memorials,
not new verified event claims. Existing published material is not
retroactively rewritten by this presentation change. No private subject
UUID or generated news narrative is introduced.

The bounded card codec advances to protocol version 5. Matching addon
versions are required; no persistent world schema change. Add native
and unit tests for current instructor visibility, forged foreign
assignments, real lesson counts, bounded reading layouts, original
report text, chronology, anonymity and wire round trips. Rendered
fixtures exercise native instructor selection and mentor assignment
through real authenticated widgets without free tuition or progression,
and the original unverified article. Actual native and rendered
execution of Revision 6 remains pending.

Revision 5 PR integration run 46954344284 (merge candidate
fab92364fc64fa43603dedcb99301fb955e6890d) compiled successfully; its
322 unit tests passed and 435 of 436 native GameTests passed, without
skips. The compatibility workflow 46954344439 passed. The one native
failure is the new concealment assertion in
nativePairKnockoutKeepsLoserAliveAndProtectsBystanders, confirmed by
the archived gametest-results.xml (artifact 15648300319). Both original
combat fixtures use the display name "HG combat fixture". The prior
assertion incorrectly required that name to disappear from the whole
bracket when only the winner was concealed. Replace the string-wide
check with identity/side-specific assertions: verify the concealment
actually changed; the winner becomes Anonymous Hunter in the correct
slot; the still-public opponent retains their original label; exactly
one entrant is anonymous; the winner UUID is not projected. Existing
physical knockout, conservation, medical recovery and standings
assertions remain. The corrected native case must still pass in CI.

Standalone OpenJDK 21 reran the exact candidate SocietyView.java
(59afff97b9b115e10d060ec4f3e6895a90e7fb22) and ReadingLayout.java
(1935a7be0671262b63c94e66dd9c37859131dd6d) harness: 299,723 assertions
passed. Retain JUnit coverage for the same model and layout.
This does not substitute for native compilation or actual rendered
client verification. Remaining work includes player training/exams,
full guild administration, more complete market previews, terrain
maps, device typography/unification, and end-to-end visual acceptance.
No release or installed pack pin has changed. Prefer letting the next
candidate's full CI finish before superseding it with more revisions.

## Revision 7 follow-up — compact academy and article accessibility

Keep the Revision 6 verification candidate intact. In a separate follow-up,
academy cards below 290 logical pixels stack the existing assignment
control under the specialty, rather than reserving almost the entire
specialty column. Compact academy overview metrics become wrapped reading
content, not three unreadable tiny metric cards. Shorter navigation labels
retain full tooltips. News article text repeats its actual publication
status, date and topic in the pageable reader, so truncation in the header
does not hide whether a report is unverified or anonymous at publication.
No new authority, data, packet schema, costs, or enrollment logic.

Standalone OpenJDK 21 compiled AcademyInstructorLayout (blob
dc6d6c23478d9237f3ccca8d0a24cdaef901986c) with the unchanged ReadingLayout
(blob 1935a7be0671262b63c94e66dd9c37859131dd6d). A standalone harness passed
3,954,217 assertions across widths 120–680 and heights 160–1078,
including empty and 32-instructor pages, card and action bounds and
specialty separation. Matching JUnit coverage is included. Actual
NeoForge compilation, font metrics, tooltips, native transactions and
rendered screenshots still require verification; do not count this as
full UI.13 or release the candidate based on these checks.

## Revision 8 follow-up — review safety and complete guild record reading

The transaction modal now derives all controls from a bounded logical-pixel
layout. If the viewport cannot contain the review terms and controls it is
cancel-only (or Escape at extremely small sizes). A direct submit also
checks the ready layout; it cannot use the hidden stale input while too
small. The unsubmitted value survives reinitialization and the full record
title and input prompt are available in paged review text. No change to
server authority, fees, quote expiry or network fields. Extend actual
rendered client test source to resize auction drafts and insurance reviews,
preserving the exact unsubmitted amount and zero-charge server assertion.

Guild Overview, Personnel and Regional offices use the shared reading
paginator with fixed control areas. Narrow views show wrapped statistics
and separate member rank and grade. The offices tab has explicit office
selection independent of detail pagination, preserving the full native
office name, funding state and recruitment text. Existing authorized
actions and ownership boundaries remain unchanged.

OpenJDK 21 locally compiled the exact Revision 7 AcademyInstructorLayout
and ReadingLayout blobs and repeated 3,954,217 standalone assertions.
The new SocietyReviewLayout (a2a719b106449767b6cb6e9466f1fa4d09a49b1b)
and GuildPanelLayout (15fe61e769196e23eae76d3b9b29bc93449239bc) passed
1,020,759 and 5,717,441 additional standalone geometry and pagination
assertions respectively. These are not native compilation or rendered
gameplay. Add JUnit regression tests and preserve the previous acceptance
checks. Revision 6 CI was still queued when checked; keep that candidate
unchanged. Follow-up branch only, no merge, release or pack pin change.

## Revision 9 follow-up — dedicated public dashboard and processing notices

Open a read-only dashboard from the native "society" summary row. The
Overview tab reads only the public summary rows in the last authorized
response, with six count tiles when all expected counts and enough
logical pixels are available. Compact layouts retain the complete wrapped
source text. Aggregate native identities are not a list of disclosed
Hunter profiles. Notices show the actual public work backlog and any
registry-capacity notice in the same snapshot. Absent or filtered records
are unavailable, not evidence of zero incidents or zero unread messages.
This is not a live emergency feed, personal inbox or new background
notification engine. Existing Association and News remain authoritative
for incident reports and recorded events. Duplicate or unexpected summary
records do not produce invented count tiles. Closing the screen sends no
request; return to the directory and refresh for current data.

Add source-level JUnit coverage and actual rendered-client test steps for
the received dashboard and its processing notices, verifying read-only
navigation and retaining existing transaction acceptance checks. No
network packet, server permission, saved-world or release changes.

Independent local OpenJDK 21 harness actually compiled SocietyOverviewData
(blob 8c88aa71d6df57f5e5cfd1477fa748918e660309) and ReadingLayout
(blob 1935a7be0671262b63c94e66dd9c37859131dd6d), passing 1,493,228
assertions on selection, exact counts, missing records and pagination.
The same harness independently compiled the exact saved Revision 7 and 8
layout blobs, passing 2,288,047 academy, 63,536 transaction review and
4,340,814 guild layout assertions. These are standalone source checks,
not native client/server builds or screenshots. Revision 6 compatibility
run 46958856390 completed successfully; full addon run 46958856282
remains queued at the time of this check. Keep the follow-up branch
separate until verification can proceed. No merge or Test Studio update.

## Revision 10 follow-up — native market inspection and comparison

Add a read-only item inspection screen reached from actual typed Market
previews. The selected item retains its exact projected registry type,
count, damage, maximum durability, and original native directory lines.
Known auction terms are parsed only from the exact existing reserve,
funded bid and close-day projection. Unknown terms remain source text;
a collectable warehouse lot is not a priced listing. Same-type items
appear first among the other previews in the same authorized page,
without changing server pagination or suggesting a best purchase.
Wide screens show side-by-side type icons, quantity, condition and
reserve/bid summaries; compact screens retain wrapped, paged records.
The comparison explicitly distinguishes different quantities, item
types, unknown components, and auction lot totals from final prices.
No arbitrary item components, private inventory, enchantments, damage
statistics or rarity are inferred. Bidding, cancellation and collection
continue through the native directory controls; inspection and comparison
send no packets, charge nothing and never construct an entitled stack.

Standalone OpenJDK 21 compiled MarketInspectionData (exact Git blob
9515f43de5b503576f33099e5cc3d57d84e2532a) and ReadingLayout (exact blob
1935a7be0671262b63c94e66dd9c37859131dd6d). A local harness passed
2,984,877 assertions, including real-format auction term parsing,
ambiguous and duplicate records, actual condition, item type preference,
and compact/wide pagination. Add matching JUnit regression source.
The rendered-client fixture now opens the actual damaged sword auction,
inspects its exact reserve and type, enters comparison, returns to the
directory, and repeats the existing native escrow/wallet conservation
assertion. Actual two-item rendered comparison evidence and full native
client/server verification remain pending. No new network or saved-world
schema, merge, publication, or installed pack pin change. Revision 6
compatibility was successful and the full addon run remained queued
when checked; preserve that verification candidate.

## Revision 11 — completed Revision 6 CI audit and return-transition repair

Revision 6 exact-source PR workflow 46958856282 completed. The build
job 143741027624 passed compilation, unit tests, all 438 required native
integration tests, and all 282 required tests in the optional-Society-
absent native suite. All four city jobs succeeded. Compatibility run
46958856390 succeeded. The rendered-client job 143741028222 failed at
"open shared settings for after arena inspection society": the native
pause screen was null when the test attempted to click its widget.
The log records successful native academy assignment, Association
registration, real tournament arena construction and actual arena
screenshot before the failure. The exact cause of screen closure is not
proven; the test did not previously wait for the client to consume the
server's return teleport after the arena observation-platform visit.

Add a test-only bounded return observer: require a living client player
at the actual arena center, on the ground, with no open screen and no
active or queued native cinematic. Require these observations to remain
true for ten client ticks and at least four rendered world frames.
A server task completing alone is no longer sufficient to open the next
menu. Keep the original two-minute step and twenty-minute total limits;
do not cancel cinematics, manipulate client position, grant test-only
gameplay acceptance, retry arbitrary actions, or relax any arena,
transaction, persistence or screenshot assertions. An unexpectedly
closed or replaced pause screen now fails with an explicit diagnostic
rather than a null dereference.

Revisions 7–10 and this correction form the next candidate for the
existing PR; the Revision 6 logs and artifacts remain available.
Native compilation and end-to-end verification of the new exact head
are still required. No release, merge to main or installed pack update
is authorized by these source changes alone.

## Revision 12 follow-up — native visible equipment metadata

The already authorized, paginated market lot previews and customer-only
service quote snapshots can now include Minecraft rarity, up to eight
visible applied enchantment lines, up to eight visible stored enchantment
lines, and up to twelve item component attribute modifiers. The native
enchantment component's tooltip routine respects its own tooltip flag;
do not call arbitrary item tooltip hooks or send arbitrary styled
components. Skip additional stored-enchantment details when the item
hides additional tooltips; if the whole tooltip is hidden, omit all
extended metadata. Attribute components must explicitly show their
tooltip; transmit only registry attribute identifier, equipment slot
group, operation and finite raw amount, without modifier identities.
Invalid or over-limit fields are omitted or marked limited. Metadata
projection failure falls back to the existing basic item preview.

The dedicated market inspection/comparison pager and action review show
this metadata without reconstructing enchanted or entitled stacks.
Minecraft rarity is not the custom Hunter equipment rank, and component
modifiers are not the player's final effective combat stats. Enchantment
text is the native visible tooltip wording in the server language.
No private inventory, arbitrary components, hidden tooltip text,
equipment rank guesses, lore or damage formulas are transmitted.
Existing transaction, quote and escrow authorities are unchanged.
The Society wire registrar advances from 5 to 6; matching client and
server addon builds are required. No saved-world schema changes.

Standalone OpenJDK 21 compiled ItemMetadata (exact tested Git blob
a9ecdea462e209c1a3bf906722d21cb4b1316671); 44,259 assertions passed
for the pure bounded metadata model. Add JUnit, malformed wire and
actual native sword/tooltip visibility tests, and extend the rendered
fixture to escrow an actual enchanted sword and inspect its visible
metadata. Native API integration and rendered checks have not yet run
for this follow-up. Revision 11 CI remains queued at the start of this
revision; keep the active PR candidate unchanged. No merge or release.

## Revision 13 follow-up — Association incident command center

The Association license and real typed crisis records now open a
dedicated read-only command center. The regional map plots the original
reported breach coordinates of the uniquely identified crisis cards in
the current authorized response; the selected origin is highlighted.
The selected incident's witness view fits its real reported origin
and bounded witnessed region centers. Previous/next incident controls
select an existing record even when map points overlap. The report
reader preserves phase, assessed severity, coordinates, displayed and
total witnessed areas, confirmed monster losses, cumulative Hunter
deployments, report day and the original public record text. No
undisclosed or owner-only experimental debug sightings are promoted to
crises. A missing or filtered report is not proof of no emergencies.
This is a north-up coordinate schematic of the last received directory
page, not a full world map, live unit positions, terrain, country borders,
an emergency notification service or a new dispatch authority. The
original individual incident detail and witness map remain available.
No packet format, saved-world data or gameplay permission changes.

Local OpenJDK 21 compiled the exact IncidentCommandData source (Git
blob 884d9db0223ede1c08d51fdce40a547ac3eeadf9) and ReadingLayout (blob
1935a7be0671262b63c94e66dd9c37859131dd6d). The standalone harness
passed 779,962 assertions across extreme block coordinates, overlapping
origins, duplicate and empty entries, focused/region projections and
compact report/legend geometry. Matching JUnit test source and actual
native rendered-client test steps retain the existing breach fixture,
check the selected record, and capture regional, witness and report
screens before the original confirmed-defeat check. Native compilation
and rendered verification of this follow-up remain pending. Revision
11 compatibility run 46975983085 succeeded; addon run 46975983145 was
still queued when inspected. Keep the active PR unchanged until that
run finishes. No release, merge or installed pack pin change.

## Revision 14 follow-up — live terrain, physical responders and dispatch

The integrated world owner can open Live operations for a detected
Association crisis. Every two seconds the client requests one bounded
server observation; no polling while a dispatch confirmation is open.
The server chooses the original breach or an existing witnessed region,
then samples an 11 x 11 grid of actual loaded overworld surface columns
(16-block spacing) with native surface type and height. Unloaded or
unreported cells remain blank; no chunk tickets, terrain generation,
undetected colony positions, inferred borders, or private inventory.
Terrain is a coarse sampled surface map, not a full-resolution terrain
scan. The original reported origin is a gold cross. Physical Hunter
markers use only the current native response roster, an actual loaded
Hunter entity, matching native profile, group and incident tags. No
historical deployments are presented as live units. Missing/stale
native roster observations are unavailable. Off-map responders are
listed by actual block coordinates, without names or UUIDs.

Owner-confirmed Request reinforcement queues one session-only request
for the actual native response callback, with an expiry and cooldown.
The server rechecks the authenticated integrated owner, living actor,
current policy revision, detected incident, active native response and
valid focus. Requests do not force load terrain or create free teams.
The existing native lawful coalition selector consumes the request,
retaining actual strength requirements, existing Hunter identities,
readiness, borders, loaded safe anchors and the 24-Hunter coalition cap.
The automatic SS+ response remains in place; a confirmed request may
attempt the same lawful under-strength reinforcement for lower native
ranks. The reported result is the number actually appended by that
reinforcement attempt, not a claim that combat or evacuation succeeded.
No arbitrary unit selection, recall, reward, forced clearance or
independent military ledger. Pending requests are not persisted or
automatically replayed after a response timeout or world restart.
Normal native Hunter movement, combat, injuries, completion, and
persistence remain authoritative. Public users retain the earlier
public incident summary and witnessed schematic; exact live operations
and dispatch are owner-only.

Protocol 7 adds a bounded live-operations card. The original public
crisis and directory packet fields remain unchanged; matching client
and server builds are required. Local OpenJDK 21 compiled the exact
EmergencyDispatchQueue blob 723dc81dcb509920e18919d7c9d93d203d8961cb and
IncidentOperationsView blob 75be2325af709512cc4d65c219073228992c45f7
against a minimal Card interface, and passed 251,033 standalone
assertions. This is not a NeoForge compilation. Add JUnit, native
authorization, loaded surface, actual lawful request consumption,
physical roster, bounded wire and rendered-client test sources.
Full native and rendered verification, including the positive owner
dispatch path in an integrated game, are still required. No release
or installed pack change. Preserve Revision 11's existing CI candidate.

## Revision 15 checkpoint — dispatch cancellation and retained terminal states

Revision 11 fully passed addon workflow 46975983145 and compatibility
workflow 46975983085. The actual client log records 2,558 checks and
321 screenshots; the native job records 438 and 282 required native
tests. Revisions 12–14 remain in draft PR #93; its compatibility workflow
46986338797 passed and full addon workflow 46986338791 remained queued
when inspected. This checkpoint preserves that active candidate.

An owner can now cancel a still-queued reinforcement command. Server
authorization and revision checks apply to cancellation just as to
dispatch. The queue changes only an unconsumed request; it cannot recall
an existing roster or undo a completed assignment. Cancellation respects
the existing cooldown; a stale observation does not erase the explicit
cancelled/expired state from the queue. The UI displays the appropriate
action, submits no mutation from automatic polling, and does not
automatically retry timed-out commands. Wire protocol 8 adds the
CANCELLED enum value at the end; use matching addon builds.

Local Java 21 compiled exact queue blob
0cb5c5e6f1ef69d24913ae136afdc645067e6163 and operations-view blob
becd95ccbaceb9766f9db7e386f342cf6d3a7aa2 against a minimal Card interface.
The previous harness plus cancellation/expiry checks passed 285,033
assertions. Native compilation, rendered validation and release remain
pending for this checkpoint. Do not replace an existing release.

### Rendered owner-command acceptance

Extend the disposable native escape scene with the pinned actual native
Incident constructor, observing its response context before any command.
The rendered client must open the real confirmation, dismiss it without
queuing a command, reopen it, and send the owner-authenticated request.
The server fixture must observe a queued or already-consumed command
from that packet; if still queued, it runs the existing native
ensureResponse callback. Require a genuine terminal DISPATCHED or
NO_ADDITIONAL_TEAM receipt, consistent with its actual added count, and
forbid cancellation/replay of that completed command. Capture the
confirmation and the actual result. This integrated fixture proves
owner request and native consumption; it does not manufacture eligible
Hunters to guarantee a successful additional assignment. The separate
native regional fixture retains the positive lawful additional-Hunter
assignment, closed-border exclusion, and actual loaded-body position
assertions. Both suites must pass before acceptance. Native compilation
and client execution of these new tests are pending.

The strict rendered evidence verifier now requires the four live
operations framebuffer captures, their actual screen identity, bounded
terrain counts, confirmation state, monotonically received sample ticks,
and a matching terminal native command receipt. Its synthetic Python
regression fixture tests missing owner authorization, false native
consumption, missing terrain, invalid confirmation, mismatched counts
and stale capture chronology. No existing verifier requirements are
removed. If the real scheduler has already consumed the request, the
rendered fixture leaves that scheduler's incident and clearance
lifecycle intact; only a fixture-driven native response is explicitly
settled by its test cleanup after confirmed death.

## Revision 16 — real receipt and independent survivor fixture isolation

Revision 15 rendered job 143858287513 reached the confirmed owner command,
actual native callback, terminal DISPATCHED receipt and all four live
operations captures. The retained original artifact 15666627151 records
one additional native assignment, six physical responders at command
consumption, and 36 real terrain samples; later captured roster snapshots
contained zero physical bodies. The full run correctly failed after
these steps: a native Hunter from the response scene killed the separate
Orc persistence fixture before save (NoSuchElementException in
MonsterClientProbe.beforeSave). This is not a completed rendered gate.

Replace the generic permanently protected serverFixture exemption for
the emergency callback with an explicit test-only exemption restricted
to actual native responder tags matching this one breach. Refresh the
live packet after the native callback and require a populated, in-bounds
responder map before capturing its receipt. After confirmed defeat, wait
for actual native resolution and clearance, end that precise exemption,
then observe the ordinary test-only background cleanup before starting
the independent survivor fixture. Do not disable combat, fabricate
responses, remove native profiles or change production dispatch logic.
Strengthen the strict framebuffer verifier to require positive physical
and in-map observations, actual settlement and scene isolation. The
original native combat, injury, save/rejoin, and verification deadlines
are unchanged.

New exact-source native and rendered verification remains necessary.
The older independent city gates and compatibility remain mandatory.

## Revision 17 checkpoint — exact individual reinforcement selection

The owner-only live operations view now exposes a bounded list of up to
12 real available native NPC reinforcement candidates in registered
guilds with lawful crossing and a loaded safe destination, only while
the observed incident is active, under strength and below the native
coalition cap. The projection is read-only and does not register a
country, force a chunk, reserve or assign a Hunter. The picker retains
the exact UUID across refreshed pages and has no automatic substitute
when the selected Hunter disappears or becomes unavailable. The server
validates the current eligible projection before accepting the command;
the original native callback rechecks readiness, membership, policy,
required power and capacity, appending at most the selected identity.
If that identity was independently assigned by the original native
chooser during consumption, its actual roster membership satisfies the
selected request. Automatic native responses are still independent.
No fabricated reward, profile, or historical assignment is created.
Protocol 9 includes the bounded candidate projection; existing automatic
dispatch requests retain their original value format.

Add pure queue/projection regression tests and a regional native test
for the exact selected lawful Hunter, stronger closed-border rejection
and no substitution. No active-team recall is implemented: the pinned
native mid-response release and recovery contract must be inspected
and verified before modifying an existing roster or clearing a native
profile. Cancellation still stops only unconsumed requests. Preserve
native clearance, injuries, historical participation, and settlement.
The separate Revision 16 CI run remains active; this checkpoint is not
a replacement of its candidate and requires its own verification.

### Combined Phase 2 integration candidate

Revision 17 standalone Java 21 verification passed 321,033 assertions
against exact queue and operations model Git blobs
47112f7dfcbf724bfc32064b43f3cd5817931e43 and
83a79d1eeb52183ae21832b13e5ae4afece04ee2. This is not native
compilation. Combine the Society checkpoint 865fd0e with current
main Phase 2 b0b7cce, preserving all non-overlapping leaf objects.
The six shared files are reconciled: disjoint rendered smoke and
settings changes; both native mixin sets; all 45 asset records and
their exact recorded hashes; appearance and three font notices in
the release allowlist; and both strict original asset and OFL checks.
No pack pin changes, no publication or main merge. The existing
alpha.6 source version is retained for this development candidate
only; a fresh coordinated version is required before publication.
Both parent histories are retained. Full combined build, native,
rendered, city and compatibility verification is mandatory.

## Revision 18 checkpoint — active native responder withdrawal

Inspect the user's previously uploaded exact pinned dependency
SLHS-1.0.11.jar: SHA-256
f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd
matches pack.lock.json. JDK 21 javap confirmed the actual native
GateBreakResponseManager releaseResponders method, historical roster,
responderHealthRatio and resolveIncident contracts, the 240-tick
native resolution linger, and HunterPresenceManager.clearProfile,
canMaterialize and isAmbientEligible. No donor bytecode is copied
into this repository. The native release method applies only after
clearance, so active withdrawal is a separate extension using the
actual presence owner and native settlement.

The integrated owner can confirm Recall team. The server freezes
only currently loaded, living, historically recorded response
identities, checking native profile, matching incident tags and
actual presence. On a native callback, revalidate each identity,
retain its exact measured native health ratio in the original
profile's additive NBT field, stop its combat target and release
the body through the actual HunterPresenceManager.clearProfile.
Remove only active membership; historical participation is retained.
No kill, injury, reward or clearance is fabricated by recall.
Unloaded or unverified profiles are not withdrawn. Automatic native
replacement teams remain possible.

Held Hunters remain reserved for debrief, not new assignments or
physical rematerialization. The native profile save/load extension
persists the hold; invalid markers remain quarantined and unavailable.
Reconstruct only held historical participants proved by the persistent
ecology ledger. At actual native clearance, supply measured health
to the original native injury and outcome calculation; let the
native delayed release end the hold. After a restart, a hold can also
end if persistent genuine native clearance exists and the original
native transient incident is absent. No early victory or double
settlement. The recall queue uses a separate short cooldown and
freezes exact identities; no new arrivals substitute for them.
Protocol 10 adds recallable and withdrawn counts and terminal statuses.

Add pure bounded queue/reservation tests and native actual-body,
authorization, recall, save/load, reconstruction, actual injury and
exactly-once settlement/release GameTest source. Full native
compilation, rendered recall controls, persistence and release gates
are still mandatory. This checkpoint is stacked on combined PR #109
and does not alter its active exact-source candidate or the pack pin.

### Revision 18 local checks and rendered acceptance

Actual OpenJDK 21 compilation of the exact pure model blobs
43290753e12d2df2ce16d2542258ee8ebb438b6a (EmergencyDispatchQueue),
3707209c279c2495ce5cde37017e84164c3cdc40 (WithdrawalReservation) and
17dd3187ab506fc5aed80dd17b09165e3e194cbf (IncidentOperationsView,
against the minimal Card interface) passed 379,033 assertions.
Capture native combat runtime before the original managed-presence
release as verified in the pinned native method signatures.
The rendered fixture retains the earlier populated dispatch receipt,
then submits a separate actual owner recall through its confirmation
controls. The native callback must withdraw a positive number of
living responders and preserve their debrief holds with the incident
still unresolved; the client must receive the matching native
withdrawal receipt. Extend the strict evidence verifier and synthetic
rejection tests with both new captures and owner/debrief proof.
These added tests are not claimed to have executed in Minecraft yet.


## Revision 19 — actual-client individual Hunter picker evidence

Stacked on exact Revision 18 source 6d77ab32f2bd96cf8dfce91f8514d617dad7b16a.
The rendered acceptance now opens the existing Hunter picker using the
actual mouse widget, verifies its bounded current candidate count and
initial exact selection (or genuine empty state), verifies the actual
targeted request control reflects selection availability, captures the
frame, returns to the same incident, and observes the untouched native
request queue before the existing generic dispatch and withdrawal tests.
The strict verifier requires the extra actual screen identity, candidate
count and selection/control consistency, plus the server observation;
negative synthetic tests reject altered evidence. No candidate identity
is exported to screenshot metadata. A naturally empty roster is allowed;
this read-only rendered check is not a substitute for the existing
positive native targeted-assignment GameTest or a positive populated
picker visual review. Existing dispatch, withdrawal, city, compatibility,
reconnect and evidence gates are retained. No production deployment logic,
release version, pack pins or active candidates are changed. Actual CI
execution and visual review are required.


## Revision 20 — persistent command feedback and stale controls

Keep the Revision 19 candidate and its CI intact. The live incident map
now exposes the last authenticated command acknowledgement separately from
the native queued/dispatched/withdrawn status. A successful targeted
submission returns to the live map. Rejections and response timeouts
open the pageable Details reader at the actual server reason or honest
unknown-outcome message. Later read-only polling cannot erase that
feedback. A timeout never triggers a mutation retry. Expired observations
immediately disable mutation controls, including during pending reads;
old responder counts are labelled as last samples. No packet, native
roster, authorization, lifecycle or release change.

The pure IncidentCommandFeedback model compiled with actual OpenJDK 21;
32,016 standalone assertions passed against blob
183c9b389672ecefbe997416513bcfb36bfc8641. Matching JUnit source and strict
rendered acknowledgement metadata checks are included; synthetic
negative cases reject fabricated/contradictory acknowledgement states.
The native client execution and visual geometry remain unverified.


## Revision 21 — direct, paginated individual Hunter roster

The individual reinforcement picker now shows native eligible identities as
numbered, directly clickable roster rows with rank/name, selection highlight
and complete tooltip. A compact 190-logical-pixel panel fits two rows;
larger panels show up to eight of the existing twelve candidates at once.
Page navigation never changes the selected UUID. Refreshes retain its exact
identity or show that the selection is no longer eligible; confirmation
returns to the page containing the exact selected Hunter. Stale or pending
observations disable direct selection and submission. There is no new
server authorization, candidate generation or protocol. Correct the generic
queued-cancellation acknowledgement so it applies to both command types.

Actual standalone OpenJDK 21 compilation and exhaustive geometry harness
passed 1,661,424 assertions over every height 190–1080, count 0–12,
requested page, row bounds, exact coverage, and invalid row requests.
The exact tested layout Git blob is 4f5260d52a01df8a9edf4a6801ce66e65f34329e.
JUnit coverage and rendered direct-row mouse interaction are authored;
strict framebuffer metadata includes bounded page/row/index consistency.
An actually empty native candidate list remains valid: no populated visual
or native Minecraft acceptance is claimed before the hosted run passes.
All prior candidates and test requirements remain intact. No release or
managed pack change.


## Revision 22 — require a populated native Hunter roster in rendered acceptance

Independent OpenJDK 21 compilation of the exact Revision 21 layout Git
blob 4f5260d52a01df8a9edf4a6801ce66e65f34329e passed 742,203 additional
geometry and page-coverage checks over every height 190–1080 and count
0–12, including clamped requests, row separation and all reachable indices.
This is independent pure-model verification, not a Minecraft run.

The client gate now requires at least two genuine currently eligible native
candidates. Use the actual projection; only if it contains fewer than two,
prepare a disposable native guild and three ordinary native profiles using
the same APIs as the regional GameTest, with the actual registered country.
No synthetic candidate packet, test-only authorization, forced assignment,
production policy changes or bypassed native geometry are used. Require the
real projection to contain at least two candidates after preparation, then
click a noninitial visible roster row, review the exact selection and dismiss
without submitting. Require a populated roster and separate targeted-review
frame with the actual READY state, plus the server observation that the native
queue was not touched. Cleanup of the optional disposable profiles is allowed
only if none acquired real assignments or outcomes; otherwise fail rather than
erase native history. The ordinary country registration is retained only in
the disposable test world, as in the regional fixture. Preserve the subsequent
generic dispatch/recall journey and independent native positive targeted
assignment GameTest. No changes to production command rules or the pack pin.
These client and evidence-verifier changes are authored, not executed; the
actual positive targeted command submission remains covered by the separate
native GameTest, not claimed by these local review captures. Keep all earlier
CI candidates intact and require full exact-source acceptance before merge.


## Revision 23 — fix the competing incident fixture after actual rendered failure

Revision 18 PR #115 addon workflow 46999039345 ran merged checkout
03b6889c90049d67467555a2677d2fd857dc0538. Build job 143886264007 passed
compilation, 450 required full native GameTests and 290 required optional-
Society-absent GameTests. Rendered job 143886264436 failed at the actual
owner recall callback. Downloaded original artifact 15671638666 and inspected
result.json, log and three checksum-verified frames. At sampled tick 6193,
five physical Hunters were shown on the map and all five were recall-eligible;
the prior generic command had a genuine NO_ADDITIONAL_TEAM receipt. Recall
confirmation was captured, but no positive withdrawal/debrief receipt
followed. The old failure did not record terminal queue state or both roster
sizes. The exact root cause is therefore not established.

The integrated-client fixture previously constructed a second native Incident
with the same UUID as the scheduler's actual incident. If a command was still
queued it could drive callbacks against that separate object. That competing
owner path is removed: inspect the pinned scheduler's existing INCIDENTS map
read-only, require actual roster identity to match the observed queue, and
wait for the real scheduler to consume both owner packets. After actual
confirmed defeat, require the scheduler's own settlement and all genuinely
recalled identities to leave the debrief reservation before the independent
survivor fixture. Retain positive physical count, withdrawal and injury
conservation requirements; the native GameTest still covers actual injury,
save/load, history and exactly-once settlement. The rendered verifier now
requires scheduler ownership and actual debrief release as separate flags.
Failure diagnostics include the terminal status, actual/current roster and
history counts and actual remaining recall eligibility. No timeout is relaxed,
no production recall logic or native schedule is changed, and no prior test
is declared passed based on a screenshot. Earlier candidates remain intact.
Exact-source native and rendered execution of this correction is pending.


## Independent follow-up — positive native market comparison evidence

Revision 17's successful rendered artifact 15673518711 contained the
market comparison screen with comparison_count=0. It did not establish
positive two-item comparison or the desktop side-by-side mode. The existing
model tests do cover the empty alternative and page-local privacy cases.
This isolated checkpoint stacks on Revision 23 without moving its head.
The disposable client fixture prepares a second marked, damaged diamond
sword, auctions it through the existing authenticated client form, filters
the actual native directory to both distinct escrow lots, and requires the
actual second identity, damage and reserve in both comparison captures.
It verifies the wide side-by-side resize, both exact original escrow
stacks and unchanged native gold before cancel/collect of the comparison
lot through real widgets. The first original auction remains untouched for
its existing actual save/rejoin/claim test. Strict required framebuffer
hashes, native receipt fields and negative verifier cases are added.
No production economy, transaction rules, release or pack pin changes.
Actual Minecraft execution is still required; this checkpoint does not
supply a new positive framebuffer or certify Revision 23's recall fix.


## Phone civic presentation — separate final-polish checkpoint

The inspected successful foundation artifact still used vanilla buttons and
bitmap text on its eight phone applications. This follow-up reuses the
already licensed scoped Inter typography and the existing CivicTheme native
button implementation, including exact selected-app highlighting, with
compact two-row app navigation and a desktop sidebar. The record panel,
scroll controls and footer are geometrically separated using actual logical
font height. Tiny viewports provide a safe resize/close fallback. The
regional map reuses the same font and chrome but still depicts only actual
saved city sites and direct horizontal guidance, not roads or schedules.
All original app labels, bound item/owner, read-only projections, quote
correlation, native market and wallet actions and save/rejoin tests remain.
No new assets, network protocol, or production service rules are added.

OpenJDK 21 independently compiled PhoneCivicLayout (exact Git blob
 e1843bcf6bdcc6887ffa78851ee23bf97254c45f): 20,351,604 standalone
geometry assertions passed at viewport samples every three pixels from
0–1920 by 0–1080, with font heights 9, 11, 16 and 32. Matching bounded
JUnit cases are authored. Require all eight actual app captures, desktop
and automatic GUI scale, the actual schematic site map, scoped font and
selected-tab proof. This checkpoint is stacked on the consolidated PR
#145 source; do not move its head, declare native acceptance, or replace
expanded Phase 7 app implementations based on this foundation-only polish.


## Final acceptance follow-up — deterministic native picker setup

Revision 23 exact merged checkout 2d6098b0744b649e1ddb3b75b5c194a7a024530e
passed 450 full and 290 optional-Society-absent GameTests and the actual
rendered-client job 143924214533 in workflow 47009748185. Downloaded artifact
15680693764 and independently checked all 332 screenshot hashes. The report
contains 2,903 passing checks, 12 real candidates, one added Hunter, six
physical responders withdrawn, no remaining physical responders on the
receipt, actual scheduler ownership, debrief release and scene isolation.
This supersedes the earlier single successful recall test with a real
scheduler-owned lifecycle proof, not an assertion of combined acceptance.

Combined PR #145 run 47018877913, rendered job 143955243766, failed at
prepare positive native Hunter candidate projection in merged checkout
88c064dbe3d951e519c5a7fa4b0dbcb9057ae21c. Original artifact 15681181376
has all 320 recorded screenshot hashes intact. The last live frame already
has five actual responders. The fixture added a reserve only after native
selection, but the production projection correctly rejects an already
sufficient roster, capacity exhaustion, blocked crossing or unavailable
landing. The failure did not capture power or the rejection reason, so
none of these individual causes is claimed proven.

Prepare the actual low-strength primary guild before tagging the escape,
using the same native guild/profile/recovery setup as the regional native
GameTest. Temporarily reserve background guild profiles only in this
throwaway integrated test world and restore their original recovery state
before the ordinary generic dispatch. Require native power recalculation,
measured initial strength below the actual pinned gate requirement, genuine
scheduler selection and at least two actual candidates. No mutation to
already selected responders, production eligibility, country policy,
response strength/capacity, queue, callback or scheduler. Retain the
primary unit's genuine history through native settlement and debrief;
remove optional reserve identities only if never assigned. Capture bounded
preflight evidence and reject missing isolation/restoration or insufficient
candidate evidence. Existing positive selection, review dismissal, actual
owner dispatch, physical withdrawal, injury conservation and debrief
release gates are unchanged. This is a candidate test-fixture correction,
not new verified gameplay. It stacks on the phone civic polish checkpoint;
require exact combined native/rendered and city verification before release.


## Dedicated service records and transaction review

The Services directory now opens a dedicated paged reader for actual specialist
providers, work orders, issued quotes, insurance and owner-scoped contracts.
It selects only a unique row of the current authenticated Services snapshot.
Details include the already projected quote costs, durations, item previews,
visible component metadata, actual work counts and recorded contract terms.
The separate Actions page contains only the native actions already offered
on that row. Direct actions launched from this reader receive a confirmation
review; existing directory controls remain unchanged. Stale local snapshot
selections cannot launch a new review. The native server retains all payment,
material, ownership, work and revision authority. Closing the reader or
review performs no mutation. Retainer is labelled recorded escrow, not a
promise of a refund. No new service, contract or inventory ledger is created.
The owner contract record is now typed (kind, status, end day, unused retainer)
from the existing customer-filtered CommerceService projection, with no
counterparty identity or private profile payload. The wire protocol advances
to 11; matching client and server addon versions are required. No saved-world
schema change. Typed codec round-trip coverage and unit tests for exact row
selection, duplicates, stale snapshots and invalid terms are authored. Client
acceptance additionally opens the real insurance quote and purchased contract,
reads both action panels, dismisses a real contract cancellation review, and
checks exact native terms and wallet conservation. Native compilation and
actual rendered execution remain pending. No release or pack pin change.

Independent local verification used the SHA256-verified compiled Revision 23
addon artifact (workflow artifact 15678987394) as the classpath. Exact Git
blobs 253c07c7dd1f3d50977d84e27f3fdecd44d1e5d5 (SocietyView.java) and
d5560950542345ea4bf5dcc6d77ae942724f18f5 (ServiceRecordData.java) compiled
with OpenJDK 21; the standalone selection and typed-contract harness passed
573 assertions, covering all supported kinds, healthy Services-only scope,
foreign/duplicate/stale records, actual offered actions, all contract kinds
and states, and negative/null terms. This is real local model compilation
against a prior addon, not full native source compilation or GUI execution.


## Personal academy practical qualification and certificates

Player academy courses are now an actual authenticated workflow rather than a
placeholder. The three sequential qualifications use 1, 3 and 5 *new*
Association-recorded, disclosed native gate clears respectively. A living,
awakened, actively licensed player must be in their registered Overworld
region with a currently available published instructor to enroll or take an
exam. Concealed/unrecorded clears do not count. The server captures the actual
counter at enrollment; no retrospective credit, client-submitted count, rank,
XP, power, gold or tuition is invented. Examination certifies the practical
record, not a simulated fighting technique or a new native power unlock.
Withdrawal preserves earned certificates and a future course begins at a
fresh baseline. Explicit optimistic per-player course identity rejects stale
requests and duplicate enrollment or examination. This is a no-tuition
practical course design; instructor-led ability training remains distinct.

Player qualifications live inside the existing native LifeState save (schema
2 with strict schema-1 migration). Each personal record has a bounded serial,
up to three sequential certificates and at most one enrollment. A full
registry preserves existing records; malformed/future records are rejected
by the existing outer quarantine. Academy region references, counter/day
chronology, duplicate IDs and capacity are validated. The bounded wire
protocol advances to 12. A dedicated Your courses section provides a native
progress dashboard, exact action confirmation and personal certificate
history, alongside the existing NPC mentorship workflow. No new service
ledger, native rank or economy rules are introduced.

The exact PlayerAcademyProgress Git blob b8b47379c57094c0b41852837d159f350f3e9ed2
was compiled independently with OpenJDK 21. A standalone harness passed
4,072,326 assertions over all 64 region identifiers, 101 baseline counts,
five starting days, all three courses, premature/foreign/rollback/replayed
exams, withdrawal, exact fresh baselines and long-counter boundaries. This
is not full native compilation or codec execution. JUnit and actual native
GameTest source exercise the pinned RankerCareerManager clear recorder,
all three actual portal examinations, replay denial, native wallet/rank/clear
conservation and native SavedData save/load. Rendered source requires the
actual fresh personal course and certificate pages without manufacturing
an award. Positive exam rendering is not claimed by this empty-state client
proof; exact hosted native, rendered and integrated verification is required.
The original service checkpoint and its pending CI are not changed.


## Owner guild administration and native grade review

The new guild Administration panel exposes four dedicated tabs: Finances
(native treasury, roster salaries and funded office upkeep), Personnel
(disclosed members and eligible native administrative grades), Logistics
(actual roster target, teams and available/recovering/committed members),
and Diplomacy (home, native regional relations, travel and emergency
cooperation, exact regional office selection). It retains access to the
original native management screen. Administrative totals, eligible member
identifiers and grade controls are owner-only; public profiles remain
disclosed-only. Office confirmation routes through the existing native
office service and its existing cost, ownership, capacity and travel rules.
An eligible available ordinary member can be assigned MEMBER, OFFICER or
VICE_MASTER using exact owner/member/expected-grade validation; this is
administrative appointment, not a combat rank, ownership, contract,
salary, procurement or money transfer. Stale, foreign, concealed,
protected and unavailable targets are denied. No second treasury, guild
roster, diplomacy ledger or logistics simulation is created.

The wire protocol advances to 13. Native GameTest and bounded wire test
source now cover owner finances, roster and office aggregates, privacy,
grade assignment and stale expected grade denial, preserved rank, salary,
treasury and ownership, and full projection serialization. The academy
model checks above are the executed local tests; new guild native tests
and client screenshots still require hosted execution. This checkpoint
does not replace the native combat HUD or skill renderer. Their pinned
dependency source/binary is not locally available for safe hook inspection;
no speculative mixins or independent power system are installed.

The preceding checkpoints remain unchanged. This source checkpoint is
not a completed release, a passed combined gameplay build, or an activated
Test Studio installation.


## Native combat, skill and System presentation

Use the publisher's exact NeoForge 1.21.1 source revision
`Efkrdnz/SLR-Minecraft-Mod@00e55db6758ab9b573a25d6cfac4adb1d0f69051`
(gradle.properties declares 1.3.3; September 9, 2026). This is an
inspection of the upstream release source, not a byte comparison of the
SLR JAR. The current locked SLR binary is fetched by the existing CI.
The user's uploaded SLHS-1.0.11.jar was recovered from the Library;
2,664,252 bytes, SHA-256
f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd
matches pack.lock.json exactly. javap inspected the native gate entry and
both native tutorial classes and all relevant Minecraft.font field sites.
No third-party assets or binaries are redistributed by this checkpoint.

Restyle native MPOverlayOverlay's existing modern vitals panel and
resource bars in-place. The original owner still supplies visibility,
position, overlay-editor transform, HP/MP/maxima, armor, fatigue and
food. The native legacy renderer remains unchanged. Native mana-only
text uses the scoped body font. DisplayOverlay still renders its own
eight active slots, native ability artwork, cooldown and lock overlays,
native job ability controls and selection decisions. Substitute only
the background/selected-slot chrome, show the actual synchronized
native page number, and fit selected name/cooldown text inside the
existing clear space; no second HUD or new skill page is introduced.
The tiny-viewport fallback retains original skill chrome. Large resource
values display bounded scientific notation rather than overflowing.
The modern HUD loses the old decorative pulse/segment drawing in favor
of the shared civic bar treatment; actual native values and costs are
unchanged.

Native SystemScreen and SystemContainerScreen initialization use scoped
Inter metrics, including native System button/slider/title draws. The
actual slot-management menu, native widgets, access gates, animation,
input, network messages and overlay controls remain native. Missing
font resources retain the original font. Optional Hunter Society gate
entry/tutorial/welcome font redirects are based on exact bytecode and
are pseudo mixins, preserving the optional-mod-absent path. Do not
replace the global Minecraft font or the native Hub's deliberately
unmodified full-size default.

Java 21 independently compiled the exact committed NativeCombatLayout
blob dccf61cf0648bf3b64e5e6c45f12e7c0477c4a1d and passed 8,779,485
standalone assertions for logical viewports 0..1920 by 0..1080, both
native pages, bounded label/strip placement, resource fill and extreme
or nonfinite values. This is pure layout model execution, not compiled
mixins or gameplay. Client acceptance now opens the actual equipped
menu through its native OPEN_PANEL key and clicks its native page
buttons, reads both native HUD pages after actual combat/page inputs,
checks same-frame draw observations and native resource values, and
restores the original HUD preferences. Strict framebuffer checks and
negative evidence cases are authored. Exact integrated build, native
rendered execution, visual inspection and release remain required.


## Final candidate native failure correction

The #157 and original #160 native jobs failed two required tests out of 451.
Original #157 artifact 15686936389 (archive SHA-256
3be54cc44d8075d306492a4eda688b43fffc386dc85da5da29dbc814e01938e9)
identifies academy initial enrollment eligibility and guild administration
aggregate assertions. The reports did not include the failing individual
preconditions or measured totals, so the exact root causes are not proven.
Isolate only the academy test's country cache with the same two-country
fixture seam already used by native guild/life tests, restore it in finally,
and explicitly verify actual student registration/residence and instructor
availability. Establish distinct native salary and recruitment target fixture
values after native setup and independently verify exact roster, team,
salary, office and privacy values. Preserve the actual three-course native
clear/exam/save-load, ownership/grade and no-extra-reward assertions.

Original #160 rendered artifact 15687221749 (archive SHA-256
1bda0fa03e92cd5d3c6da2e120eb6ee376a2caf573ba98b1ae5605f605081ad2)
records checkout a0d44a210c336ec40adf901ad3a465fe185bca77, client journey
passed, 3,047 checks, 8,302 world frames and 355 hash-matched actual PNGs.
The evidence verifier correctly rejected equipped menu captures because the
final generic Hub metadata branch overwrote their screen identity. Move
native EquippedAbilitiesScreen into the mutually exclusive classification;
no evidence requirement is waived and no prior JSON is changed.
Visual inspection of the actual frames and predecessor #137 shows existing
contributed ability slots rendered as empty templates because PowerAbilities
registers a null icon. The exact native 1.3.3 getSkillTexture fallback uses
icon_template.png. Substitute only this texture at the native page's exact
slot draw positions, only for an actual registered Hunter & Gates ability
without its own icon. Compact mnemonic and registered color are rendered in
that slot, before existing cooldown/selection overlays. Other native icons,
empty slots, casting, and input remain unchanged. These are compact readable
mnemonics, not a unique illustrated artwork set. Native equipped-menu skill
name components are fitted to the original column, with original tooltips
and controls retained. Both new HUD captures require actual badge identity
in the correct native slot in that same frame.

Independent local OpenJDK 21 compilation of revised exact layout blob
569c0b6149bada18278c1513f44fa75241291f1f passed 3,915,845 assertions,
covering all viewport widths 0..1920, heights in 27-pixel increments,
both native pages, every slot position, off-position rejection, resource
fill bounds, and valid/invalid skill mnemonics. Native testing of the
new badge and fixture changes is required. The original failure artifacts
are retained. Update the existing #160 PR rather than create a new lane;
no release, version or pack pin changes. Do not claim native acceptance
of this updated head from the older rendered result.


## Completion polish — tracked native portraits and short record readers

Public Hunter dossiers now show the actual native model only when the server
can link the disclosed, registered profile to its living native presence in
the viewer's current level. The native profile tag must match, the entity
must be visible to the viewer, and Minecraft's actual entity-tracking list
must already include that player. The response carries only the optional
entity UUID, not private profile data or a reconstructed appearance. The
client renders that exact already-loaded Hunter through the native inventory
entity renderer, with its synchronized appearance and equipment. An offline,
untracked, missing or invisible entity displays `Portrait unavailable`. No
entity is spawned, no chunk is loaded, and no identity is matched by name.
The bounded Society wire protocol is now 14; matching client and server
builds are required. Existing Dossier constructors retain the no-portrait
default, and an unpublished registration cannot carry a portrait reference.

The portrait and public metrics occupy separate regions above paged details.
Academy qualification and guild administration readers also fit a 320-by-180
logical viewport without changing Minecraft's global GUI scale. Short guild
panels keep all four tabs on one row, retain native 18-pixel controls and page
the remaining text above the footer. Truly smaller unsupported windows show
a return control and a window-size notice. Native gameplay and economy
authorities remain unchanged. Focused geometry, wire and disclosure tests
are included; source-matched native and actual rendered verification remains
the completion gate.

## Completion candidate: real course and owner administration journeys

The final client journey retains the empty academy reader and adds actual
Association-registered local enrollment, examination review/cancellation,
three earned sequential certificates and their real world save/rejoin. The
published examiner remains excluded from native combat eligibility. A disposable
supported platform temporarily places the existing survival player inside their
existing licensed residence, then restores their position and the original
blocks. Citizenship and the existing native player profile are preserved.
The probe calls the real native clear recorder for one historical clear and
1, 3 and 5 new clears; this is a test seam, not a claim to have played those gate
battles. Only authenticated review widgets enroll and award certificates.
Each examination must leave native rank, learned abilities, wallet and clear
counters unchanged, while recording exactly one matching certificate.

A separate disposable native guild supplies actual Finances, Personnel,
Logistics and Diplomacy records, including a concealed member that must never
appear in the public owner projection. The client dismisses an officer
appointment review, confirms a fresh review, reads the resulting native grade,
and reopens the saved personnel record after actual world closure. Treasury,
wallet, salary, rank, ownership and roster are measured before and after the
appointment. Only the original player profile's guild affiliation fields are
borrowed during each owner read, then restored; progression is never replaced.

These journeys add 19 required actual screenshots, including both readers at
320 by 180 logical pixels with all controls within bounds and without changing
the global GUI scale. Their verifier cross-checks screen identity, receipts,
sequential native counters, money conservation, complete ordered interactions,
and save/rejoin identities. Synthetic rejection-test inputs are explicitly
labelled and are never game acceptance artifacts. The dossier capture now also
requires its actual tracked profile/entity/native-skin match and verified PNG
bytes. Phone scroll controls draw fixed arrows with full accessible labels.

Local validation of this source passed 423 Java tests, 56 client-evidence
verifier tests and 21 focused journey rejection tests. This is implementation
and verifier validation; current native/runtime and rendered acceptance are
tracked by the exact completion candidate's required workflows in PR #160.
Publication and Test Studio pack activation continue to follow RELEASING.md;
no prior published asset may be replaced or unverified candidate activated.

### Rendered portrait checkpoint

The first completion run at `2f1e6b7` (hosted merge `65a54d2`) passed the
423 unit, 451 native and 290 optional-absence tests, all four city jobs,
published-pack compatibility and Windows delivery. Its actual client stopped
at the new portrait assertion, before the positive academy and guild journeys.
The retained failure frame showed the exact native Hunter but no published
Association registration. Newly created fixture profiles were absent from the
current civic cycle's fixed population snapshot.

The fixture now reconciles each actual native actor's regional identity and
explicitly publishes its test Association license before opening the received
dossier. The normal production disclosure and tracking requirements are
unchanged. A local focused diagnostic rendered the correct profile, entity and
packaged skin after that correction; it is not full rendered acceptance.
Inspection also found the floating world label overlapping the portrait. The
dossier now suppresses that label only during its native inventory render,
restoring the render context in `finally` without changing entity identity.
The client additionally verifies that native labels, skins and functional ranks
remain intact. The corrected candidate still requires the complete hosted
rendered journey and all exact-source release gates.

The next hosted run at `4ff1b677` (merge `a5d5ff41`) passed the real portrait,
all three academy examinations and all four guild tabs, including cancellation,
officer assignment and the native receipt. Its 352 recorded PNG hashes were
independently checked. The run then stopped at the tournament arena: a genuine
native rank announcement arrived after an earlier clear-state check and covered
the attempted frame. Save/rejoin had not yet run, so this was not acceptance.
Arena capture now waits for the synchronized view to remain clear for ten client
ticks and four actual world frames, and keeps that same guard active while the
screenshot is armed. Late announcements play normally; the existing timeout,
geometry/camera checks and final unobscured-frame assertion remain required.
The evidence verifier now also requires the measured stable-clear interval.
Because the native cinematic restores its earlier camera and angles, the test
reapplies its observation view only after that native owner releases it. The
saved frame must also point at the actual venue, measured from the rendered
camera, before it can be accepted.

Review of that actual transcript found that the new journey verifier expected
world-screenshot milestone labels for native screen captures. Its required
milestones now use the actual `native screen captured` events. An independently
recorded, explicitly failed-run transcript tests the 50 observed academy/guild
steps so synthetic verifier fixtures cannot hide a client/validator mismatch.

### Complete rendered checkpoint and final organizer route

Candidate `4bd0b821` (hosted merge `ff2603ae`, tree
`955eb73ad07c6d098635cc03ab416e8dc62f8451`) passed the complete source gates in
run `47067516389`: 423 Java tests, 451 native GameTests, 290 optional-absence
tests, 3,276 rendered-client checks and 374 main screenshot records. The
separate city regression passed 485 native tests and 58 rendered checks with
actual save/rejoin; both independent generation-order seeds and the disabled
diagnostic control passed. Compatibility and Windows delivery also passed.
Independent review verified all 413 recorded capture PNG hashes in artifact
`15700803558`, inspected the 19 new academy/guild journey frames, and confirmed
the native portrait, phone arrows and unobscured arena. Actual world reopening
retained three earned certificates and the native officer appointment.

The final source inventory found one remaining organizer interface gap: NPC
tournament enrollment still required a command despite an existing native
handler. This checkpoint is retained as successful evidence for its exact
tree. Completing that route requires a fresh source-matched run; it must not
inherit acceptance merely because the earlier complete journey passed.

Tournament Management now projects an owner-only selection of eligible disclosed
native Hunters already loaded near each registration venue. Each candidate has
an exact event/Hunter target, public registered rank and confirmation action.
The review requires no identifier typing. Browsing and cancellation do not
reserve the Hunter or mutate the event. Confirmation repeats current owner,
disclosure, native willingness, availability, license, physical identity,
equipment, venue, capacity and event-state checks before calling the existing
authoritative enrollment operation. The command route remains compatible.
Candidate discovery retains the native bounded loaded-area sample and labels
empty, full, paused and closed states accurately.

A focused native test covers that real owner-authorized Portal route and its
fresh/stale denial cases. The rendered walkthrough extends the existing
packet-created training event with an existing naturally willing, disclosed,
locally licensed Hunter. Native materialization is an explicit fixture operation;
the interface never spawns or moves a candidate. Three actual captures must show
the received candidate, cancelled review and exact two-entrant receipt. The
original player withdrawal must leave only that NPC, whose unchanged event is
then checked after the actual world save/rejoin. The verifier binds the captured
identities to measured native state and rejects fabricated matches, additional
entrants, changed wallets/progression, input-based substitution and reordered
confirmation or persistence evidence.

Local production, native-test and client-test compilation passed, as did 24
focused Java tests and all 347 Python tests. The new source adds four Java cases,
one native GameTest and eleven verifier rejection tests. Source review corrected
the walkthrough's search locator to the actual `Search society records` field
before runtime submission. Full current-source native and rendered execution,
immutable alpha.7 publication and verified pack activation remain required.
