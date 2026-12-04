# Native unlimited player-level default

The pinned SLR 1.3.3 registration creates `soloLevelingLevelCap` with a default
of 150. Its existing `LevelCapRules` already treats zero as unlimited;
`LevelUpProcedure` and `SystemAuthorityManager` read that same native rule.
The native world-creation tab reads the registered rule and accepts zero in its
existing 0–300 control. No additional level storage or progression calculation
is needed to use the requested unlimited default.

`NativeUnlimitedLevelDefaultMixin` changes only the integer argument at the
native rule's static registration. The injection slice starts at the exact
`soloLevelingLevelCap` string and ends at the assignment of
`SOLO_LEVELING_LEVEL_CAP`; exactly one `IntegerValue.create(int)` must match.
It supplies the native `LevelCapRules.UNLIMITED` constant. Other integer rule
registrations are outside the slice.

New worlds, and old saves with no serialized value for this rule, consequently
inherit zero. Existing explicitly saved 150, 300 or zero values remain the
native loader's responsibility and are preserved. The change does not rewrite
an existing world's rules, reinterpret an explicit cap, change XP costs, grant
levels or ranks, or modify the native NPC progression limit.

`NativeLevelCapGameTests` verifies the actual registered default and the native
unlimited predicates beyond levels 150 and 300. It also checks the neighboring
XP, job-change, enemy-scale and boss-power defaults. A second test writes actual
`GameRules` through compressed vanilla NBT and reloads them through the native
rule constructor at explicit caps 150, 300 and zero. The complete rule tag must
round-trip unchanged; finite caps must still be effective and zero must remain
unlimited. These tests do not modify the running test world's settings.

Both cases passed in the completed direct native run recorded in
`phase6-native-melee-cap-v4.xml` and `.log` (six required cases, process exit
zero, with the corresponding compiled-source SHA manifest retained). This
verifies the actual registration correction and explicit saved-rule round trips.
It does not by itself certify natural endgame progression or the Phase 6 release
gates.
