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
