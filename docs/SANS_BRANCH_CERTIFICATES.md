# Sans — branch certifications and Judgment progress

This checkpoint adds the first five post-Master branch certification paths
through the existing actual server combat-outcome handler and persistent
family progression. It neither replaces the normal mastery challenges nor
modifies any existing native level, mana, cooldown, skill or job.

| Branch | Provisional objectives |
|---|---|
| Bone | 12 eligible bone hits, 5 distinct targets, 4 encounters |
| Blaster / Personal combat | 10 coordinated formation hits (5 targets, 4 encounters) AND 6 paid personal outcomes (3 targets, 3 encounters) |
| Soul | 10 useful soul-control outcomes, 5 targets, 4 encounters |
| Spatial | 6 useful safe teleports (3 targets, 4 encounters) AND 4 real dodge outcomes (3 targets, 3 encounters) |
| Osteoforge | Locked until the original native weapon system provides verified mastery outcomes |
| Vitality | 5 actual Soul Restoration wound-healing outcomes across 5 encounters |

The player-owned Colossus is retired. A completed legitimate
`sans_cert_blaster_colossus` remains recognized for its branch; partial summon
evidence is not converted into the new `sans_cert_blaster_personal` journal.
The new personal certificate excludes actual training simulations. See the
[retirement reconciliation](modern-city-overhaul/MUNICIPAL_SANS_RETIREMENT_RECONCILIATION.md).

Each qualifying outcome requires existing under-pressure evidence. Individual
goals reuse the existing bounded target/encounter anti-replay ledger and
minimum intervals. Farm-tagged and temporary targets are rejected by the
existing server outcome producer. Goals are only appended for eligible Sans
players who already hold ordinary Master; old Master and Transcendent
requirements, old learned abilities and saved earned mastery are retained.
The six-bit projection explicitly refuses an empty Osteoforge certification.
No Sovereign, Absolute Judgment, or true Authority unlock is granted.

The owner-only read command `/hunterjudgment status` displays branch goals,
actual saved progress, native Job Change readiness and durable trial checkpoints.
It has no grant, trial-entry or job-selection action.

## Verification

The two new dependency-free sources were compiled with Java 21 against the
existing pure mastery classes and exercised: **74 checks passed**. Exact
verified Git blobs:
`da2d98bfd14571e7ebb29872469d635185e0ce90` (certificate rules) and
`76761df57f5238acfc8c3598032fbc54354c1a7e` (checks).
The tests cover distinct/replayed evidence, temporary targets, tactic gates,
post-Master admission, all five certifications, and preservation of normal
Transcendent advancement. The native GameTest uses real paid formation hits,
a farm-tagged negative case, and repeated targets; it has not yet run.
The numerical objectives are tuning proposals; real earning, save/rejoin,
Osteoforge certification, dungeon encounters, native job/evolution/Authority
integration, and release acceptance remain required.
