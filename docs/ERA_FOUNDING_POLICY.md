# Starting-era policy and generated history

The existing `SocietyGenerationDraft` and native `HunterSocietySavedData` remain
the world-creation owners. The four saved era IDs remain `FIRST_AWAKENING`,
`DEVELOPING`, `ESTABLISHED`, and `VETERAN`. `WorldChronicle.initialEra()` is the
authoritative starting era; regional recognition continues to derive from real
committed milestones in the same chronicle.

The ordinary **Hunters & Gates → Society and era settings** creation entry
is available whenever the optional Hunter Society runtime is loaded. New
local worlds default to **Original / First Awakening / Small (1,000)**. The
same immutable `SocietyGenerationDraft.DEFAULT` supplies both the editor
and creation without opening it. A blank society seed is resolved once from
the actual world seed on the server.

The existing mode control retains an explicit **Legacy** choice. The
exact-world, exact-owner, fresh-level handoff and complete native founding
preflight remain mandatory. Existing worlds are not converted, and
dedicated-server creation retains its existing native path. Population
presets remain subject to the native roster and 16,384-person service
capacity; the 50,000-person Massive preset stays unavailable. This default
does not change civilian country, city or transport choices.

## Frozen settings and compatibility

Only a new ORIGINAL creation draft calls `EraFoundingPolicy.forEra`. It saves
every policy value inside `SocietyGenerationSettings`, together with the
already-resolved society seed and starting era. Reload does not derive those
values again from current defaults.

| Contract | Existing records | New original records |
|---|---|---|
| Identity generation version | Version 1, unchanged | Version 1, unchanged |
| Settings binary schema | Schema 1, exactly 25 bytes | Schema 2, exactly 42 bytes |
| Era policy | Absent; preserves previous behavior | Explicit saved policy version 1 |
| Native founding installation | Existing version-one contract | Complete manifests and matching history required atomically |
| Missing or unknown bytes | Preserved/quarantined; never inferred to be new | Preserved/quarantined; no fallback policy |

The six-argument settings constructor intentionally remains policy-free. This
preserves existing worlds and callers. Policy-bearing settings cannot install
through a settings-only or generation-only API. The native saved-data mixin
validates both complete prepared records before assigning either of its two
fields. No asynchronous work follows that assignment.

The outer generation envelope continues to carry the native guild and independent
roster manifests and their existing committed cursor. New zero-guild manifests
use an explicit empty-record encoding, require a saved policy with zero founding
guild presence, and cannot be interpreted as a valid old version-one manifest.

## New-world policy values

Percentages apply only to the corresponding native founding resources or mastery
above the native innate floor. They are not player rewards, human rank changes,
combat power overrides, or a simulation of prior successful raids.

| Saved value | First Awakening | Developing | Established | Veteran |
|---|---:|---:|---:|---:|
| Initial guild presence | 0% | 40% | 100% | 100% |
| Initial guild roster scale | 0% | 40% | 100% | 100% |
| Guild experience scale | 0% | 20% | 65% | 100% |
| Guild treasury/reputation scale | 0% | 25% | 65% | 100% |
| Hunter experience/reputation scale | 0% | 20% | 65% | 100% |
| Founder adult-age range | 18–35 | 18–45 | 18–65 | 18–85 |
| Formal licensing initially available | No | Yes | Yes | Yes |
| Academy initially available | No | Yes | Yes | Yes |
| Advanced Hunter services initially available | No | No | Yes | Yes |
| Generated historical horizon | None | 1 year | 8 years | 30 years |

Native factories and native economic/profile records remain the owners of their
initial fields. Ordinary civil cities, transportation, government, shops and
services are retained. Hunter-specific availability is a derived projection of
the frozen policy plus authenticated live source receipts; no separate mutable
era state is introduced.

The native Hunter profile has no birth-year or age field. The existing Life
owner's saved enrollment-age field supplies the original-founder age cohort.
Previously adopted people, canonical characters and real dependents retain
their existing ages and family ownership. These cohorts do not simulate deceased
ancestors, invent a genealogy, or imply that a family generation has actually
played out after world creation.

