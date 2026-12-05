# Adaptive native fixture baseline correction

The first transformed three-case diagnostic reached actual native gameplay but
did not pass any case. This increment changes only the fixture prerequisites for
two observed failures. The native reward predicates, progression assertions,
ordinary positive controls, native clock and original death paths are unchanged.

## Original level unlock explains the five vanilla XP

The consent fixture changed its guest's native level from 7 to 11 after the
original Instance admitted the party, then captured the progression baseline.
This deliberately tested that the original Instance's frozen effective level 7
could not be rescaled. It also crossed an unrelated original level threshold.

In pinned `SLR1.3.3.jar`,
`RegenUnlockProcedureProcedure.execute(Event, Entity)` checks `10 <= Level < 25`
and grants `sololeveling:regeneration_level_1` when it is incomplete. The original
advancement JSON awards exactly five vanilla experience points. The retained
guest's actual advancement record includes that award at
`2026-12-04 23:29:26 -0500`, the same phase as the five-point failure. Its UUID is
`24baeef5-c7f3-44f5-a9c0-7bf6ad1c7154`; the copied full original JSON has SHA-256
`f405e5080b9903f310147cefbe47a266b56010bc65bf14a305acc85a9ba1d2b9`.
This evidence establishes a fixture-induced level-unlock reward; it does not
establish a reward from a practice body.

The fixture now changes 7 to 8. The changed live level remains different from the
admitted level and must leave both effective level 7 and the entire admission
unchanged. The exact no-progression comparison, including all vanilla XP, remains
in place. No advancement is pre-granted, revoked, redirected or blocked.

## Original skill-list canonicalization precedes consent

The PvP diagnostic changed only the leading period in the original `Plist`:
`.Lightning Mantle,Hunter Arc Lightning,` became
`Lightning Mantle,Hunter Arc Lightning,`. Original `HunterSkills.write` writes the
former representation. Original `JobSkillManager.onPlayerTick` invokes
`syncJobSkills` every 40 actual player ticks, and its own `writeSkillList` writes
the latter representation. Original `HunterSkills.learned` parses both to the
same ordered learned-skill list.

Before any consent, paid entry or practice measurement, the fixture now calls
the public original `JobSkillManager.syncJobSkills` once and asserts that the
original `HunterSkills.learned` result is exactly unchanged. It records the raw
before/after text and learned list in a native NBT proof file. The later practice
comparison still requires exact raw `Plist` equality; the ordinary PvP kill must
still earn its genuine new skill. No synthetic player tick or string-only
normalization is used.

## Evidence and scope

`build-support/adaptive-native-baseline-increment/original-evidence` retains the
original advancement JSON, original advancement resource, selected pinned
producer bytecode and a SHA-256 manifest. The original fourth-run world is
retained separately by the main integration owner.

This correction does not address the separate original native position-loader
defect found during the solo save/reload check. Strict Instance admission and
unknown-record quarantine remain intact. A fresh transformed native run is
required before claiming that any of the three cases passes.
