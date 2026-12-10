# HunterLife gameplay integration

This optional adapter binds only the reviewed `hunterbond 4.17.0-beta1` archive
and the existing `hunter_society 0.17.0.14` archive, including exact filenames,
sizes and SHA-256 hashes. Missing or changed providers leave the native paths
untouched. It does not add an awakening, rank, relationship, rescue or death
authority, and it does not edit either donor archive.

Qualification remains in progress on
`8e30328b2ccbe29530409148aaac80bf4f4e8ab0`. All eight named HunterLife cases pass
within the complete 1,029-case native HunterLife run, its same-source baseline
passes, and both original five-case Wukong gates pass. The targeted ten-case
diagnostic also passed. Combined native qualification, all complete rendered
profiles and actual contacts-frame acceptance remain pending. See the
[current status matrix](SLR_GAMEPLAY_COMPATIBILITY_STATUS.md); these native
results do not qualify client navigation or pack activation.

## Existing handset and native contacts

The existing HG smartphone's People page exposes **Hunter contacts** when the
reviewed integration is present. A handset must already be bound to the actual
player before it can satisfy the native device check. Original native handsets
continue through the donor's own check.

The action constructs the real `HelpRequestPayload`, closes the HG screen for
the native response handler, and sends the normal request. HunterLife creates
its own `CallScreen` and `PhoneLockScreen`; its own unlock, contact list, affinity
requirements and help actions remain authoritative. A synchronous send failure
restores the HG parent. The action does not create contacts or grant a friendship.

The rendered probe exercises the actual main-hand route, saves/rejoins through
the original full client plan, then exercises the off-hand route. It verifies
the original book, progression and hands before and after native UI navigation.
Four frames use the original capture engine and donor pixel requirements, with
exact screen-instance and frame bindings. Empty native books are valid; this
does not claim an earned relationship unlock or persistence of a nonempty book.

## Duties retain their native owners

Native companion command, order-goal, squad and help-arrival paths consult the
existing native operational state and paid HG work before redirecting an NPC.
Active paid security, workshop and refining duties are not released by a
companion request. Native dismissal remains available to the existing recruiter.
Ordinary conversation and gifts continue through HunterLife's own authorization,
consumption, replay and affinity rules.

The native scenario creates a funded security contract and checks original
command/arrival rejection, native goal eligibility and original squad tick
behavior around that commitment. It preserves the original item and payment
owners; it does not replace a paid worker with a duplicate actor.

## Canonical companion and rescue handoff

HunterLife already preserves bond history on ordinary entity departure and
arrival. The adapter adds a full `HunterData` handoff only at native Hunter
Society canonical retirement and reconstruction. Normal chunk unload and
terminal death do not create a new pending handoff. Vanilla entity NBT remains
the owner of normal physical entity persistence.

Native rescue state lives outside `HunterData.CODEC`. During a pending native
rescue or recovery clock, the adapter therefore adds one bounded, allowlisted
compound to the existing native `HunterMemory` snapshot. Native save/load
persists that same compound; no second saved-data container or death ledger is
created. It retains the verified original body UUID, health/AI state, native
progress, miracle decision and absolute native clocks without restarting them.

Only the same authoritative active profile can restore the pending snapshot.
A live UUID conflict, malformed required native fields, failed restoration or
the native death-ledger veto refuses the complete native materialization.
The original `addFreshEntity` must succeed and the level must resolve the exact
body before the pending compound is consumed and native memory marked dirty.
SLR initializes final level attributes during that admission, so captured health
is restored afterward, capped only by the final native maximum. A post-admission
identity or rescue-state mismatch removes only that new body and retains the
original native memory entry for retry through the actual leave callbacks.
Native join observers resume the existing rescue under the original UUID.
Ordinary healthy reconstruction keeps the donor's fresh-body UUID behavior.

The lifecycle case reconstructs during actual held-rescue progress and again
inside the original recovery cooldown. It exercises occupied UUID rejection,
incomplete snapshots, an actually canceled entity admission, save/load of the
pending native snapshot, a successful retry, and terminal subsequent lethal
damage. It never calls native rescue `begin` to simulate a resumed rescue or
awards recovery outcomes itself.

## Qualification scope

The eight named native cases are required independently of the same-source
baseline comparison by the targeted HunterLife/combined verifier. Positive
relationship cases disclose a prepared existing relationship; they test real
native actions without claiming a survival-earned friendship. The player rescue
case explicitly enables native `bleedInSingleplayer` in its isolated fixture
and restores it afterward. A separate case preserves the actual disabled
single-player default. Native custody coverage first verifies Crime's shipped
parity configuration, which permits restraint application without a vulnerability
requirement. It then selects only the documented `low_health` gate and raises
configured downed health above its numeric fallback, so the reviewed downed-state
adapter is necessary. All fixture overrides are restored afterward, including
`bleedInSingleplayer`, `bleedingHealth` and Crime's `vulnerabilityGates`. This is
not a claim that the shipped parity preset rejects healthy subjects.

Compilation and source review do not qualify these scenarios. The complete
original native suites, exact provider witnesses, named lifecycle cases, full
rendered suites, contacts frames and Wukong companion verifiers must pass on
their recorded source. Codec round trips do not claim a saved server-process
restart. Managed pack activation and GitHub publication are separate actions.