First Awakening must still permit the earned original Cartenon route. Personal
provisional access follows the native awakened/assessed identity and native rank
eligibility; it cannot require an era change or a new E/D-only limit. Recognizing
that current personal identity does not create a synthetic first-awakening
history receipt. Formal institutional progression still requires its actual
committed sources.

## Generated history and identity links

`NativeEraFoundingHistory` lives in `society.generation`. It authenticates a
registered native profile against the saved original roster. A name supplies
only the lookup key; the deterministic native UUID must match, and the registered
object must be the native owner's current object. Independent slots additionally
require their already-committed native founding cursor. A same-name character,
uncommitted reservation, canonical person, later-created person, detached owner,
or policy-free old world cannot publish new generated history.

The lookup is a bounded transient cache keyed by the native save owner. It is
built once from the validated manifest and does not scan the world's live NPCs
for each enrollment. It is not saved and cannot become a second population owner.

The source adapters append these explicitly generated BACKSTORY kinds:

| Kind | Required real source |
|---|---|
| `GENERATED_HUNTER_BACKGROUND` | Actual registered original founder, committed saved slot, actual country and Life enrollment |
| `GENERATED_GUILD_BACKGROUND` | Actual saved guild, its registered original leader and real assigned country |
| `GENERATED_INSTITUTION_BACKGROUND` | Actual staffed Civic office or Life academy and the matching initially available saved service |

The first 128 independent founders are retained as representative biographies;
eligible generated guilds and the two staffed service types retain their own
links. This keeps founding context bounded even for large populations. The
historical horizon constrains dates; a Hunter's linked context cannot predate
that person's adult years. A generated guild record links its current actual
founding organization and leader; it does not claim a played-out succession.

Civic offices and Life academies have country/service keys rather than native
UUID fields. Their context reference is a documented namespaced encoding of the
real country-region and service key, created only after that record exists. It
is not a fabricated native actor identity. Subsequent actual staffing and
operations retain their separately recorded observation dates.

All context remains `Origin.BACKSTORY`, with dates before the world's start.
It cannot enter the live event inbox, migrate into an opted-in existing world,
produce a public development milestone, qualify as an earned legendary
achievement, or grant native clears, wins, XP, currency, equipment or Player
status. Existing generic archive topics retain their empty-subject restriction.
Default public pages redact all internal actor references. The source's actual
native profile and the context save in the existing native saved-data owner;
re-observation is idempotent and never rerolls the record.

The general Veteran topics provide authored historical context. Native age
cohorts, starting experience/resources and identity-linked context provide
concrete starting differences. They do not establish a simulated multi-generation
genealogy or physical damage/recovery from historical disasters. Such effects
need their actual family, city and crisis owners and separate acceptance; a
BACKSTORY label cannot manufacture those live outcomes.

## Real source evidence for later development

`WorldChronicle.hasMilestone(region, kind)` reads the existing committed public
milestone index in constant time. `AwakeningHistorySource.witnessedEvent` reads
retained private transition evidence, including the durable inbox; it never
adopts an already-awakened entity as proof of a newly witnessed transition.

`HUNTER_INDUSTRY_OBSERVED` is a separate committed source kind. Its native adapter
requires the actual save owner, valid region and native time, and receives a
stable receipt only after a reviewed Hunter-item trade or workshop output
commits. One stable event per region retains the first actual commercial receipt
internally; pending and archived repeats share that identity, so a busy economy
cannot consume the archive with every sale. It does not disclose the seller's
private identity or the internal receipt in the ordinary public view. Ordinary civilian
`MARKET_TRADE_OBSERVED` receipts do not unlock specialized Hunter industry.

## Verification scope

`EraFoundingPolicyTest` covers all four new policy round trips, exact version-one
compatibility, explicit saved values differing from current defaults, original
era matching, malformed/truncated/unknown data and initial availability.
`GeneratedFoundingHistoryTest` covers generated identity persistence, redaction,
no live achievements/milestones, migrated-world rejection, separate Hunter
industry proof and private awakening evidence persistence.

`NativeEraFoundingPolicyGameTests` uses detached native save-owner fixtures to
exercise all four complete generation/history transactions through the actual
native serializer, atomic mismatch rejection, exact committed founder identity,
same-name impersonation rejection, stale object rejection and future policy
preservation. It explicitly does not claim rendered world creation or full
native population acceptance.

