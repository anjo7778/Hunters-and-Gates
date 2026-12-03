# Sans — advanced techniques checkpoint (development)

This branch stacks on the verified production sources and the pending rendered-client
correction at `75cd60c7`. It does not alter that branch, release pins, or installed
instances. Two additional techniques extend the catalog from 43 to 45 Sans entries
(44 ordinary techniques and one existing Authority). All existing IDs and names are preserved.

| Technique | Native level | Earned mastery | Implementation candidate |
|---|---:|---|---|
| Skeletal Reconstruction | 80 | Expert | Paid 24-tick channel; self-only heal up to 30% max HP; damage, movement beyond half a block, item use, melee swing or another useful Sans cast interrupts; no refund or free revive. |
| Soul Dominion | 84 | Master | Paid six-second 8-block domain, ten-tick pulse, eight native-valid hostile targets per pulse; up to 65% movement reduction and proportional upward-velocity suppression, mitigated by native knockback resistance; no damage. |

Both use the existing native SLR APEX mana band (not a claim of exact percentage
pricing); cooldowns are 60 seconds and 30 seconds respectively. These duration
and strength choices are provisional tuning. Neither may be used by NPCs.
The existing native admission/commit boundary, target policy, world/session
lifecycle and canonical ability identifiers are retained. The domain does not
overwrite another valid control source. It releases its own modifier on exit,
loss of sight, expiry or cleanup. Both new casts reuse the original raised-hand gesture.

## Evidence

The dependency-free Java 21 rule/check source was compiled and executed locally:
504,967 assertions passed (bounded healing, interruption clocks/movement/damage,
and native-resistance arithmetic). Exact source/check blobs:
`a4eae93d72c1ac5a70f59ee7575a13447ed5d872`,
`b64ddbf76d42eaa8d24227af0576961bea72a9c6`.
The native source, new GameTests, all-family matrix and client captures require
the hosted Minecraft build. This environment cannot resolve GitHub through Git
and does not have a populated Minecraft dependency cache. No native build or
current rendered acceptance is claimed here.

The authored source and aggregate catalog retain the baseline prefix and
canonical family/ID ordering. Run the repository's generated-content verifier
on the complete checkout before accepting the branch. This is not a completed
Sans release: Osteoforge, other techniques/passives, trial encounters, job
claims/evolution/Authority, balance and Test Studio delivery remain open.
