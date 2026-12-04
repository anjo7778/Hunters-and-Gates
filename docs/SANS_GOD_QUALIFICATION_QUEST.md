# Earned God-qualification quest

This is the user-authorized qualification quest that fills the previously missing
pre-Ascension prerequisite. It is contributed by Hunters & Gates and uses actual
native combat outcomes and the existing world-power storage owner. SLR 1.3.3 does
not expose a built-in God-ascension grant API. This quest does not change the
player's native rank display, native job, stats, level, mana or other resources.
The amounts below are the new addon quest baseline; they are not claimed to be
native SLR God-rank requirements or a previously implemented upstream feature.

## Entry, evidence and claim

After legitimately claiming True Authority, use `/hunterjudgment god start`.
Start, every accepted observation, final claim and later Ascension eligibility
revalidate native System ownership, the actual finished Soul Warden job, the
separate new Transcendent qualification, Authority trial certificate and the
world owner's committed Authority receipt. Ordinary level or an old learned
Authority skill does not satisfy those requirements.
Starting, earning evidence and claiming require a living survival player using
ordinary native resources, an eligible owned Sans family and a healthy world
policy journal. No additional numerical level threshold is invented here: the
existing Transcendent admission and native job requirements are still checked.

The initial quest baseline requires new useful outcomes after its explicit start:

| Objective | Required new evidence |
|---|---|
| Bone | Useful hostile damage in three separate combat encounters |
| Blaster / Colossus | Useful beam or funded summon damage in three separate combat encounters |
| Soul | Successful useful control in three separate combat encounters |
| Spatial | Useful travel or a real evasion in three separate combat encounters |
| Osteoforge | Paid native weapon hits in three separate combat encounters |
| Vitality | Actual hostile wounds healed in three separate combat encounters |
| Native arsenal forms | One genuine paid native hit with each of Spear, Staff and Eclipse |
| Native defense | One genuine paid native weapon defense |

Every objective requires actual hostile pressure. Each branch receives at most
one credit in the same encounter, even if additional targets are struck. A goal
also retains a 100-tick minimum interval between its accepted outcomes. Each
outcome must have magnitude at least 1 after the source calculates actual useful
damage, prevention, displacement or healing. The shared native
encounter owner determines encounter boundaries; client packets do not supply
encounter identity. Each of the six branch objectives needs three encounters;
they may be the same three encounters if every branch is used usefully in each.
The same native weapon hit can advance Osteoforge and its one active form. This
produces ten objectives and 22 retained goal receipts from at least 19 accepted
events. The form and defense objectives each need one encounter; there is no
extra requirement to use a fourth encounter for defense.

The existing `PowerMasteryEvents` encounter owner starts a new encounter after
more than 600 ticks without a useful recorded outcome or when the server level
changes. These are the same encounter boundaries used by branch mastery. A
natural run therefore cannot create new encounter IDs merely by selecting a
different target. The quest accepts observations at the current server tick,
strictly after its last accepted event; same-tick and replayed events do not
advance it.

The authored goals recognize the following registered Sans roots. Other
techniques retain their usual behavior but do not silently substitute for an
authored quest objective.

| Objective | Recognized technique IDs |
|---|---|
| Bone | `bone_barrage`, `sans_bone_lance`, `sans_bone_spikes`, `sans_bone_wave`, `sans_bone_storm` |
| Blaster / Colossus | `gaster_blaster`, `sans_twin_blasters`, `sans_blaster_wall`, `sans_blaster_formation`, `sans_crossfire`, `sans_concentrated_judgment`, `sans_gaster_colossus` |
| Soul | `sans_blue_soul`, `sans_soul_grip`, `sans_soul_crush`, `sans_soul_immobilization`, `sans_gravity_reversal`, `sans_soul_slam`, `sans_karmic_retribution` |
| Spatial | `shortcut`, `sans_chain_shortcut`, `sans_emergency_shortcut`, `sans_instinctive_dodge` |
| Osteoforge, each form, and native defense | `sans_osteoforge`, with the actual paid native weapon and active form evidence |
| Vitality | `sans_soul_restoration`, with actual recent hostile-wound healing |

