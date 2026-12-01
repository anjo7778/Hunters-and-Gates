# Native Hunter lives, careers and relationships

This module extends the existing Hunter Society population. Every biography uses
the existing `SocietyHunterProfile.hunterId`; it does not spawn a second population,
change native hidden power, duplicate XP, or create a separate wallet.

## Careers that affect behavior

Existing biographies are adopted without rerolling their careers, traits, money,
equipment or progress. Canonical characters and native operator assignments keep
their existing roles. New generic awakenings can choose a combat career, teaching,
research, blacksmithing, enchanting, alchemy, equipment engineering, Association
service or civilian life. After at least seven committed native cycles, a cautious,
dissatisfied or repeatedly injured ordinary Hunter may choose a safer profession.
A sustained native training/raid record can lead to an instructor career.

Noncombat careers are excluded by the actual native availability and public
contract methods, including the independent seeker pipeline. A career cannot be
changed during a raid, reserved contract or independent trip. The native combat
AI remains available for self-defense. Existing native staff roles retain their
upstream behavior. Commission production reads the specialist career and actual
work history; merely remaining idle grants no extra XP, salary or equipment.

Native status, injuries and operational state determine the displayed daily
routine. Existing native payroll, retirement, recruitment, replacement, equipment
and recovery remain owned by Hunter Society. Retired/deceased identities remain
as history records. New native identities can take up a compatible local
professional legacy; the extension copies no level, power, inventory or money.

## Academies and earned instruction

Country academies are organizations with real native instructors and at most four
students per mentor. A student needs a compatible specialty, the same residence,
an active instructor at least five native levels ahead, idle native status and
sufficient native money/fatigue capacity. Neither guild membership nor a new
progression system is required. Mentor acceptance and tuition authorization read
the current country registration directly, so a same-day international migration
cannot authorize a lesson using the biography sweep's older residence.

A completed lesson transfers tuition from the student's native `marketGold` to
the instructor's native `marketGold`, increments the student's actual native
training counter, invokes the existing native training XP rules once, and charges
native fatigue. The counter is incremented before the native award, matching the
existing growth adapter's contract. The student, teacher and lesson replay
checkpoint share the same native saved-data transaction.

The native guild-training hook records which students actually trained. A pupil
who already trained through that path, or already completed an academy lesson,
cannot obtain a second academy award that native day. Unaffordable lessons do
nothing. No wall-clock catch-up runs while the world is closed.

These are functional offscreen academy organizations. Generated academy buildings,
classrooms, physical instructor workstations and transport remain physical-world
work in Phase 4.

## Relationships and knowledge

Relationships start empty. The native raid/training completion hooks compare
before/after counters and record only actual participants. Nearby, idle, visible
native Hunters can converse once per native cycle. Player conversations require
the actual matching loaded Hunter within eight blocks and line of sight; they
update Hunter Society's existing player opinion rather than adding a second
player-relationship owner.

Repeated interactions change trust, affection and rivalry. Serious recorded
rivalry can decline an actual native independent-party proposal; the whole team is
declined so its native power/composition calculation is never silently weakened.
Each relationship has monotonic source checkpoints, preserving replay protection
after old descriptive memories have been pruned.

Noncanonical adult NPCs may independently opt into romance. A partnership requires
both choices, at least twelve actual interactions, high trust/affection and low
rivalry. Canonical characters and identities without established adult biography
do not receive automatic romantic relationships. Partners can make a real,
conserved native-gold payment to support an injured partner. Actual native death
creates bereavement and a retained memorial; actual betrayal can end a partnership.

Private conversation, romance, bereavement and family-support memories are omitted
from public biography history. No public view includes hidden potential, private
power state, player System data, exact strength or an omniscient private inventory.

## Families and generational continuity

Established consenting adult households can choose to adopt a child after one
family year together. Both parents must have a known adult biography, common
current country of residence, sufficient existing native money, loyal disposition
and no current native trip or mission. This decision follows a real relationship;
enrollment does not create a partner or child. Each household has at most two
children, separated by at least two family years. The whole world retains at most
2,048 dependent records. Adoptive parentage is explicit; the native game does not
provide a biological parentage model.

A dependent has a stable UUID, name, two parents, guardian, birthplace, native
origin, age, career preference and saved care history. An unawakened child has no
combat profile, power, inventory, equipment, wallet or physical entity. A family
year defaults to 120 committed native cycles. The owner can configure future
birth records between 8 and 365 cycles per year; an existing child's year length
is fixed so later configuration cannot silently change their age. Existing generic
adult biographies age on the same default calendar. Canonical characters with an
unknown age are not assigned an invented age.

