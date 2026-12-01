# Civic interface and native tablet visual redesign

This lane is based on the approved Countries, Hunter Society and Hunter Tablet
concepts. It is a first implementation, not a pixel-identical visual acceptance.

## Implemented source scope

- Countries: Overview, City sites, Rankings, Relations, Names & laws, and the
  new-world country editor. Wide screens have an independently searchable and
  pageable country directory, records and national inspector. The regional
  schematic is drawn from public saved country rectangles and planned city
  coordinates. It is not a terrain map or a claim that cities have generated.
- Society: all eight existing pages use the shared navigation, compact native
  records, separate search and transaction fields, and a record inspector.
  Native action names, value hints, authenticated requests and save data are
  preserved. Public rows remain server-projected rather than invented dashboard
  statistics. The native Hub remains accessible.
- Hunter Tablet: the original world-entry native Hunter Society hub opens a
  device home with shortcuts into the actual Countries, Society and powers
  screens. The original hub instance is available via Native Hunter Hub; the
  native guild, team, raid, gate and profile subpages are **not** replaced yet.
  No input packet is intercepted, no ownership check is bypassed and no new
  tablet-only transaction engine is introduced.

## Art and layout

The original art in assets/huntersgates/textures/gui/civic_theme.png is cropped
from the three generated concept images approved in the UI design conversation:
a skyline strip, decorative blue crystal, national crest, portal, metal bezel
and ornamental frame. No fake concept numbers or text are included. The
128x64 texture is deliberately small in this first candidate; sharper
higher-resolution frame, button, emblem, icon, portrait and background assets
and closer reference spacing remain visual refinement work. Native Minecraft
fonts and native widgets remain in use. The three-panel layout targets GUI
scale 2 at desktop resolutions and falls back to a compact layout on smaller
logical viewports; global GUI scale is never changed by production UI.

Artwork SHA-256: d1ec6a03b37136592b69918eb0a062019f31d4624e1c35198d75f4d89bf3b6dd.
Reference image SHA-256 (Countries, Society, Tablet respectively):
7649974bc9e71095c94e3d1998600cf8c791eafaa36c22b8cb820ae922a4aeb2,
4bbd4abe6e3493dd4c868192b46014694fe6f8d90a4b8c2b6ac04c67cb33bd7f,
aac7db0684cfdcbb56d1af5a595d843846b54fe881064f918384f6f2fdcfe0f1.

## Acceptance

Require fresh unit, native and rendered-client checks on the exact candidate.
The rendered fixture opens the native tablet, verifies its compact and wide
home and then accesses the original native roster, and captures both wide
Countries and Society layouts. All prior country creation, migration,
diplomacy, policy, Society purchase/escrow, registration, conflict and
save/rejoin checks remain. Review actual captures against the concepts before
calling the visuals complete. Do not promote a source candidate as a published
Test Studio build; preserve the active 0.5.0-alpha.2 pin until release gates.

## Dashboard refinement (revision 2)

The earlier wide Countries frame (PR #24 initial asset-registration revision,
source 77fa9c63c80a9af8016f849bf0cd84bf4195dfbf) proved that the native directory
and recorded-boundary schematic render, but its center duplicated the country
list and its title was too small relative to the approved concept. That artifact
was partial, not a completed native-client acceptance.

The updated wide Overview displays the selected nation's real government and
association, citizens, residents, guilds, emergencies, capital and regional sites,
and up to five publicly recorded hunter rankings. Direct city/ranking/law links
remain native widgets. The map inspector also shows recorded diplomatic relations.
Smaller viewports preserve the paged country list. Society displays its existing
publicly projected Hunter, guild, academy and case counts as metric cards and
omits them if their source rows are absent or malformed. The tablet uses the
actual local player's skin, health, armor, food and XP, a four-column app grid,
and network shortcuts rather than fabricated alerts or unsupported native stats.
Headers and metric values have larger, clipped typography; app titles can wrap.

The release archive explicitly allows the recorded Civic-Original.txt notice;
unknown bundled license files remain rejected. Both asset provenance and release
packaging retain independent checks. Require fresh screenshots and actual game
regression tests for this revision. The full reference fidelity, real native Hub
subpage redesign, custom high-resolution frames and dynamic NPC portraits remain
open; do not claim these are delivered by the dashboard refinement.

## Revision 3 — reference-derived app artwork and tablet frame

