# Hunter society — 0.5 alpha guide

Open **ESC → Hunters & Gates Settings → Hunter society** in an existing world.
The server returns public records and the services belonging to the connected
player. Only the actual singleplayer world owner can change society policies;
LAN operator status does not grant that ownership.

Hunter Society remains installed. It owns Hunter identities, classes, native
progression, wallets, guilds, ordinary markets, raids and combat AI. The extension
keeps its life, civic and commerce records inside the native society save, linked
to the stable Hunter UUID. It does not create another System or population engine.

## Finding people and services

The eight pages are Society, Hunters, Academies, Market, Services, Association,
News and Policies. Use Previous/Next for records beyond the first twenty. The
input box accepts an amount, item/country/Hunter name or policy choice as requested
by an action's tooltip. **Filter** searches the current public page; clear the
input and press Filter to show everything again. Hover over a truncated response
to read its full explanation. The Native Society Hub button opens the installed
mod's existing guild, raid, recruitment and ordinary market controls.

| Page | What it does |
| --- | --- |
| Society | Population/service status, native guild leadership, votes and regional offices. A native guild owner can fund or close its offices; eligible economic guilds can sponsor recorded work. |
| Hunters | Public registered rank, affiliation, career and routine. Talk requires an actual nearby Hunter outside combat. The world owner can choose compatible careers/mentors and view private family details. Local brokers can compile disclosed records for 25 gold; same-day repeats are free. |
| Academies | National academy organizations, disclosed instructors, actual students and completed lessons. No physical campus is generated in this phase. |
| Market | Auction the actual held item, submit funded bids, collect settlements and claim owned lots. Original components, enchantments and wear stay with the item. |
| Services | Specialist commissions, loaded local escorts, managers, sponsorships and insurance. Material/purchased services show a quote before payment. Eligible unfinished work/contracts can be cancelled. |
| Association | Your actual Hunter license, national departments, public warrants/councils, authorized private investigations and funded case work. |
| News | Disclosed world events, memorials, actual national/international achievement standings and voluntary raid challenges. Enter a country name to change national standings. |
| Policies | World-owner career/relationship/family options, optional challenges/crime, national laws and directed license recognition. Stale edits reload the current records and require a fresh choice. |

## Careers, learning and family continuity

An awakened person can pursue combat, instruction, research, blacksmithing,
enchanting, alchemy, engineering, Association work, civilian life or retirement.
Native canonical personalities/staff remain intact. Noncombat careers are excluded
from new ordinary raid recruitment but retain native self-defense. A current
commitment must end before a career can change.

Academy lessons need an available compatible instructor, experience, room in the
mentor's pupil limit, current common national residence and tuition. They spend
native funds, fatigue and time and award native training once. Training elsewhere
that day prevents a second academy award. Ordinary idle time does not grant XP.

Friendship, rivalry and memories follow real local interaction, shared native
training/raids, rescues and other observed events. Reciprocal adult partnerships
may support an injured partner financially. Established households can adopt a
bounded number of dependents, pay for care, reassign guardians after loss, and
retain family histories across generations. No family is fabricated during initial
enrollment. Family years default to 120 society days; the owner can choose 8–365
for new members. Each child's calendar is fixed when that identity is created.

A grown child who chooses a Hunter career still waits for an existing native
replacement vacancy with a matching native origin. The native factory supplies
fresh class, rank and progression under that child's existing UUID. It creates no
extra Hunter, cloned parent XP, inherited abilities or replacement equipment. Civil
dependents are lightweight records; physical civilian households are Phase 4.

## Spending and ownership

Gold comes from the native player, NPC or guild wallet. Auction bids and service
retainers are funded when accepted. Being outbid creates a real refundable payment;
offline recipients do not lose that entitlement. Claiming an item consumes its one
warehouse entitlement. An auction with a funded bid must finish; an unbid auction
can be cancelled. Keep inventory space available for claims.

