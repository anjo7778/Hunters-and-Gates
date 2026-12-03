# Sans Authority/God continued verification — December 3, 2026

The continued working tree incorporates main at
`8d43d919c9f83d5b3a85f720662f972ffb258e42`. That main merge and the previously
integrated branch tip `9530202a1f2b77322aa5326f7724d5e2dad157ff` have the same
Git tree, `c50a84cfc5e4bc3730104c6736010f43488a3c72`.

These results bind to source commit
`712c1abb237047313bbd5ee6a3fc7c8869578214`, with Git tree
`e35044902ce1c2f75bc5195a42434a4f325d4186`. That published tree was verified
identical to local source commit `6a73e576ec03c284763461f2775ccf7309d3a1a9`.
This subsequent evidence commit changes documentation only. The final production,
native-test and client-test compilation passed after the stronger collision
control and native PlayerInfo lifecycle changes. The earlier [README](README.md), [results](results.json)
and [22-case native XML](native-focused.xml) remain historical evidence for
their stated source; those cases are not being reported as a fresh 22-case run.

## Completed and incomplete checks

| Check | Observed result |
|---|---|
| Full Python regression | 589 tests passed in 95.281 seconds; zero failures or errors |
| Java unit suite | 579 tests across 137 XML reports; zero failures, errors or skips |
| Supplemental native acceptance with the full mod pack | Both new cases passed; process exit 0 and complete XML |
| Positive Authority client probe compilation | Passed; execution remains unverified |
| Local unfiltered native attempt | 733 tests scheduled; final progress showed 9 passed markers, 1 active test and 723 pending; process received SIGKILL before a final XML report |
| Local focused rendered-client attempts | Both processes received SIGKILL before any rendered test ran; no rendered pass or accepted screenshots |
| Hosted rendered-client acceptance | Pending |

The new native report is [native-continued.xml](native-continued.xml), copied
unchanged from `continued-real-native-3.xml`. The separately scoped counts and
limits are also recorded in [continued-results.json](continued-results.json).
The XML contains exactly these two cases:

- `authorityCoordinationCompletesWithActualPaidBranchesNativeGuardsAndSingleColossus`
- `godQuestRequiresThreeRealPaidEncountersAndPersistsTheirNativeEvidence`

The Python run used `python -m unittest discover -s tests -v`. Its retained local
log is `/tmp/sans-authority-build-e613997ed3a6/continued-python-final-2.log`.
The native run used the existing test-only `huntersgates.gameTestFilter` with the
two method names above. This opt-in selection leaves the ordinary unfiltered
CI gate unchanged. A passing selector run establishes the selected cases only.

## Fresh God-quest evidence from real native actions

[SansGodQuestGameTests](../../../addon/src/gameTest/java/com/huntersandgates/test/SansGodQuestGameTests.java)
starts with a disclosed prior Authority qualification fixture. Earlier mastery,
trial witnesses and the prior Authority qualification are prerequisites supplied
by that fixture. The new God quest starts through its ordinary production API
with an empty evidence journal.

After that start, the test earns all ten quest goals through production observers
in three real encounter windows. Each of the six branches contributes a useful
outcome in every window. The three paid Osteoforge forms strike through their
original native weapon colliders, and the original native Guard blocks an actual
hostile damage event while consuming stamina. Vitality evidence follows actual
hostile wounds and paid healing. Bone, blaster, soul and spatial outcomes come
from registered paid native casts and actual target or movement changes.

The encounter windows are separated by 650 ordinary useful-outcome-free server
ticks. The test never inserts encounter identities, quest outcomes or completion
counters, advances the world clock artificially, or clears an ability cooldown.
It verifies 19 distinct useful events retained as 22 goal receipts, and 16
distinct original opening-payment receipts. Mana is initialized once; later
replenishment, if required, consumes an original native potion from a finite
supplied inventory. The final mana conservation assertion accounts for that
item restoration and every paid cast.

Ordinary claim attempts fail while evidence is incomplete. The completed claim
succeeds once and remains idempotent. God qualification still leaves Ascension
unfinished and Armageddon locked. Native world `SavedData` serialization and
reload preserve each partial journal, the final claim and earlier ownership
without creating Ascension.