Revision 2 (head `2b938b6a0520732760a97b65f19dd2c4ef6e6251`, PR integration
`11acdbe2c92c2692bcd567e0f69ff5ba65f31d31`) passed the [native and rendered PR
workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46691884470)
with 2,195 recorded checks and 280 screenshot records, and [compatibility](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46691884241).
The separate branch push run [46691864903](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46691864903)
failed at the existing Fire ability gallery render timeout, not at a civic screen;
this is not counted as a pass. Both runs are retained.

Reviewed actual wide captures of Countries, Society and Tablet. The original
app tiles were mostly empty, the bezel was only a thin border and many icons
were abstract pixel symbols. This revision uses a new original 192x96 atlas
(`civic_detail.png`, SHA-256 `8b2216441553bfce7b213d5166685d80e153baa4b10ab5089193d8ffc373128d`)
from the approved tablet artwork: twelve icon crops, skyline and metal corner
pieces. It is registered with the same strict asset manifest and notice.
A centered four-by-three native button grid, wrapped larger labels, chamfered
blue-lit tiles, metallic bezel and direct native guild roster shortcut replace
the earlier oversized grid. All other apps retain their prior authorized routes.
The native roster is still the original implementation, not a rewritten roster.
The shared icon artwork and panorama also improve Countries and Society.
Exact-source testing and visual review remain required before publication.

## Revision 4 — authenticated tablet home and corrected evidence contract

Revision 3's PR integration `0a2124272cbef2dc4ab0b643df02863d0daee981`
built and passed native tests, packaging and compatibility. Its actual Minecraft
client result recorded 2,194 successful checks and 280 screenshots, including
the direct guild-roster app and receipt of all four registered ranks. The
[rendered job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46695518530)
nevertheless failed its evidence validator: the verifier still required the
old "request authorized native guild roster payload" action name after that
action was replaced with the real app click. This was a validator mismatch, not
a passing release gate. The current verifier requires the actual replacement
action and still requires the independent authorized-roster receipt check.

The new home refreshes through the existing authenticated country and Society
News read packets, sharing their normal monotonic client request counters and
server budgets. Replies are accepted only by the matching current screen and
request; returning from a child screen requests fresh records, while resizing
does not resend. The identity card displays the recorded nationality, residence
and city, and the report panel shows up to three actual public event reports
from the current News page. Non-news rows and private service actions are not
presented as notifications. A filtered or empty first page is labeled accurately;
the News app retains access to the full native page. Timeout/unavailable states
and manual refresh are explicit. No notification, country, rank or account
information is fabricated, and no save schema or authority rules changed.

Fresh unit, native and rendered evidence remains required. The revised client
fixture waits for both server responses, exercises Refresh home, and records
the loaded home and bounded report count in both captured tablet layouts.
The native Hub subpages remain the original UI.

## Revision 5 — native pages inside the device frame

Revision 4 (`d750f4d5b7d2b88ef12edf5c1dc29f9dcba0bf8e`, PR integration
`942501c218be585bb42f8f07e7c35eb7443d564d`) passed [PR native/rendered
verification](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46697452520),
[branch verification](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46697433351)
and [compatibility](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46697452468).
The passing PR captured 2,197 checks and 280 screenshots. The home displayed
actual nationality/residence/city; the test's current News page contained zero
event reports, correctly showing its explicit empty state.

The next candidate frames the original authorized native Hub Screen in the
same metal tablet casing. One uniform, bounded viewport transform drives both
rendering and click/release/drag/scroll coordinates. The original Screen
instance, native tabs, native controls and network handlers remain intact.
Tablet home and Full size are reserved outside the native viewport; Alt+Home
returns to the tablet, and Alt+F toggles framing while the native Hub is open.
Unsupported tiny viewports retain the original full-size screen. No global
Minecraft GUI scale is modified by the production adapter. The adapter detaches
when leaving its bound session or disconnecting. This is a shared frame, not
a pixel-perfect redesign of the native interior's tables and submenus.

The shared skyline is now a dedicated 256x64 texture cropped directly from the
approved tablet concept, twice the linear resolution of the old atlas strip,
with aspect-preserving source cropping. It is recorded and checked by the
asset validator. SHA-256 `06aab89a689291f791e2751c2f0af1601c3a5d79d745ea23ae015d8a9dc96643`.