Repairing needs the damaged held item and its native repair material in the other
hand. Crafting commissions need the actual ingredients for a registered recipe.
Enchantment needs the item and an actual compatible enchanted book. Brewing uses
the native brewing input, offhand reagent and real blaze-powder fuel. The quote
and execution share native validation, and a changed inventory requires a new
quote. Specialist reputation and actual working days determine eligibility and
completion; no recipe, enchantment or rare input is invented.

Managers receive pay for observed collection or completed-work reporting. A local
escort must be a nearby available independent Hunter; an accepted contract reserves
that Hunter from overlapping native work. The escort follows loaded local duty and
uses native ally/enemy relationships. It does not teleport, force chunks or take
an extra gate-travel role. Unused refundable retainers are returned when the
contract ends or is cancelled.

Insurance costs 350 gold for seven society days. Its nonrefundable premium enters
a finite pool. A real, uncancelled death can trigger one claim, bounded by that
pool and the policy's cap. Sponsorships reserve existing workshop funds or native
economic-guild treasury funds for a later actual recorded gate clear; expiry returns
unused reserves to the same owner.

Regional recruitment offices cost 500 native guild gold to open and 25 per funded
day, in addition to native signing bonuses and salaries. They use real local
candidates and the native contract manager. Closed borders, an unfunded office or
an ineligible current candidate prevents acceptance. Physical branch buildings
are not created.

## Laws, investigations and public information

Licensing, public power-use and property rules are national choices. International
recognition is directed and respects closed diplomatic relations. Civic permits
add to native rank, resources, gate ownership and team requirements; they do not
bypass those checks. Membership in a guild is optional.

Reports are evidence, not automatic guilt. Supported review needs verified evidence
or corroborating witnesses. Investigation work uses actual available personnel and
advances on society days. A funded investigation pays for completed case work
regardless of verdict; unused funds can be refunded. Public warrants and supported
repeat-offense guild sanctions constrain new native commitments, and expire or
clear with their supporting cases. Active commitments are retained safely.

Autonomous crime defaults to **off**. When explicitly enabled, bounded groups of
existing Hunters can undertake finite illicit transactions, private item deals or
paid secret research. Actual nearby susceptible officials can accept a 200-gold
bribe; real witnesses can expose that corruption and reopen tainted cases. These
activities use existing native people, money, items and law enforcement.

Public records separate registered rank, demonstrated achievements and private
state. News and rankings use actual native records or observed future events.
Concealed identities do not appear in the Hunter directory, disclosed academy
roster, broker dossiers or public standings. The unique player System, hidden
potential and private inventory/wallet contents are not public payload fields.
Owner-only family records and subject/witness case access are separate permissions.

Optional competitions default to **off**. Eligible competitive Hunters can agree
to a seven-day comparison of subsequent native raids. There is no artificial
combat result: absent participation, missed evaluation or an invalid entrant
cancels the challenge. Recorded wins can award public recognition and memories,
but generate no XP, gold or equipment.

## Saves, compatibility and verification

Simulation follows the native world cycle in bounded work batches. Closing the
world pauses it; reopening resumes saved work. NPC wallets and service escrow
share the native save. Separate vanilla player, guild and country files retain
their original persistence boundaries. Future/malformed extension data is
preserved and affected services stop instead of replacing it with new defaults.

The domain designs and exact limits are in [SOCIETY_LIFE.md](SOCIETY_LIFE.md),
[SOCIETY_CIVIC.md](SOCIETY_CIVIC.md) and [SOCIETY_COMMERCE.md](SOCIETY_COMMERCE.md).
The [acceptance matrix](PHASE3_ACCEPTANCE.md) names the native, optional-dependency,
rendered-client, packaging and persistence evidence required for promotion. The
[verification record](PHASE3_VERIFICATION.md) identifies the completed 0.5 release,
its exact artifact and its active-pack compatibility.
The [release procedure](RELEASING.md) publishes immutable artifact bytes, verifies
the installed pack, and only then changes the managed pack pin.
