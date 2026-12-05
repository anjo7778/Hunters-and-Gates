# Cataclysmic v1: original ecology calibration

`CATACLYSMIC_V1` is an explicit prospective profile in the existing monster
ecology. It changes two new-admission opportunities: at most two separately paid
development opportunities per colony day, and a one-in-six seeded eligible
weekly elite gate. Natural + Dynamic retains one development opportunity and
its one-in-twelve elite gate. The profile enables the same Natural and Dynamic
components and retains their original costs, capacities, cadence and settlement
owners.

## Fixed resource rules

Each development opportunity spends two real surplus supplies and applies the
original `1 + workers / 8` increment. The second opportunity rechecks the original
population reserve and development cap. A disclosed undead colony with 16
workers, four guards and sufficient stock advances from development 0 to 3 in
Natural + Dynamic and to 6 in Cataclysmic, with exactly two additional supplies
spent. Its population, habitat, colony identity, day cursor and individual XP
are identical. With enough surplus for only one opportunity, both profiles
produce the same colony. Starting at development 119, both finish at 120 and
pay for only one opportunity.

Every actual elite admission still spends 24 supplies and uses an existing
guard. Age, stage, guard count, reserve stock, weekly boundary, succession wait,
living-elite exclusion and maximum generation history remain original. In 256
paired otherwise eligible undead seed fixtures at day 63, Natural + Dynamic
admitted 26 elites and Cataclysmic admitted 49. Every Natural admission was also
eligible under Cataclysmic, with the same original elite identity and trait.
Each actual admission paid exactly 24 supplies, and the original age prerequisite
continued to reject young colonies.

The profile does not repeat births, foraging, feeding, practice, expeditions or
day advancement. It does not multiply individual XP or synthesize a combat
victory. The independent offline fixture still permits exactly one original
30-XP paid practice and its one-supply cost across its one committed ecology day.

## Paired 365-day fixtures

`MonsterCataclysmicCalibrationTest` runs the existing ecology kernel for seeds
0 through 15 for each of its eight original species. Every pair starts from
the same single original colony at region `(0, 0)`, day zero. One copy explicitly
adopts Natural + Dynamic and the other Cataclysmic v1. The separate individual
growth option stays disabled so these measurements isolate the ecology profile.
Both copies advance through 365 original ecology days and round-trip their
actual codec every 31 days. Every visited colony retains the original
nonnegative stock, habitat and species population bounds.

The stage-3 columns show how many of the 16 original home colonies reached that
stage by day 365, followed by their mean first-arrival day. A dash means none
reached it during the observed interval. Population, colony and living-elite
columns are **totals across all 16 separate fixture worlds** at day 365.

| Species | Natural home stage 3 | Cataclysmic home stage 3 | Natural population | Cataclysmic population | Natural colonies | Cataclysmic colonies | Natural elites | Cataclysmic elites |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Insectoid | 16/16; 27 days | 16/16; 20 days | 118,907 | 218,028 | 1,704 | 3,142 | 441 | 1,513 |
| Goblin | 16/16; 36.31 days | 16/16; 22.81 days | 99,039 | 184,389 | 2,944 | 5,515 | 237 | 1,715 |
| Orc | 16/16; 51 days | 16/16; 31 days | 16,048 | 15,573 | 538 | 524 | 188 | 331 |
| Undead | 16/16; 120 days | 16/16; 75 days | 144 | 144 | 16 | 16 | 0 | 0 |
| Dragon | 0/16; — | 6/16; 194 days | 163 | 163 | 16 | 16 | 0 | 0 |
| Fungal | 16/16; 23 days | 16/16; 16 days | 431,900 | 957,941 | 5,783 | 12,800 | 1,134 | 4,697 |
| Demon | 16/16; 120 days | 16/16; 60 days | 144 | 144 | 16 | 16 | 0 | 0 |
| Beast | 0/16; — | 16/16; 26 days | 322 | 322 | 16 | 16 | 0 | 0 |

The faster development creates materially different outcomes through original
producers. Fungal reaches 12,800 total colonies across its 16 Cataclysmic
fixtures, with each world bounded by the unchanged 1,024-colony limit. Orc
finishes with a slightly smaller aggregate population
and territory count despite earlier stage 3 and more living elites. Undead and
demon retain their original zero-birth rule; dragon and beast retain their
resource and reproduction limits. This variation is part of the profile:
greater paid opportunity does not override survival or guarantee more bodies.

These are deterministic kernel measurements under controlled starting
conditions. Live encounters additionally depend on original loaded bodies,
terrain, combat, campaigns, species mixtures and player activity. Those factors
need native encounter evidence before claiming a particular combat difficulty
or a general balance result.

## Compatibility and recovery evidence

The prior compiled owner supplied exact SHA-256 references before the new
profile was added. Tests preserve the original schema 10, 11 and 12 payloads,
all four existing adopted schema-13 payloads, and complete 180-day histories
under Legacy, Static, Natural, Dynamic and Natural + Dynamic. Cataclysmic uses
the same schema-13 policy layout with the explicit versioned mode name.

An additional 180-day Cataclysmic fixture compares whole advancement against
one work unit per call, reopening the original codec after every partial cursor.
The final complete bytes match. Repeating the completed request produces no
work or changed payload. Changing back to Natural + Dynamic after a completed
day affects only the next ordinary paid day.

The adopted offline wrapper retains its existing version-two layout and binds
the exact mode, revision and selection day. Java and independent Python checks
agree on the versioned profile's owner ID, reject mode substitution and unknown
future versions, and preserve legacy version-one references. A native-file
batch-store unit interrupts after the real prepared after-image is installed,
then reopens and acknowledges it exactly once with unchanged paid XP and policy.

The direct focused compile includes both changed native fixture classes. All
41 focused JVM cases and 38 independent Python controls passed with no skipped
cases. Actual integrated qualification additionally requires the registered
owner-command and native SavedData reopen case, followed by the ordinary
five-JVM launcher with `--monster-mode CATACLYSMIC_V1`. That launcher retains the
original capture, install interruption, recovery, repeated reopen and second
finite-operation receipts. The native command/reopen case passed in the combined
68-case run. The corrected actual five-process Cataclysmic sequence also passed,
with exits `0, 88, 89, 0, 0`, two distinct capped operations, 100 admitted ticks
each, one paid ecology day, exactly one supply and 30 original practice XP.
Mode `CATACLYSMIC_V1`, revision 1 and selection day 63 survived both interruptions
and reopens. Its source/class/runtime manifest has SHA-256
`bb40b8e2635a40548efc349b7ae2e7f33b13314af75d34316bf46bca1afbcc01`.
The complete retained process archive has SHA-256
`712bc465ee180288e5bc01c1915be9f084fc9d100fe7042663a7da3fe4a035a1`.
This is local working-tree evidence. The first capture killed before its barrier
remains failed, and fresh exact-source Linux/Windows qualification remains
required. [The retained observations](RUNTIME_VERIFICATION_9D4F5A3.md) record both.