New regression gates require actual native framed compact/desktop captures,
a full-size fallback capture, a mapped click on the pinned native Home tab
with a matching server snapshot, return to tablet home, and reopening the
authorized native roster. Geometry tests verify round-trip transforms and
nonoverlapping reserved controls over supported logical viewport sizes.
These source changes need fresh build and rendered verification; no new
release pin is set here.

## Revision 6 — native interior palette and main-tab coverage

Revision 5 (head `090f6076d8edd54ceb612c4127593e3cebc54e47`,
PR integration `8b21dfd0b90762c301c3421b58205617a0d9fac9`) passed
[PR native/rendered verification](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46702673607),
[branch verification](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46702658236)
and [compatibility](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46702673580).
The actual PR client captured 2,214 checks and 282 screenshots, including
native compact and wide roster frames and the unchanged full-size fallback.
Inspection confirmed that the native interior retained its gray-blue palette.

The new candidate themes neutral-blue surfaces and muted slate labels inside
the native Hub's framed render only. It targets the 1.21.1 GuiGraphics leaf
overloads, leaving coordinates, text content, original alpha, bright status
accents and gameplay data untouched. The default full-size fallback and every
unrelated Minecraft screen retain the original colors. The production adapter
never rewrites the donor mod, never changes native actions, and requires no
additional dependencies. This improves interior visual consistency rather
than replacing every original native table with a bespoke layout.

The expanded client fixture captures each native main-tab view (Home, Guild
roster, Operations, Emergency, Market, Rankings) through real mapped pointer
events, waits for matching authoritative native snapshots, and verifies that
the surface palette actually applies inside the frame and not in full-size
fallback. Pure palette tests cover alpha, status colors and unframed calls.
Fresh exact-source verification and actual screenshot review remain required.
The currently installable release is not changed by this candidate.

### Revision 6 test isolation correction

The initial revision 6 PR and branch builds each compiled, but the ordinary
unit-test classpath rejected `NativeHubPaletteTest.otherGuiCallsRemainUnthemedOutsideBoundRender`
with NoClassDefFoundError. The test directly loaded the Minecraft-client-bound
`NativeTabletShell` rather than the pure color policy. Compatibility passed,
but these initial builds are not passing release candidates.

The production shell now delegates to the same pure-Java palette Scope that
the unit test exercises. Begin/end/reset explicitly control the active render,
changed-surface and changed-label counts, with cleanup in the render finally
block. The test checks unchanged colors outside the scope, in-scope mappings,
status color preservation, nested activation rejection, and reset semantics.

A standalone Java 21 assertion harness in the development environment compiled
the exact revised NativeHubPalette source (Git blob
`6cdf1ca7a195f22cd7eaf09ab64e9103c428d0fe`) and passed 67,108,864 RGB/alpha
combinations across alpha 0, 128, 176 and 255, including unchanged output outside
the scope, alpha preservation and low-opacity surface preservation. Lifecycle
and representative semantic-color assertions passed too. This is supplementary
pure-Java evidence, not a substitute for the repository's full unit, native
and rendered-client gates. No gameplay or release pin changes are included.

### Revision 6 release-gate correction: gallery capture synchronization

The palette-scope correction passed both build-and-test jobs and compatibility.
The [branch rendered run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46706709018) timed out capturing `fire_1`; the [PR rendered run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46706728977) completed the client run but the evidence validator rejected `shrine_authority` because its firing-stage audit was missing. The latter demonstrates that the previous screenshot gate could accept a charging or barrier render instead of a firing beam. The close projectile dummy also left only a short in-flight capture window.

The revised gallery keeps native casts, actual production render audits, and all release checks. Projectile fixtures move the dummy farther away and use a less oblique test-only camera. The firing capture is armed immediately after the first gallery frame, and accepts only a source-matched beam with positive synchronized length, synchronized age and the correct renderer component in that frame. The audit tracks frame-local components only when smoke testing is enabled. The validator additionally requires source, component, kind, age and bounded positive beam length in each firing screenshot record, with negative regression cases. No gameplay balance, ability timing, save format, UI or active pack pin changes are made. Fresh exact-source CI is required.

## Published civic redesign milestone: 0.5.0-alpha.3

The final gallery synchronization correction passed branch verification ([46710789910](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46710789910)), PR build/native/rendered verification ([46710811584](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46710811584)), and PR compatibility ([46710811266](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46710811266)). PR #24 was merged into `main` at `40c7f0cf8d850ec54192ca50f94adb601884c709`, with a tree identical to the verified PR integration. The exact-source [release workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46714539319) passed build, native and rendered-client gates and publication. Its rendered client recorded 2,232 checks and 287 screenshots, including all 216 expanded abilities and the redesigned civic interfaces.

