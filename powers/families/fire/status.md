# Fire — implementation status

Owner: `elemental`. Stable family ID: `fire`.

Full-family acceptance: **pending**. Preserved registration, starter or component
evidence does not establish complete moveset, mastery, Transcendence, Authority,
fusion, balance or performance acceptance. Keep unverified content explicit.

## Preserved checkpoint row

| Fire | Cinder Lance; Flame Front; Fire Authority; Firebreak; Flame Jet; Flame Pillar; Ash Veil; Kindled Mark; Backdraft Counter; Warmth Transfer; Crown of Embers; Controlled Firestorm; Primordial Flame | fire_authority — signature | Passed locally | Passed locally | Pending |

## Lane evidence

The Fire component checkpoint is `aab5133b67b2eee20b39b8e33df5b762daba3984`.
[Hosted run 46658357920](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46658357920)
passed the required native and rendered gates: 336 native GameTests and 2,734
rendered checks with 370 screenshots. The ten added techniques, finite fields,
mark chaining, ash cleanup, real firebreak interception, native upkeep and
animated fire-atlas rendering are preserved. This is source-specific component
evidence; fusion, complete progression playthrough, balance and crowded workload
acceptance remain pending.

The published Society baseline is 0.5; this parallel source baseline is 0.6
development. Its release/runtime pins are lead-owned.

Record source SHA, commands, native outcomes, rendered artifact links, counters,
cleanup/save checks and remaining shared-interface requests here. Do not commit
runtime worlds, private logs, credentials or third-party mod JARs.

## Elemental lane — first acceptance wave

Branch `power/elemental` starts at verified READY source
`09715a8d83e702d53210b8a11a768352b99ec642`.

The family research record now identifies matching files at an exact official
mod source commit and preserves the prior permission exclusions. Supporting
Kenney sprites are reused with verified canonical hashes. No donor art/audio,
new runtime dependency or generated aggregate is committed. Research remains
**in progress**: missing geometry, sound audition, permitted alternatives and
actual family-specific rendered comparisons remain explicitly listed.

This wave preserves every Fire ability, native name, cost, cooldown, asset and
controller byte. It adds JVM contract tests covering all five authored mastery
transitions and legacy signature retention, plus native Cinder anti-farming and
a full native journey from Beginner through Transcendent. The journey uses
real projectile/domain outcomes, actual quiet encounter windows and the native
save codec. Test setup refills native mana and clears cooldowns between casts;
it does not prove natural resource balance or a human-paced playthrough.

Verified first-wave source: `a81e822b7d29a9daa248ac2418aef97f4d42c700`.
[Hosted native and rendered gates](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46679794736)
passed on that source; the separate repository compatibility workflow also passed.

- `python tools/family_content.py generate --check`: 74 families, 277 abilities;
  no generated drift. The source-only PR leaves aggregates unstaged.
- `python -m unittest discover -s tests -q`: 175 tests, one platform skip.
- `gradlew.bat --no-daemon -PfullPackRuntime=true build`: 196 JVM tests passed.
- `gradlew.bat --no-daemon -PfullPackRuntime=true runGameTestServer`:
  399 native tests passed, including the complete six-stage Fire journey.
- `gradlew.bat --no-daemon -PfullPackRuntime=true -PwithoutSociety=true runGameTestServer`:
  201 tests passed without the optional native Society dependency.
- `gradlew.bat --no-daemon -PfullPackRuntime=true runClientSmoke` and
  `python tools/verify_client_smoke.py`: local 3,216 checks and 399 screenshots;
  all 277 registered abilities and required production-rendered evidence verified.
  Local evidence uses the runner's `local` source marker; exact-source hosted
  acceptance is the run linked above. Catalogue SHA-256:
  `d5281787b9d8d52150920d919371fbc688b06340286495f9922c46bf37ceb1fe`.
- `python tools/verify_asset_library.py --jar addon/build/libs/huntersgates-0.6.0-alpha.1.jar`:
  all 67 asset records and packaged notices passed. No asset bytes changed.

Actual `active_fire_primordial_flame.png` and
`active_fire_controlled_firestorm.png` captures were visually inspected: the
existing animated columns, separate sector origins and active native cast are
preserved. The hosted client artifacts retain the source-specific captures.

Full Fire acceptance remains pending: final balance, crowded Fire workload,
human-paced resource playthrough, broader NPC tactical acceptance and fusion
integration are not established by these tests. No release pin is changed.

## Native scheduler workload follow-up

Three additional family-owned native tests exercise a twenty-four-hostile
Controlled Firestorm, overlapping Crown of Embers/Controlled Firestorm exposure,
and Primordial Flame upkeep as a real occupant enters and leaves its cells.
They use ordinary scheduled world ticks and actual native damage/payment.
Twenty-four separate hostile bodies retain normal collision; ordinary damage
knockback may remove a victim before the next useful pulse. There are no manual
controller ticks, mid-test resource refills or changes to Fire runtime/assets.

The tests check the first sixteen-victim scan, one controller for nine cells,
the eight-pulse lifetime ceiling, natural expiry/owner cleanup, the shared
ten-tick exposure window across signatures, and one native upkeep payment per
useful Primordial pulse. Empty periods incur no upkeep. Exact-source results
belong to this component's PR receipts. These are bounded workload and resource
accounting checks; they do not establish server CPU/frame budgets, human-paced
campaign balance, full NPC tactics, real rejoin or complete Fire acceptance.

## Native six-stage mastery acceptance

Local source `d55e9cb85cd1ddf629f725bf8be05d002166081c` verifies all five
authored transitions from Beginner through Transcendent using the preserved Cinder and Flame Front projectile/domain outcomes.
Each stage checks its stable challenge ID, next-stage order and native save
codec. The journey uses real quiet encounter windows (including 650-tick gaps),
without mastery seeds, receipt injection, world-clock changes or level/rank/
System grants. Master combinations require both techniques' actual outcomes.

Both isolated native commands passed on that source:
`gradlew.bat --no-daemon -PfullPackRuntime=true runGameTestServer` (419 tests)
and `gradlew.bat --no-daemon -PfullPackRuntime=true -PwithoutSociety=true runGameTestServer`
(221 tests). Every one of the 13 assigned families reached all five milestones
in both configurations. Exact-source logs/XML and a compact receipt are retained
outside source control. The production runtime is unchanged by this test wave.

Fixtures explicitly refill mana/health, clear cast cooldowns and restore target
positions. Lightning's real native attack uses fixture base strength 6 so it
exceeds the authored useful-damage floor; no shared threshold was lowered.
Independent negative guard tests seed Intermediate only to isolate rejection
of idle, environmental, temporary and repeated-tick guard outcomes. These are
not natural resource, physical-input or human-paced combat playthroughs.

This establishes authored mastery reachability, not completion of the expanded
moveset, unique Transcendence, full NPC tactics, balance, crowded workload or
fusion. Those remaining acceptance items and shared API dependencies stay open.