Care consumes one actual gold from a living guardian or parent on each processed
native day and records that exact expense. No elapsed wall-clock payments accrue.
Unfunded care records hardship rather than creating currency. After native death
or removal of a guardian, the service chooses the surviving adult parent, an
existing adult relative, or an actual local Association professional. It never
invents a guardian Hunter; an unmatched dependent remains explicitly without an
assigned guardian. Birthday, guardianship and awakening changes create private
family memories. Saved ancestry excludes parent/child, sibling and shared-ancestor
romance, including adoptive relationships.

At eighteen a child becomes an adult civilian. Those who chose a Hunter future
wait for an actual compatible native independent-population vacancy. The extension
can supply the existing family UUID and name to that already-authorized native
factory, before the native profile is constructed. The candidate must match the
factory's native origin, preserving its country/rank population balancing. The
native owner still chooses rank, class, initial progression and gear, inserts the
profile and controls its population cap. The family registration checkpoint is
committed only after the native owner inserted that same identity. Passing time
cannot create an extra Hunter, and parents' XP, power, abilities, money and equipment
are never inherited. Adults who choose civilian life remain civil records. A grown
registered child can later form another valid household, preserving the same tree
across generations. Professional succession remains distinct from family lineage.

Family records and native money/profile changes share the native saved-data
transaction. Initial family nationality is replayed before ordinary country
registration when the separate country ledger has not yet been saved; an existing
nationality is never overwritten. Family details are available only to authorized
private/owner views, not the public Hunter directory. The family setting pauses
new household creation, civil care and native awakening offers while preserving
the existing records.

## Persistence and work limits

The life checkpoint is stored inline in native `HunterSocietySavedData`, alongside
the native profiles and money it affects. Pending IDs, cursor and native cycle
survive save/load. Removed native identities become inactive records, never a
second active population. Future or malformed data is rejected for preservation
by the enclosing service save layer.

The adapter processes at most the caller's budget, capped at 32 profiles, and a
one-millisecond soft deadline per tick. Snapshot creation happens once per native
cycle. Candidate mentors and professional predecessors use regional indexes.
Limits are 16,384 biographies, 16 relationships per identity, 32,768 relationships,
24 descriptive memories per identity, 64 country academies and four pupils per
mentor. Public views and loaded interaction searches are bounded. The extension
does not load chunks or move/materialize NPCs for social simulation. Family care
has its own saved cursor, a four-dependent budget and half-millisecond soft deadline.

The life JSON decoder has a 512 MiB absolute ceiling, without preallocating that
size. A conservative arithmetic bound for all permitted records simultaneously
is 437,043,200 bytes (about 417 MiB): it includes all 16,384 full biographies with
24 memories each, all relationship replay streams, all sixteen personal visitor
checkpoints, every instructor in every historical academy, 2,048 dependents and
both pending-work queues. Narrative strings reject control characters and the
two JSON-escaped Unicode line separators; event metadata is ASCII. This makes
the UTF-8 width bound enforceable rather than relying on typical English text.
Ordinary worlds store only their actual records and are far below this ceiling.
The arithmetic test verifies the full bound and maximum-width representative
records without constructing a several-hundred-megabyte fixture. No histories
are discarded to fit an undersized decoder.

## Verification

`LifeStateTest` exercises identity preservation, interrupted work, no elapsed-time
rewards, monotonic event replay, bounded memories/relationship degree, adult mutual
partnership, bereavement, academy capacities, real-outcome requirements, reversible
career decisions, native-identity succession and strict save validation.

`FamilyStateTest` exercises native-cycle aging, fixed existing calendars, household
capacity/spacing, interrupted care checkpoints, multigeneration identity,
kinship exclusions and malformed lineage rejection.

`NativeSocietyLifeGameTests` exercises transformed native availability/contracts,
paid native academy progression and save/load, actual raid/training callbacks,
same-day training denial, and native independent-party selection under rivalry.
`NativeSocietyLineageGameTests` creates households from actual native shared raids,
verifies native-gold care and guardian succession after actual native death, and
uses the real native population filler to prove that a grown child retains its UUID
in exactly one authorized vacancy without inheriting a parent's progression or gear.
Both native tests reload the actual combined save, including family checkpoints.
These tests must pass with the full pinned native pack; pure state tests alone do
not establish Minecraft integration. Human interaction feel, physical academy
buildings and representative long-running population performance are separate
acceptance claims.
