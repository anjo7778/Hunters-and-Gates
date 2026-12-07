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

## First native control and its limitation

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

On published source `ceecc8fd02345e4f6119cb21e7650e90daf442d4`, tree
`1fb069efd1b298864af1d78737faeab2878f3165`, this case passed with unchanged
production code. Payment advanced from 54 to 55 after eight ticks following
publication, while native WORK remained active. The initial native job path
moved the body inside the precise arrival radius before the work owner
selected its route. This positive result does not reproduce or discriminate
the historical stall. Its original XML SHA-256 is
`ebc448dd5a80feb93465259cc677f11dca2ed377b62651b163a347d39c984f87`;
the preserved `prefix-54.json` receipt is
`0e5ee85b4767346151d23cbcc329bfa333938c8d8c1a0000c8cec7e8eaa01f30`.

## Separate initially selected endpoint control

`initiallySelectedWorkEndpointMustFinishAcrossNativeBrainHandoff` retains
the first control and its original result. At initial publication only, it
also invokes the original construction physical-response owner once. It
requires that owner to install an actual reachable, unfinished one-node
path to the historical floor endpoint, without moving the body, consuming
the carried block or changing the paid prefix or escrow. This supplies the
selected-path state observed during the historical stall before ordinary
native Brain updates resume. It does not manufacture a Path or advance a
node. Successful completion additionally requires native navigation to have
retired that original selected Path object. Its separate receipt is
`prefix-54-selected.json`; its gameplay budget remains 600 ticks.

On unchanged production at published source
`d9983d665dfa120d7c192e56436b87c075e51f9e`, tree
`9d622e3a6f22a62c1ad134f4095fd0807eaf0ff2`, this separate case failed at its
original 600-tick gameplay bound. The initial original-owner one-node-path
assertion passed. The paid cursor remained 54, the carried item remained
present and the body walked only 0.1281 blocks. Terminal navigation again
contained a reachable, unfinished one-node path to the occupied floor.
The process reported failure and completed normal save/shutdown. Original
XML SHA-256:
`9b17605aa9e52b10d3089bc180e7ee23fa4b4a2001da4ceb3de0a64abfeffa85`.
The original selected Path did retire natively (one node, final index one,
done true), while subsequent city paths stayed unfinished. A distinct
nine-node native Brain path was observed immediately after publication.
Receipt SHA-256:
`5745e03af4ee090c3c0450ae6adbf85defc1c76c78d0427d5f960c7f941a55df`;
failed-world ZIP:
`6875f1e22b0b820c574c8313bbc8770ad7cdadc4c404bf94f0269dfd7dc22ed8`.
The failed world and receipt remain preserved; no rerun replaces this
baseline. This negative is distinct from the first control's positive result.

The evidence-reader inventory now requires all four annotated entry cases.
The previous hosted compatibility run stopped in its Python inventory check
because the expected count was still two after the first Brain case was
added. That run never reached the native boot and produced no artifact; it
is retained as a failure. The reader still checks each case's omission,
duplicate and nonpassing evidence independently.

The next production candidate must preserve
and revalidate a path actually installed for the same body/project/work
endpoint; a reachability query or Brain path is not proof that the city
installed or completed a route. It must retain the original traffic,
loaded-area, support, grounded-distance and swept-body checks. No Brain
memory suppression, synthetic path progress, teleport or new transport
owner is authorized by this diagnostic.

## Retained-path production candidate

The existing transient `DevelopmentFloorApproach.Intent` now retains the
actual Path installed for its body, project, work cell and selected endpoint.
The construction-only travel overload returns a reference only after its
own call to native `moveTo`; the work owner then verifies current object
identity, exact destination and support before retaining it. A mere path
query or existing foreign navigation reference cannot establish that record.

If native navigation has completed that same Path and the Brain subsequently
replaced it, the work owner can present the original completed object to
the existing precise finisher. Current endpoint safety, path support,
traffic, loaded area, actual grounded pose, distance at most one block and
the original swept-body predicate are all checked before reinstallation.
No node index is changed. Native `moveTo` installs the completed reference;
the unchanged MoveControl request and normal collision physics finish the
last fraction. Arrival, endpoint change, invalidation and the existing
body/project/work eligibility checks retire this transient record.

The ordinary transit overload passes no retained construction path and
keeps its original behavior. No Brain memory, profession, native activity,
clock, work reach, payment or original whole-journey deadline is changed.
Independent source review found no blocking ownership or stale-endpoint
issue. Native causal, original movement and full-journey qualification are
still required; this candidate is not yet a proven fix.
