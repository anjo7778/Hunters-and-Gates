# Monarch identity disclosure

All nine supported Monarch identities are concealed by default, for players and authenticated NPC holders. Awakening does not publish an identity to the Association, remote rankings, or another player’s inspection. Actual native identity, claims, powers, resources and progression remain unchanged.

## Player controls

Use **Power Settings → NPC mastery → Your Monarch identity** and choose **Conceal**, **Reveal**, or **Status**. The server confirms the result in chat. These personal controls do not require permission to edit world settings.

Commands provide the same controls:

- `/huntermonarch identity status`
- `/huntermonarch identity conceal`
- `/huntermonarch identity reveal`

Revealing declares the actual earned identity to nearby visible observers. It does not grant a Vessel or Authority. Concealing stops new formal disclosure; existing witnesses remember the identity. Inspection shows a previously witnessed identity without revealing its current concealed Authority tier. Visible combat actions remain visible.

Public inspection no longer exposes candidacy, private research, retainer inventories, or development counters. It handles both players and NPCs and requires an actual local visible target.

## NPC choices

NPCs start concealed. An ambitious, less restrained NPC may voluntarily display its identity under immediate combat pressure and conceal it afterward. Manual choices override this automatic behavior. NPC decisions do not reveal an identity merely because it awakens.

World operators can select a loaded authenticated NPC using:

- `/huntermonarch identity npc <entity> status`
- `/huntermonarch identity npc <entity> conceal`
- `/huntermonarch identity npc <entity> reveal`
- `/huntermonarch identity npc <entity> automatic`

Ordinary players cannot use this administration branch to change other characters’ choices. The controls never assign an NPC identity or bypass its native claim.

## Knowledge and persistence

Disclosure and individual witness recognition are saved privately in the overworld, keyed by the stable player/profile identity and the specific Monarch identity. NPC presence replacement does not create a new owner. New observers do not inherit another observer’s knowledge, and changing identity does not inherit the previous identity’s publicity.

Observation requires a living non-spectator observer, the same dimension, loaded line of sight and at most 32 blocks. Public inspection is limited to 12 blocks. Real entity tracking and bounded observation pulses update local recognition. Reveals are local, not world announcements. Stored witness sets are bounded to 512 entries per identity; a saturated record does not add new remembered witnesses.

Remote Association and ranking projections do not automatically gain Monarch labels when a character displays their identity somewhere else. Ordinary registered rank and public career information retain their existing rules. Local NPC nameplates can display voluntarily revealed Monarch progression; stale generated titles are removed on entity loading before tracking. Invalid saved disclosure data is preserved and public disclosure fails closed.

## Verification

At `f18cbac`, the focused native suite passes all six exact cases: the nine-player and nine-NPC matrices, ordinary player command permissions, refused foreign administration, manual/autonomous NPC decisions, remembered witnesses, malformed saved-data preservation, stale-nameplate loading, and existing Frost/Iron combat/progression controls. These tests supply explicit earlier native identity prerequisites; they do not establish autonomous progression through the whole game.

At `28c5054`, all 1,264 JVM tests in 279 suites and client-test compilation pass. All 119 selected native Monarch integration cases pass in three exact batches. At `8467291`, all 633 Society-absent native cases pass in a fresh disposable world after the isolated Iron test fixture received scoped tickets and its own test clock. The prior two 632/633 failures remain retained. Independent inspection of the actual disclosure save retained 87 entries covering all nine identities; this is a disk-save observation, not a process-restart claim.

Personal Authority trials are solo, with genuine owned summons allowed. See the [current personal-trial guide](MONARCH_SOLO_TRIALS.md) for entry, isolation, original equipment and return recovery. The actual client gallery run `finish-monarch-privacy-client-2` exercises Reveal and Conceal through the rendered settings controls and observes the server's saved disclosure state, with Authority unchanged. It passes 379 focused checks and retains 34 captures; this is a focused gallery result at its recorded source and diff, not complete client acceptance. The final all-nine progression, native regressions, actual separate-process disclosure persistence and rendered controls are recorded in the [completion evidence](verification/monarch-authority-20261208/monarch-completion/README.md).
