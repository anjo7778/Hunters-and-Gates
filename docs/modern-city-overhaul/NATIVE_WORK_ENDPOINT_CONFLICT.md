# Native construction endpoint and villager work conflict

## Observed source and result

Published source `393978980ffa2a898fefc72ae8c675dac70d577b`, tree
`cb24fafc903fe5c7d1426caa02858b23d0e3e394`, passed the unchanged complete
393-item shop journey. The actual cycle wait was 23,991 ticks against the
original 24,000-tick limit; construction and first use took 23,822 ticks
against 23,999. This leaves only 177 ticks of margin and does not establish
stable construction timing or any broader city acceptance.

The optional observer now actually registers with the test mod. It recorded
5,430 observations in each of entity-pre, entity-post and server-post around
construction cursors 52–54, retaining the first 64 and final 256 per phase.
Its receipt reports a real project and no observation error. Equal-priority
event listener ordering remains unspecified; recorded cursor/last-payment
fields, not an assumed callback order, identify the observed state.

At cursor 54, the body is grounded and stationary with no horizontal
collision. Native entity-post observations repeatedly contain a nine-node
Brain path toward its actual librarian job site. The same-tick server-post
observations contain a different one-node path to the city's selected floor
position. The retained sample includes 81 such paired conflicts. The work
routine changes to idle near tick 33,010; a precise MoveControl request is
then observed at server-post 33,017, physical forward movement at 33,018,
and paid construction subsequently resumes. The middle of the pause is not
retained at per-tick resolution.

Original receipts remain immutable:

- Full journey: `eff9cab68dbb482746c49e45bfd4158f1116442e0a930449f0fc19ae1e578102`.
- Movement phases: `7802e30bc4eba88dd1f7335c6eb97f6279ada1c727186465f884228f968fb43e`.
- Native XML: `8037c8985b8b5076fb4075f5dc23b05e5eb9ece5f67061ae3ee3c72e0dd76b54`.

Pinned Minecraft/NeoForge source places Navigation.tick before the villager
Brain and MoveControl in Mob.serverAiStep. Navigation can retire the final
node within its ordinary tolerance; the Brain may then clear or replace
that path before the city's existing precise finisher observes it. The
phase trace supports this ownership conflict. It does not by itself qualify
a production correction.

## Prospective causal control

The new native case
`retiredWorkEndpointMustFinishWhileNativeVillagerWorkBrainRemainsActive`
uses the existing six facilities, original 25-block street, real finite
prefix materials and original paid prefix 54. One carried white-concrete
item is transferred from its actual native source. Initial body position is
translated from the recorded cursor-54 stall; every later position comes
from native physics.

The fixture waits for the actual native WORK window, within the unchanged
30-second setup bound and tick backstop. It supplies the observed librarian
profession, the actual original lectern's JOB_SITE memory, and a WALK_TARGET
with speed 0.5 and distance 9 once at publication. Normal native Brain
behaviors own all later updates. This is an explicit initial-state component,
not a historical Brain replay or autonomous profession-acquisition proof.

Within a prospective 600-tick gameplay budget, the same worker must retain
normal AI, gravity, native WORK activity and its job-site memory, select an
actual competing native job path, physically reach original attendance,
and consume exactly one carried block with exactly one existing escrow
payment. The original movement bound, native collision/line of sight,
ownership, source conservation, and incomplete-building checks remain.
The two existing prefix-45 and prefix-105 controls retain their original
inputs, predicates and budgets. No full-shop assertion or clock changes.

Native execution is pending. The next production candidate must preserve
and revalidate a path actually installed for the same body/project/work
endpoint; a reachability query or Brain path is not proof that the city
installed or completed a route. It must retain the original traffic,
loaded-area, support, grounded-distance and swept-body checks. No Brain
memory suppression, synthetic path progress, teleport or new transport
owner is authorized by this diagnostic.
