# Phase 3.17 / Phase 4 physical history integration

## Source identity and scope

- Phase 3.17 parent #57: `e3343fe5ed1c53651ccd956b9591c9d193f870fa`.
- Phase 4 parent #52: `e5c9575f2b0721eecfd25c4be5f287c915ee7b50`.
- Two-parent integration commit: `b7d5dff6c453676e2f00b3da2876996aab83c745`.
- Original integrated tree: `f94c2d45879ed2861b37bc9297b77ced005c5f0a`.

Complete recursive tree verification: 1,089 leaf files, 1,083 exact
intended parent blobs/modes, six reconciled overlaps (HuntersGates,
SocietyClient, NativeMonsterGateBridge, SocietyPortal, SocietyServices,
and the native Society mixin list). No parent file silently discarded.
The city and transport owner schedulers still run before the existing
history drain. Both original branches remain unchanged.

## Physical history implementation

City civil incident reports now have separate historical roots for
gate breaks, escaped monsters, fires and road accidents. The existing
bounded native city dispatcher supplies observed evacuation, response,
recovery and closure stages. Recovery and closure require actual native
resolution, and a late observation does not invent intervening stages.
Source IDs and first observed Society cycles survive save/reload.
The public archive and causal crisis timeline show these records
without citizen, responder, owner or vehicle identities. These civil
response records are separate from the Monster Society ecology
projection; neither creates a second incident or issues rewards.

The existing city reconstruction path still owns paid repair jobs
and block changes. History observes work only after at least one
successful paid restoration; an exhausted cursor or an explosion
threat list is not reconstruction evidence. A completed job with
skipped/unrestored blocks is recorded as partial; a job restoring every
recorded block is recorded as completed. No new fees, items, money,
block writes or repair privileges are introduced by the observer.
Repair history is deliberately independent of disaster closure unless
the native owner supplies a reliable incident-to-job link; no arbitrary
repair is claimed as the consequence of a particular gate break.

The physical memorial is a small stone pedestal and waxed sign in an
existing completed, public, unlocked, unrented park. At most one receipt
per park; its cause is an archived public city closure in that region.
The exact active facility and matching public property are checked.
The reserved corner must match the existing template ground and empty
air, be loaded and within the border, and contain no living/collidable
occupants. No chunk tickets, private building modification, generation
policy changes, treasury changes or forced creation. The sign names
the observed incident type and closure-observation cycle without actor
names. A successful write of both blocks and both waxed sign faces
precedes the history receipt; failed admission rolls back only this
attempt's newly placed blocks. Replay of an already placed sign needs
the exact marker and matching inscription on both faces. This is a
record of installation, not a promise of indestructible monuments or
cross-file crash atomicity. The public property owner retains block
protection; no automatic replacement after a retained receipt.

The automatic memorial type in this candidate is specifically a city
recovery remembrance, not a full public statue system or memorial
for every deceased Hunter. Individual memorial attribution and
optional player rescue/reconstruction objectives require further
native attribution and presentation work. Existing optional recovery
survey objectives do not substitute for real rebuilding.

## Verification gates

Added CityChronicleSmoke to the independent Java 21 history workflow:
causal stage evidence, stable first dates, no invented intervening
stages, no false full restoration, exact-region memorial receipts,
privacy and replay across codec reload. Added a native city GameTest
using the existing explicit disposable facility fixture: real park
blocks, rejected unverified closure, preservation of an existing
replacement block, living-body obstruction, actual pedestal/sign,
wax/readback, duplicate rejection and persisted receipt. The new tests
are authored, not executed on this candidate.

Upstream Phase 4 run [46932755847](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46932755847)
passed ordinary addon/native/client jobs but failed the modern
native optional-Society-absent job and actual rendered journeys job.
Do not replace that failed evidence with a green unrelated smoke.
The isolated integration does not fix those upstream acceptance gates.

The independent history, smartphone and founding candidates remain
separate. Native city history hooks, real generated-park placement,
rendered memorial readability, paid reconstruction/reload and combined
release testing still require verification. No main merge, version
change, publication or managed-pack activation is proposed.

## Individual Hunter memorials (additional implementation)

The ready-facility dispatcher now also admits a limited number of individual
Hunter monuments in completed public parks. Three distinct unused park
corners are reserved for these plaques; the existing crisis remembrance uses
its original separate corner. Nothing is added to the city-generation template
or to unready facilities. The native runtime requires all of the following:

- An archived, publicly disclosed, committed HUNTER_DECEASED event; the
  event must equal the projection of the civic owner's exact derived death
  receipt for the retained memorial, Hunter, country and death cycle.
- The current native profile exists, is genuinely deceased and noncanonical;
  the civic registration is deceased, nonplayer and nonconcealed. The retained
  memorial name must equal the currently disclosed civic name.
- Healthy same-seed region and actual ready public park ownership, no rental
  or lock, loaded/template-matching ground and empty physical space.
- No existing receipt for this Hunter or this physical park slot. Only the
  actual waxed sign installation/readback supplies the new receipt.

Public names fitting the bounded literal two-line inscription are preserved.
Names that cannot fit the initial ASCII inscription policy (including long,
non-ASCII, anonymous and multiline names) are deferred rather than truncated
or replaced with invented identities. This policy is a provisional display
limit, not a restriction on native character names. The monuments are
historical records of a death, not a guarantee of perpetual NPC status.
Player characters, canonical identities, removed native profiles and
currently concealed people are not commemorated by this implementation.
Do not expose later concealed player information through permanent signs.

An append-only, weak-key derived index consumes at most 128 archived events
per scan; candidate reads are capped at eight deaths and the native
dispatcher can attempt three slots per candidate and install at most one
individual monument per visit. The index is reconstructed after reload and
no new placement occurs until all prior slot receipts are known. Each
successful receipt has a deterministic Hunter identity, exact slot identity
and direct causal link to the archived death. It is anonymous in the public
archive projection; the physical name comes only from the current public
civic record. The same protected plaque placement/readback path is reused
for both city and individual memorials. Failed physical admissions do not
mint receipts; removal of a historical plaque is not automatic permission
to reuse a commemorated slot or recreate a monument.

Added HunterMemorialSmoke to the independent Java 21 workflow and a native
city fixture exercising the real civic death publication with explicit
fixture identities, physical named plaque and readback on both waxed faces,
anonymous-name rejection, concealed-death exclusion, separate city corner,
duplicate rejection and serialized receipt. This is an authored fixture,
not a played native NPC death or rendered monument result. The new rules
and native tests are not yet executed. The local environment cannot resolve
github.com for a complete checkout. The preceding queued city candidate's
runs were cancelled after updating this branch; verify only the final head.
Still required: actual autonomous native death-to-park integration and
generated-city/rendered readability, city response and repair acceptance,
optional native player rescue/repair attribution, combined-source release
verification. Production version and pack pins remain unchanged.
