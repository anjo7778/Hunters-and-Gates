# Optional TaCZ compatibility trial

**Not part of the active Hunters & Gates pack or a released dependency.**

Selected candidate: [TaCZ 1.2.0-hotfix for Minecraft 1.21.1 NeoForge](https://modrinth.com/mod/timeless-and-classics-zero/version/tJiZL0He), Modrinth version `tJiZL0He`, upstream source tag [1.2.0-hotfix-neoforge-mc1.21.1](https://github.com/MCModderAnchor/TACZ/tree/1.2.0-hotfix-neoforge-mc1.21.1).
The exact download filename is `tacz-neoforge-1.21.1-1.2.0-hotfix.jar`.
The historical isolated trial for commit `415f54400cd199d7183365325bace29c5eea8c66` verified the actual
68,558,038-byte candidate and recorded SHA-256
`f07dc9cab8c3baa27bbbb740e38c30512cae38972d5d4792a3c0d21bc82ad601`.
All 506 required tests passed, including the optional pre-hit fixture. See
[run 46990443723](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46990443723).
The trial now requires the same SHA-256, publisher SHA-512, SHA-1 and size.
That receipt applies to its recorded source. Current NPC integration checks and their
remaining scope are recorded below; the candidate is not a released pack dependency.

## Isolated development verification

Acquire the chosen artifact from the publisher, verify it against the publisher's
version metadata, and establish the artifact SHA-256 independently. Supply the local
path and expected digest explicitly. The Gradle trial requires both and checks the
filename/digest before starting the disposable GameTest world.

```sh
python tools/fetch_addon_dependencies.py --full-pack
cd addon
./gradlew --no-daemon -PfullPackRuntime=true \
  -PtaczRuntimeJar=/path/to/tacz-neoforge-1.21.1-1.2.0-hotfix.jar \
  -PtaczRuntimeSha256=REPLACE_WITH_VERIFIED_SHA256 runGameTestServer
```

The Windows Gradle wrapper is `gradlew.bat`. Use the actual candidate path and a
real 64-hex-character SHA-256. Normal runtime/pack and client-smoke profiles
remain unchanged. This candidate is GameTest-runtime-only; the run uses
`addon/build/gametest-tacz` (or `gametest-tacz-without-society` for the optional
Society-absent trial). No launch-profile directory is changed.

## Native pre-hit contract

- With no TaCZ present, no optional listener registration or direct class link.
- With an explicit candidate, the mod must actually load, the listener must
  register, and the actual projectile and four native damage types must exist.
- Posts real TaCZ Pre events constructed from the pinned ABI, checking server
  logical side, classified magical beasts, ordinary targets and awakened /
  unawakened / absent attacker. Verifies native health rejection for the four
  external damage types and conventional projectile attribution through a
  magic-shaped damage source. This does not launch a weapon or claim to test
  native projectile flight, ignition, block interactions or physical combat AI.
- The ordinary attack/mana boundary and classification of additional magical
  monsters remain independent required audits. A generic vanilla monster is not
  considered magical solely because it is hostile.

The upstream `EntityKineticBullet.onHitEntity` publishes its cancellable
`EntityHurtByGunEvent.Pre` before direct-hit effects. The hook is registered at
LOWEST priority and checks logical server side as well as target level.
The existing tagged damage and projectile fallback remains active.

## Historical implementation trials

`integration/manhwa-city-completion` introduced the dedicated dependency trial on push;
`feature/manhwa-native-preflight` used the same isolated candidate and recorded its
source commit/tree. `tools/prepare_tacz_trial.py` checks publisher version metadata,
the exact CDN file and publisher hashes before calculating the trial SHA-256. Receipts
and GameTest XML are retained as evidence. An earlier combined 516-test run had three
required failures; that result is historical, not a result for the current worktree.

The first warehouse fixtures checked native definition identity, marked-view NBT
round trips, finite Villager/Hunter inventory extraction and stock retirement. They
did not exercise paid native firing or reload. Native replenishment and save/reopen
were unverified at that stage; the later purchase and physical-duty tests below
exercise those paths separately. No historical trial changed the installed pack or
released dependency lock.

## Native duty ownership and reload behavior

- Duty equipment must be an actual registered finite TaCZ definition. Infinite
  reload definitions, dummy ammunition and inventory-ammunition gun modes are
  rejected. Registered finite loose supply is admitted separately from equipment.
- An eligible on-duty NPC pays from its existing wallet for the original
  player-listed equipment and one compatible supply lot. Empty markets provide
  nothing. The warehouse owns each item; a loaded hand carries a temporary view
  marked with that lot's UUID. Capture preserves the exact native definition,
  components and remaining count, strips the marker, and retires exhausted stock.
  Marked views cannot be auctioned as additional items or replace unrelated gear.
- TaCZ performs reload, extraction, chambering, firing and manual bolt actions.
  `NEED_BOLT` invokes the native bolt action. No magazine refill, replacement
  inventory capability, reload clock or substitute combat calculation is added.
- Before native entity ticking, current body identity, duty authority, exact lot
  ownership and delayed reload sources are revalidated. Another compatible loose
  stack or ammunition box blocks loading, including a source introduced after a
  reload starts. Invalid authority releases the exact projected gun because the
  pinned definitions do not all implement interrupting `cancelReload`. A legitimate
  finishing phase may complete after the final paid unit was extracted, provided
  no competing compatible source exists.
- Native Hunter draw/sheath and vanilla Villager trade-display helpers retain only
  an exact currently authorized duty hand. Ordinary equipment handling resumes
  when that authority ends; stale bodies discard their views without writing them
  back. The Villager hook covers `ShowTradesToPlayer.clearHeldItem` and
  `displayAsHeldItem`, so nearby-player trade display cannot erase a duty gun.
  The rest of the native AI and equipment behavior remains in control.

## Current verification status

The complete native run uses the combined source with the full pack, city and
transport runtimes, plus the exact optional candidate. It completed all 618
required tests without a diagnostic filter. The source input hashes and profile
receipts are recorded in the [completion evidence](evidence/gun-native-reload/README.md).

| Check | Current result |
| --- | --- |
| Python suite | 380/380 passed |
| Standalone Java suite | 485/485 passed |
| Asset checks | 55 passed |
| Targeted native market, collector and Red Gate checks | 3/3 passed |
| Targeted native transport and stock checks | 6/6 passed |
| Targeted native reload and equipment suite | 4/4 passed |
| Paid M1911 native duty | Passed: 10 actual projectiles, native reload, finite exhaustion, save/reopen, older-body rejoin and late competing-box control |
| Paid M700 manual-action duty | Passed: 3 actual projectiles, native bolt action and finite exhaustion |
| Vanilla Villager hand arbitration | Native trade-display clear/display protection and off-duty controls passed in both paid scenarios |
| Native Hunter hand arbitration | Draw/sheath checks and the ordinary owned-equipment wear/sheath regression passed |
| Combined native suite with cities, transport and TaCZ | 618/618 passed; unfiltered run and complete build succeeded |
| Full pack with Society present and TaCZ absent | 530/530 passed; unfiltered, city/transport profiles disabled |
| Full pack with Society absent and TaCZ present | 325/325 passed; unfiltered, city/transport profiles disabled |

The 4/4 reload/equipment checkpoint is recorded in
[native-reload-and-equipment.xml](evidence/gun-native-reload/native-reload-and-equipment.xml)
and [native-duty-observations.txt](evidence/gun-native-reload/native-duty-observations.txt).
The full combined run is recorded in
[full-native-tacz.xml](evidence/gun-native-reload/full-native-tacz.xml) and
[full-native-observations.txt](evidence/gun-native-reload/full-native-observations.txt).
Both absence profiles passed on an independently copied, hash-matched source
snapshot. Their complete reports and source input hashes are recorded in
[verification.json](evidence/gun-native-reload/verification.json).

`NativeSocietyCityLifeGameTests` exercises real funded bids, exact settlement,
seller payment, gold conservation and native envelope persistence.
`NativeSocietyDutyStockGameTests` checks reduced-count capture, exhaustion and
foreign/stale-view cleanup. `NativeSocietyDutyReloadGameTests` uses native reload
state and counts actual projectile creation against purchased stock; its saved body
precedes a shot, while the reopened authoritative checkpoint follows that shot.
`NativeSocietyDutyHunterGameTests` exercises native hand arbitration and authority
revocation using controlled already-owned lots.

## Fixture scope and remaining acceptance

The paid firing fixtures supply starting funds, seller stock and an arrived public
employee. They create an AI-enabled civilian body through the native city lifecycle,
use actual hostile damage to establish retaliation, and allow TaCZ's own timers and
inventory extraction to run. They cover controlled duty after arrival; they do not
establish an autonomous commute or daily payroll cycle. Projectile counting against
an invulnerable hostile control proves firing and finite consumption, while successful
hit damage, ignition, block effects and rendered animation need their own gameplay
observations. The Hunter fixture covers equipment arbitration rather than Hunter
procurement or firing.

The persistence proof reopens the native saved-data envelope and rejoins an older
saved body in the same server process. It does not exercise whole-process restart
or crash recovery. Shared fixture state, listeners, entities and chunk forces are
retired on completion or failure.

1. Preserve the final-source native compatibility reports, source identity and
   verified binary receipt during the existing review and release workflow.
2. Complete the disposable-world damage/side-effect and rendered checks required
   for gameplay acceptance of the pinned candidate.
3. Follow the immutable dependency-pin, release and activation workflow before
   changing the active pack. The optional candidate remains development-only.
