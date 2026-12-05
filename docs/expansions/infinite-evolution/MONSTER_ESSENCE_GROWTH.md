# Optional essence-supported monster growth

## Scope

This first ME-01 slice lets an existing original Undead or Demon individual use its colony's finite **ESSENCE** stock for prospective development. It is independently off by default. The integrated world owner can inspect it with `/hgmobs essence` and select future behavior with `/hgmobs essence enable <revision>` or `/hgmobs essence disable <revision>`.

The optional payment is two units of existing native stock for 15 raw XP. That XP enters the same `MonsterEvolution.Individual` record that already owns paid practice and actual objective rewards. There is no second XP balance, mana pool, player-level input or retroactive scan. The price and reward are deliberately conservative authored calibration: half the existing 30-XP daily practice reward, at twice that practice's one-stock price. They are not measured game balance.

This is **essence-supported growth**, not an increase in native mana capacity. No new ability resource consumer or larger native mana pool is claimed. Existing level consumers remain responsible for any later changes in an individual's original combat projection.

## Actual owner and finite resource rules

The original persisted ecological day cursor visits the colony once. Feeding, ordinary development, health recovery and existing paid practice retain their original ordering. The additional visit can pay only when all of these current facts hold:

- The independent option and existing monster-growth policy permit individual growth for this completed native day.
- The existing colony is Undead or Demon, and its actual current habitat is Blighted.
- The exact original individual is known, fully healed and not physically projected.
- The colony is alive, unoccupied and has no destroyed settlement.
- Its stock after earlier native work still covers twice its current population plus the two-unit payment.

The code precomputes the next canonical progression and receipt before debiting original stock. Those changes commit together inside the same native `MonsterSocietyState` and SavedData owner. A resource-starved, wounded, projected, occupied, disabled or otherwise ineligible day confers no award. Existing receipts consume that observed day; an individual that has never paid retains no optional receipt. Re-enabling starts after the current completed day and cannot bank disabled work.

Ordinary dead identities retire through their existing native owner, including their receipt; a successor does not inherit the previous individual’s paid XP. The schema retains the existing finite exceptional-generation bound.

## Persistence and offline planning

The new native schema is 14, selected only after explicit adoption of this option. Untouched schema-10/11/12/13 worlds preserve their existing encoded layout. Reading the setting does not adopt it. A disabled but previously adopted setting retains its original policy and paid history.

The strict binary section records a fixed `essence_v1` profile, policy revision, prospective selection days and bounded per-individual consumption receipts. Its canonical record binds original individual ID, home, first paid day, latest consumed day, paid sessions and exact essence spent. Receipt ownership, original species, progression floor, current day, arithmetic bounds and duplicate entries are checked on read. The canonical earned XP must cover both the original 30 XP per recorded practice and the separate 15 XP per paid essence session; existing practice XP cannot substantiate a forged essence receipt. This lower bound uses exact `BigInteger` arithmetic and makes no inference about additional objective rewards. Unknown future schemas, fields or malformed native payloads remain preserved and unusable through the existing raw quarantine behavior.

Limited offline ecology uses a version-3 settings fingerprint that includes this fixed profile and exact adopted policy. Recovery cannot change its price, enable state or selection day between planning and installation. The same original day visitor owns both online and authorized offline transitions; there is no separate absent-time reward formula. Existing physical-lease, dependency, owner, candidate and durable readback protections remain in force. Player and NPC owners stay outside that selected ecological domain.

## Dedicated native acceptance

`runMonsterEssenceGameTest` is a separate finite test. Its original owner debug command creates one disclosed young Undead colony, and a disclosed Sculk platform permits an actual native habitat survey. A stationary creative observer and prepared loaded chunks are controlled prerequisites. They are not presented as earned combat or natural colony discovery.

The registered original projection command pays one existing stock unit, reserves a real guard and produces its original body and individual ID. The observer then leaves range. Only the original guard tick owner may return that live, undamaged individual and release its physical lease. The fixture enables essence growth through the registered owner command after that return.

Three real 4,800-tick solar days run through the original calendar owner. No world-time assignment, direct ecological day call or skipped-tick sprint supplies them. The option is enabled for the first day, disabled for the second, then re-enabled for the third. Expected original results are:

| Observation | Stock | Existing practice sessions | Paid essence sessions | Total canonical earned XP |
| --- | ---: | ---: | ---: | ---: |
| Returned original individual | 23 | 0 | 0 | 0 |
| First enabled day | 21 | 1 | 1 | 45 |
| Disabled day | 21 | 2 | 1 | 75 |
| Re-enabled day | 19 | 3 | 2 | 120 |

The same identity remains at level one during this bounded three-day proof. It does not claim that a new level or native mana capacity was produced. Its 30 essence-derived XP is conserved inside the same original progression record alongside 90 XP from three actual paid practice visits.

Each of those four states is saved through original `DimensionDataStorage`, drained through the native IO owner and reopened with a fresh original SavedData factory. A fifth reopen after 20 repeated same-day ticks must preserve the exact encoded owner without another award or stock debit. This is actual file reopening within one process, not a process-restart claim.

The independent Python reader consumes every byte of the original bounded schema-14 fixture archive. It reads original population, finite stock, habitat survey, physical leases, individual ID and canonical XP by their real serialized fields. It rejects unrelated owners, missing or duplicate state, future/trailing fields, coerced NBT types, a forged reward summary, disabled banking and native tick discontinuity. It cross-checks the original level seed, fresh-world marker, exact source/classes and one required passing native XML case. Its synthetic corruption controls test the reader only.

## Current validation boundary

The frozen implementation compiled with all 49 affected component cases passing.
The integrated full profile then passed all **856 unit cases in 110 suites**,
with production, native-test and client-test compilation. Its original unit XML
manifest has SHA-256
`274122be0e01db2ae42993dec3131946b8f3c3dd715ccc7aec1bb32e4ef8a36e`.

The dedicated native journey passed on that same unchanged captured source,
followed by the independent original-file reader. It observed exactly the five
saved states and stock/practice/essence/XP values in the table above. Native
projection, actual return, all three native solar days, five original factory
reopens and same-day replay completed without source drift. The reader also
verified all 3,194 captured source files and 3,724 compiled class files against
the actual workspace before archiving.

The original native XML has SHA-256
`ce461d307f3eddfc8dc2dd58c43e54f72513ebf07eb62dd49fc612397ea2db21`;
its actual source/class manifest is
`b45cc258f2206ccae93b9a322926b998b4a3a62a9afd1728646c15f2386d643e`.
The complete original world archive was checked file by file on readback,
SHA-256 `aeebe81942729faecda51fc306a2ce706317624cb9985643208ba9dd04ce3f98`.
All 37 independent reader corruption controls also pass. Those synthetic controls
remain distinct from the actual native journey. The hosted exact-commit job is
wired separately; this local result does not claim an essence-enabled process
restart, increased mana capacity, a gained level or completion of ME-01.