This is a scripted native quest acceptance with staged, non-AI hostiles,
pre-existing skills/equipment and a prepared arena. It establishes the complete
new quest after the stated prerequisite fixture. It does not establish a human
journey from Awakening through all prior progression.

## One complete Authority Coordination room

[SansAuthorityCoordinationGameTests](../../../addon/src/gameTest/java/com/huntersandgates/families/sans/gametest/SansAuthorityCoordinationGameTests.java)
uses disclosed prior mastery/Transcendence setup, then performs native Soul
Warden selection, actual fragment delivery and consumption, and ordinary
continuous Authority admission. That real admission begins at Restraint.

Before measurement, a GameTest-only helper installs the disclosed two-room
prefix on the same admitted session and attempt identity. The production
session's existing `start()` prepares Coordination's actual geometry, travel
and first wave. The helper does not alter production admission or resume gates.
The test checks that all measured-room witness and counter fields begin empty,
and that neither an Authority completion certificate nor its world claim exists.
No measured proof is replaced after that point.

The measured room then completes through actual paid Bone Lance, Soul Impact
and Gaster Colossus actions, two original native guards, autonomous Colossus
damage and twenty paid upkeep intervals from the same body. Both authored waves
are cleared through real guardian deaths. The observed completion had 11 useful
outcomes across three branches, two guards, twenty funded Colossus seconds and
seven defeated guardians, after 1,210 ordinary server ticks. Native mana fell
from 13,200 to 7,040 with no refill. The full required sixty combat seconds
elapsed before the production checkpoint advanced the same attempt to its boss.

The room checkpoint creates no final Authority certificate or world claim.
Ordinary departure clears partial continuous-room progress. A native player-NBT
save/load round trip retains that reset and the genuine attunement without
restoring partial rooms or granting Authority.

The opponents are deliberately staged without AI for reproducible action and
payment checks. This proves one complete Coordination room with a synthetic
prior-room prefix. It does not prove the preceding rooms, the finale, or a full
uninterrupted human Authority playthrough.

## Player prompt and rendered evidence

Resistance's warning now reads: **“Soul strike incoming — use cover or defense.”**
The interruption instruction remains specific to the interruptible Soul chamber.
This is a text correction; combat behavior, objective thresholds and costs are
unchanged.

The compiled positive client probe is designed to retain a separate qualified
survival owner, four paid roots and six source-bound production-render phases:
Dominion active; Final Judgment bones and firing; Corridor apertures; Armageddon
warning and firing. Its original observer's negative admission remains separate.
The verifier requires original payments/cooldowns, native claim accounting,
cleanup, exact owners and sources, and bounded damage. Final Judgment must retain
its captured target while an eligible, unselected hostile introduced after
target capture intersects the actual published firing-bone geometry and receives
no copied damage. Armageddon instead requires observed hostile geometry outside
its firing rays; that control does not claim Armageddon has a single exclusive
victim.

The separate owner must also have an actual client `PlayerInfo` profile observed
before rendering. Cleanup must remove that owner's entity and profile while
preserving the original observer's profile and native state. The shared Python
fixtures now satisfy that complete contract using openly synthetic parser data
and six distinct PNGs; all existing mutation assertions remain active.

Those parser fixtures and successful client compilation establish no actual
framebuffer acceptance. Both local startup attempts ended with SIGKILL before
any rendered test ran. The first lasted 22.05 seconds with peak RSS of
1,092,448 KiB; the second lasted 20.95 seconds with peak RSS of 1,313,184 KiB.
Hosted execution is still pending. The client prerequisite fixture itself
discloses synthetic prior room/mastery witnesses and synthetic God observations;
it must not be presented as the real-action God-quest acceptance above.

## Remaining verification boundary

The interrupted 733-case run has no final XML and is not a full-suite pass.
Its nine progress markers are not a replacement for a completed report.
Neither rendered-client startup attempt has a pass. The normal hosted gates remain
required for the final bound source.

The new native tests exercise serialization round trips within a running server;
neither closes and restarts an actual server process. They do not establish a
natural human playthrough of all Authority and Ascension rooms, crowded-combat
balance, or the separate Motion Lab cinematic timeline.
