# Native stabilization checkpoint

Parent: 492b7516b1cb22ef50ea2b00b2def966952f5fce. Separate planning branch for exact-source expansion verification only; do not merge, release, install or activate it.

## Verified preceding results

- Full-pack addon job 145224816311 (run 47385552820) compiled successfully and executed 1,041 native GameTests, with six required failures (1,035 passed). The later distinct original NPC Aegis acquisition case passed. The full job did not pass: its general God-acquisition evidence check also failed. Rendered-client evidence failed in job 145224817453. These are not release results.
- The original Authority acquisition passed at 6dc6bf2 (job 145176548392). The extended divine-source journey at e95bebf (job 145202993710) failed within its unchanged 2,400-tick fragment pickup/return window. That earlier pass is not evidence for the extended route.
- No tests from the new checkpoint are claimed passed yet.

## Candidate corrections

- NPC System and evolving Aegis command tests now use a controlled real integrated-world owner, following the existing successful Living Time fixture. The console is explicitly denied even with permission level four. Production permissions and default-off settings are unchanged.
- Projectile/domain receipt observers are installed after each reset. NativeCastCommits.Watch.live checks the current PowerCombat session, and reset calls PowerCombat.clear before every scenario; the previous observer was already invalid when the actual first mana payment occurred. The original exact payment and gameplay assertions remain. Added explicit domain payment assertions.
- Authority trial isolates the independent growth feature, restores it in cleanup, and begins its ordinary growth record at the actual native simulation cycle rather than an artificial zero date. It retains the full existing growth equality and checks native XP as well as rank and level.
- Durability fixture establishes actual hostile targets before both comparisons and reports incoming absorption/blocking/effects if the baseline still fails. No immunity, dodge, armor or damage rules are changed.
- Lethal faction fixture replaces its artificially one-health defender with healthy original native combatants and a stronger registered criminal. This is a candidate correction for a native retreat/target-loss scenario, not a proven root cause. The actual native attack, permanent death, guild removal and legal evidence assertions are unchanged.
- Extended acquisition failure now reports its exact phase, pickup/return observations, living body, original drop, actual lot and attunement state. The original time bound and custody assertions are preserved.

Use the isolated workflow for this branch instead of spawning another general feature-branch matrix. Earlier queued/active workflows remain intact. Full compilation and native acceptance for these changes are still required.
