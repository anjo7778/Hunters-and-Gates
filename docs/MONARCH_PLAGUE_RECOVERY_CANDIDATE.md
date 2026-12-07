# Plague Monarch: Colony Recovery candidate

This isolated continuation starts from the published PR #242 source
`4ae967c2d72f0db68938d8d6cb4f699caed622e5`. It does not alter that branch or
claim native verification. Keep all prior save IDs, payment owners and cast
prices.

The new optional certificate requires Symbiosis and Specialized Organisms,
earned/effective Master Poison, an authenticated Plague Monarch, active
progression and an actual paid Plague Domain source. Earn 12 qualifying domain
outcomes across four distinct targets and three encounters through the existing
mastery owner; it is not an ordinary mastery requirement.

When a paid field with this certificate loses all carriers, a continuous
40-tick extinction period allows exactly one reseed on an eligible never-before
infected hostile within the existing field target/sight and poison checks.
Successful damage and actual source-owned poison must both occur. The original
eight-carrier cap, two admissions per later pulse, one initial/recovery seed,
lifetime, native payment, cooldown and cleanup are unchanged. No same-pulse
spread from the new seed. Per-cast history is bounded at 32 identities and
fails closed on overflow. Fire, immunity, foreign poison, exit and cleansing
still break carriers. No entity, territory or permanent colony is created.

## Native payment and counterplay follow-up

The original candidate's recovery checks depended on native payment attribution,
but the runtime's paid-state registration previously covered only Frost and Iron.
This follow-up registers Plague Domain with the same original payment owner and
requires the exact original field instance for the recovery privilege. A pulse
that kills or loses an existing carrier cannot use that body as a spread origin.

Two native Society GameTests are added: one starts with explicitly supplied
Symbiosis/Organisms and observes one genuine paid Recovery research outcome
without granting the certificate; the other supplies the learned certificate
and tests the actual recovery benefit. The second extinguishes the first seed,
keeps new targets foreign-poisoned beyond the old carrier's cleanse cooldown,
then opens two fresh eligible targets and requires exactly one new seed.
A second extinction must not restart the field again. Both require one actual
native payment, genuine damage and source poison, no passive-target damage,
and saved portfolio equality after serialization. These are fixture-authored
scenarios, not completed natural earning journeys or passing native receipts.

## Qualification before integration

- Run addon JVM suite including MonarchPlagueRecoveryTest.
- Compile native/client test source and verify catalogue has no drift.
- Extend actual NPC and player Plague GameTests: supply earned prerequisites
  explicitly, earn the certificate via genuine native paid combat, extinguish
  all carriers with cleanse/heat/exit, then prove a fresh target seeds only after
  the wait and only once. Verify old carriers, allies, immune targets, free or
  wrong-source casts, source expiry, save/rejoin and ordinary Plague regression.
- Prove one native payment, unchanged cooldown, existing anti-farming filters
  and real source-owned poison. Distinguish supplied prerequisites from earned
  outcomes. Run focused gallery and relevant combined acceptance gates.
- Reconcile the other worker's branch before integration. Do not merge main,
  publish, or activate from this unqualified candidate.