The [published prerelease](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.5.0-alpha.3) has an uploaded JAR of 1,989,624 bytes, SHA-256 `0b7d564afb3ecf8169825a142942b932c11eb0e0fac78f736ed670d382cd1e6e`, matching the release workflow's expected size and digest. This activation change updates the pack version and first-party pin only, with all seven third-party downloads and configuration overrides unchanged. Activation requires fresh compatibility testing against the distributed JAR before merge. This is a functional UI milestone; exact mockup fidelity and bespoke native table layouts remain follow-up work.

## Code-informed dashboard direction (alpha.4 candidate)

The user supplied the exact pinned `SLHS-1.0.11.jar` (2,664,252 bytes, SHA-256 `f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd`). Its embedded NeoForge metadata reports mod ID `hunter_society`, internal version `0.17.0.14`, and All Rights Reserved. Local JDK 21 `javap -p -constants` and `javap -p -c` inspected the shipped compiled classes without executing the JAR. `HunterSocietyHubScreen` owns rendering, widgets, snapshot and view state; `HunterSocietyHubNavigation` describes navigation; `HunterSocietyUiText` handles UI text. The Hub computes a virtual layout with a 720x500 minimum, a bounded uniform scale, and converts pointer coordinates into that layout. It draws flat fills, accent lines, cards, native bitmap text, and native controls, rather than decorative textured metal frames. These observations guided an independent implementation; no donor source, bytecode, JAR, or art is copied into the repository.

The new shared `CivicStyle` and `CivicTheme` define flat opaque navy surfaces, readable text, cyan selected/hover indicators, native-font headers, authenticated local player badges, flat app tiles, metric cards and section headers. Settings (including its creation editor), Countries, Society's eight tabs and Hunter Tablet all use the shared rendering primitives. Native edit boxes, lists, packet handlers, input/narration and existing draft permissions are retained. Decorative background panoramas and faux-metal corners are removed from these screens; existing original icons are retained. The tablet shows its existing country snapshot in a compact identity strip when height allows. The donor's Hub now opens untouched by default, retaining its own sizing, palette and real controls; the previously verified optional frame remains accessible with Alt+F and Alt+Home returns to the addon tablet. Existing framed-mode regression coverage remains, with additional original-default and compact-record captures. Pure style and responsive grid tests cover states, contrast, integer font scales and nonoverlap. This is an initial common visual framework, not yet a full layout rebuild or pixel-identical match. Future power trees, equipment, gates and smartphone screens can reuse the same primitives as they are implemented. Alpha.3 remains the active pack until a separate alpha.4 publication and compatibility activation succeed.

### Alpha.4 follow-up: flat-frame verification and horizontal navigation

The initial candidate passed build, JVM tests, native GameTests and compatibility ([PR build](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46723684118), [compatibility](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46723683629)). Both rendered-client runs stopped at the first creation-editor screenshot because the existing framebuffer guard required over 32 sampled colors. An opaque flat interface can legitimately use fewer colors than a world or gradient-backed view. This is not a successful visual verification; no first-frame image was retained by that version of the fixture.

The screenshot capture now retains the actual PNG before validating it. For the known first-party flat dashboard pages only, it measures RGB diversity and the luminance span in a grid of 48 cells, requiring contrast across multiple rows and columns. The separate world and native Hub color-count guards, minimum framebuffer dimensions, source identity, hashes, real page metadata, native transactions, and all other behavioral and firing-stage checks remain required. Negative verifier fixtures reject uniform, concentrated, inconsistent, or invalid dashboard evidence and preserve the gameplay color-count requirement.

The new CivicTabs layout aligns Settings and Society navigation across the top under the shared header. Tabs wrap on compact screens, while desktop uses a single row and gives the former navigation rail's width to the main records. The right-hand inspector remains available on wide viewports. Countries uses the same selected tab treatment and top strip. All native controls, real snapshots, owner checks and mutation handlers remain unchanged. Geometry tests cover four, five, and eight tab strips, wrapping, spacing, inspector boundaries, and the existing compact layout constraints. Fresh rendered verification and visual review are still required; this candidate does not alter the active alpha.3 pack.