The existing source checks continue to reject neutral damage, training/farm
targets, temporary summons, rejected actions and useless outcomes. Phase 6
physical training sessions and their simulated enemies are explicitly classified
as training in the shared outcome observer. The real-only God quest and branch
certificates reject that evidence; ordinary challenges explicitly authored with
`allows_training` still accept appropriate practice. The recent-wound observer
retains simulation provenance after exiting the facility and does not mix it into
a later real-wound credit. Healing comes
through the shared observer of actual recent hostile wounds and cannot count
overheal or self-harm. Osteoforge evidence retains the actual paid native weapon,
form and source checks. Creative/free resource usage cannot advance the quest.
Neither prior Master certificates nor evidence earned before starting is copied.
The observed technique must be a registered Sans root actually learned through
the native skill owner. Hostile pressure alone does not make an unlearned or
unrecognized technique eligible.

Use `/hunterjudgment god status` to inspect the ten objectives, then
`/hunterjudgment god claim` once they are complete. These player commands need no
operator permission and operate only on the caller. A completed claim qualifies
the player to attempt Ascension; it does not complete Ascension or grant Gaster
Armageddon. The ordinary Ascension trial and all its native payment, encounter
and victory requirements remain necessary.

## Durability and compatibility

The existing world-power owner stores one versioned, owner-bound quest journal.
It retains at most 22 goal receipts and is capped at 16,384 characters. An
explicit attempt identity and start tick distinguish the new quest from old
progression. Canonical decoding rejects unknown schemas, duplicate IDs, malformed
counts, mismatched witness sets and oversized journals without resetting them.
Compare-and-set writes retain the earlier journal if concurrent state changes.
They also enforce monotonic evidence, the per-goal 100-tick cadence, a single new
event, and the only permitted joint update: Osteoforge plus one active form. A
direct completed snapshot, unrelated branches attributed to one event, a reset
or a second claim is rejected.

Ordinary save/rejoin and death do not erase earned quest evidence. A final claim
is idempotent and immutable. The claim alone cannot bypass revoked/missing native
prerequisites; those are queried again when qualification is used. The quest
stores no shadow native job, duplicate family owner, second inventory or currency.

## Verification boundary

The focused component suite exercises explicit start, no retroactive credit,
hostile pressure, one credit per encounter, minimum cadence, replay rejection,
all six branches/forms/defense, bounded canonical persistence and one-time claim.
The qualification helper supplies disclosed synthetic server observations to
exercise the real journal and eligibility path. Its observations use the actual
current server clock and real start/observe/claim APIs; it contains no production
qualification flag. This helper also prepares the rendered owner's prerequisites.

A separate native God-quest case starts with an empty quest journal after
disclosed prior Authority qualification. It earns the six branches across three
encounters, all three forms and native defense through actual paid casts, native
weapon colliders, a real guard and actual hostile wounds healed. Native mana
potions supply finite replenishment; no ability cooldown is cleared. Its initial
neutral hand equipment leaves ordinary native item deliveries free to enter
other inventory slots, and production cleanup must restore that original hand.
The [continued validation record](verification/sans-authority-god/continued-validation.md)
describes the distinction between these two fixtures. The separately
[verified native inventory correction](verification/sans-authority-god/continued-native-inventory-fix.md)
records why the neutral starting hand is necessary and its full-suite result.

Controlled opponents and prior qualification do not establish a complete natural
human progression through the higher trials. Native SavedData serialization is
not an actual server-process restart. This document describes the authored rules
and fixture scope; pass results belong to the build and GameTest logs for the
exact source under test, as tracked in
[draft PR #196](https://github.com/anjo7778/Hunters-and-Gates/pull/196).