`StoryEraNativeGameTests` separately checks all four configured existing-world
contexts through the real production story adapter and native history save
codec. These are migration fixtures, not fresh-world roster fixtures. Runtime
acceptance belongs to the exact checked revision and its actual test receipts;
the presence of a test source file is not a successful execution.

### Rendered fresh-world gate

`RenderedEraFoundingSmoke` is a separate 15-minute disposable client profile. The
`era-client.yml` workflow runs one isolated world for each authoritative starting
era, with a 25-minute limit per job. The ordinary story, city, modern-world and
native integration gates remain required alongside this gate.

The fixture opens the real creation screens, applies civilian country and city
settings, selects the original era and supported 1,000-person population, then
rebuilds and reopens that same settings editor before creating the world. Its
read-only native observer verifies that the generation/history transaction is
installed before population creation, and that the real native bootstrap creates
the exact reserved identities and institutions. Initial guild resources must
match the frozen policy. Native innate rank competence is preserved; founding
must not manufacture played-out training, raids or wins. The first native
world-age initialization legitimately finishes at simulation cycle one.

It then waits for actual Life and country enrollment, verifies the stored age
cohort and linked historical context, and inspects real regional Association
staff and academy instructor rows after the normal service passes. Availability
comes from the authoritative saved policy and committed regional history; the
fixture never assigns staff or creates a school. Initial counters are captured
after native bootstrap and before live addon services can earn a lesson.
The fixture explores two bounded generated civilian
facilities, and opens their real lectern menus through the client's ordinary
interaction packets. It retains nine framebuffer captures. The opaque country
creation dashboard uses the same independently measured contrast criterion as
the existing modern-world fixture; rendered worlds and menus retain the rich
pixel-content check. Exterior captures use a bounded, collision-checked view
from the building's actual entrance side. They wait for actual client chunk-cache
entries, matching facade blocks and the selected facade's nonempty solid sections
to appear in the renderer's visible list after its solid draw pass. Each capture
records its actual camera, unobstructed facade witnesses and same-frame section
origins. An isolated test-only observer records native successful mesh commits;
each drawn section must match both its current native rebuild task and compiled
mesh, so a queued or in-flight replacement cannot reuse an old completion.
The verifier checks these receipts against the saved facility geometry. Native
cinematics finish naturally before observation. The unchanged overall explicit
exploration limit is 128 requests, with at most 32 chunks in one view corridor.

The world closes through ordinary native save/disconnect and reopens through the
normal saved-world loader. The observer compares the actual disk domains with a
newly loaded native owner before server ticks, then verifies the original people,
selected policy, civilian city/road/facility/transit plans and physical hospital
blocks. It does not seed history, guilds, biographies, resources or System status.
Observer relocation and bounded chunk exploration are explicitly test setup.

To run a selected era from `addon` with the verified full dependency set:

```sh
./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true -PeraSmokeEra=FIRST_AWAKENING runEraClientSmoke
```

Then run `python tools/verify_era_smoke.py --era FIRST_AWAKENING` from the repository
root. Evidence is confined to `addon/build/era-test-world/era-evidence`; the
verifier checks actual PNG bytes, current source identity, the selected era,
native receipt domains and creation/save/reopen order. Failed captures remain
available for diagnosis. This fixed-seed founding check does not replace large
population performance, physical travel or long-running civilization acceptance.

After all four independent jobs pass, `compare_era_founding.py` re-verifies their
complete source-matched evidence and compares the same-seed civilian plan hashes
across eras. It requires the actual 0/80/200/200 native guild populations, distinct
frozen settings, increasing observed starting guild resources and different
actual Life age cohorts. This final comparison is part of the required era gate.

The fixture uses the ordinary production creation path without a private
founding-enablement property. It checks the visible Original / First
Awakening / 1,000 defaults before selecting each test era, and retains all
native founding, generated-civilian, regional institution and save/reopen
requirements. Source-matched passes for all four worlds, their aggregate
comparison and the surrounding native/rendered gates remain required for
release. Historical checkpoint documents retain their earlier gated status;
they are not instructions for the current creation screen.
