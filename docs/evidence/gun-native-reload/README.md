# Native duty firearms: completion evidence

This follow-up starts from frozen source `291dbfaac7209d9a0e5bd954c28c72776aac979b`.
It implements and tests the remaining finite-ammunition and native NPC equipment
paths on `implementation/gun-native-reload`. The frozen candidate is unchanged.

## Resulting gameplay contract

The existing civilian and Hunter professions, licenses, wallets, auctions and
warehouse remain authoritative. Eligible public-duty workers purchase original
registered firearms and compatible finite ammunition from actual listings. No
listing means no supply. Only the exact owned item is projected into a loaded
NPC's hand; temporary views cannot become a second market item.

TaCZ owns ammunition extraction, reload timing, chambering, projectiles and bolt
actions. Infinite-reload, dummy-ammunition and inventory-ammunition gun definitions
are excluded from this duty integration. A competing compatible loose stack or
ammo box prevents loading, including a box inserted after reload begins. The
pre-native-tick check releases invalid projections before delayed native feeding.
Legitimate finishing continues after the paid stack is exhausted.

Native Hunter draw/sheath and vanilla Villager trade-display behavior now respect
the exact authorized duty views. Off-duty trading and ordinary owned equipment
continue through their native behavior. Role revocation, changed ownership, stale
presence and native raid priority end the duty projection. Unrelated armor is
preserved.

Conventional firearms still do zero damage to classified magical beasts,
independent of rank or whether the shooter is awakened. NPC firearm retaliation
continues to require a recent actual ordinary hostile attacker, native line of
sight and the existing bounded range. These changes add no replacement damage
system or separate ammunition economy.

## Focused native evidence

| Report | Coverage |
| --- | --- |
| [purchase-collector-red-gate.xml](purchase-collector-red-gate.xml) | 3/3: actual funded auction settlement, controlled post-admission collector recovery, native Red Gate journey |
| [transport-stock.xml](transport-stock.xml) | 6/6: ferry/rail checks and finite stock reconciliation, persistence and retirement |
| [native-reload-and-equipment.xml](native-reload-and-equipment.xml) | 4/4: paid M1911 reload/fire/recovery, paid M700 native bolt/fire/recovery, Hunter duty draw/sheath, ordinary equipment wear/sheath |
| [native-duty-observations.txt](native-duty-observations.txt) | Native scenario observations: ten M1911 rounds produced ten projectiles; three M700 rounds produced three projectiles |
| [full-native-tacz.xml](full-native-tacz.xml) | 618/618: complete unfiltered native suite with the full pack, city, transport and optional TaCZ runtimes |
| [full-native-without-tacz.xml](full-native-without-tacz.xml) | 530/530: unfiltered full-pack baseline with Society present and TaCZ absent; city/transport profiles disabled |
| [full-native-without-society.xml](full-native-without-society.xml) | 325/325: unfiltered full-pack baseline with Society absent and actual TaCZ present; city/transport profiles disabled |

Both paid firing scenarios reopen the actual native saved-data envelope and
rejoin a body saved before the first shot. The older higher-ammunition body cannot
restore the spent round. Further native retaliation attempts after exhaustion
produce no additional projectile. The M1911 scenario also rejects compatible
boxes both before and during a native reload. Both scenarios exercise the actual
vanilla trade-display helpers plus the normal off-duty control.

The imported stock test was moved into the test module's own package, fixing the
diagnostic branch's production/test package collision. The city fixture now checks
all 140 original facilities plus four actual airport-hub annexes and their unique
access routes. Ferry observation uses the existing strict native arrival helper.
The Red Gate test observes the authentic clear token during native return and
allows later native consumption only when its source gate has been removed.

## Verification scope

The focused reports above are diagnostics. The complete combined native run
passed all 618 required tests, and the complete addon build succeeded. The native
profiles and exact source input hashes are recorded in
[verification.json](verification.json). Python validation passed
380 tests; the standalone Java suite passed 485 tests; asset validation verified
55 licensed records and required notices.

The absence runs used a separate checkout with every modified source input
independently hash-matched to this build. An initial shared Gradle cache lock
prevented that first infrastructure attempt from starting tests; retrying after
the main build released the cache completed both profiles successfully.

Candidate runtime: TaCZ NeoForge 1.21.1 `1.2.0-hotfix`, 68,558,038 bytes,
SHA-256 `f07dc9cab8c3baa27bbbb740e38c30512cae38972d5d4792a3c0d21bc82ad601`.
All remaining native dependencies use the existing verified locks. No donor JAR
is included in this evidence or proposed source change.

These tests establish native projectile creation and conservation, not rendered
animation or every hit side effect. Paid firing is exercised on civilian bodies;
the separate Hunter fixture exercises native equipment authority. The persistence
scenario is a saved-data reopen and body rejoin in one server process, not a crash
or whole-process restart. Native procedural NPC dungeon admission remains owned
by the separate Advanced Raids workstream.

The optional candidate remains a development dependency. This follow-up does not
activate Test Studio, change the managed pack pin, merge the frozen candidate or
publish a release. See [the compatibility contract](../../TACZ_COMPATIBILITY_TRIAL.md)
for the historical receipts and remaining release acceptance requirements.
