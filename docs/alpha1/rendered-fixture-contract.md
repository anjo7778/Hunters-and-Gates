# Alpha 1 rendered settlement fixture contract

This document specifies evidence that must be produced by an actual client run.
It is not a test result. No successful native or rendered run is asserted here.

## Launch and isolation

`RenderedAlpha1SettlementSmoke` exists only in `src/alpha1ClientTest/java`.
The isolated client entrypoint selects it with
`huntersgates.alpha1Client=true`; it rejects another fixture being selected at
the same time. The production addon does not contain this fixture.

The actual game directory must end in `alpha1-client/<run UUID>` and contain
`alpha1-client.marker` with that same canonical UUID. A pre-existing
`alpha1-client-evidence/result.json` is refused. Required system properties are
`huntersgates.alpha1Run`, `huntersgates.alpha1Source` (exact lowercase 40-character
commit), and `huntersgates.alpha1Seed` (the production candidate seed, 9).
The client framebuffer is exactly 1280 by 720 pixels. Each native step has a
180-second independent deadline; the whole disposable run has a 20-minute
deadline, including native close/reopen. Timeout evidence cannot be overwritten
with a later success callback.

## Scope and declared inputs

The fixture creates an actual normal-noise Overworld through the native
creation screens, with survival, normal difficulty, structures enabled, no bonus
chest, commands disabled, and ordinary daylight, weather, mob and random-tick
rules. It asserts the production Alpha release profile, naturally admitted two
settlement sites, original plan fingerprint, and native first spawn at the
Association before any fixture relocation or funding.
The fixture also verifies the untouched seed default and the recoverable
pre-creation correction of an explicitly unsupported seed. That correction
must occur while the target world directory is still absent. The exact compact
country size is 1,024 blocks.

Before the untouched first-spawn image, the fixture waits at least 240 actual
native HUD ticks for startup announcements to expire. It reads the pinned
native title and overlay timers and retained chat history: both timers must
have expired, the chat queue must be empty, and every retained chat message
must be at least 200 HUD ticks old. It repeats this check when taking the
frame, leaves the native HUD visible, and never clears titles or chat. The
`initial_hud_settled` observation records both HUD tick values, their elapsed
ticks, the remaining timers, retained chat count and youngest age, queue size,
and the unchanged visible UI policy. The original 180-second step limit still
applies; missing or continuing announcements cannot be silently hidden.

It reads actual generated counters and their original full-footprint completion
owner. The player walks through the real Association doorway using ordinary
native movement input before evaluator interaction, then walks back to the
public forecourt. Every block interaction must use a real unobstructed native
outline ray within ordinary survival reach. It opens the generated native SLR
evaluator through block interaction, holds its real contact chamber through the
original timers, waits for the native result, and clicks `ACCEPT RESULT` followed
by `CLOSE RECORD`. It then opens the existing facility-scoped Society Association
page through the real terminal and clicks `Register` and `Collect license`.
Those actions occur before any controlled funding, hunger or relocation input.
No session, timer, class, rank, inventory, registration or progression value is
assigned by the fixture.

The native evaluator outline extends beyond its owning block. The fixture
selects aim points from actual outline portions inside that block so the native
world ray can visit its owner; it accepts only a real unobstructed block hit
within 4.5 blocks. It does not manufacture a hit result or change the evaluator's
shape. A failed ray reports the actual eye, target and observed obstruction.

After an observation relocation, the client must receive the actual expected
lectern, crafting table or native Waystone block before interacting. A matching
player position or a present client chunk container alone cannot establish
that its block payload has arrived. These waits retain the original step
deadline and do not request extra chunks or place replacement blocks.

Native Waystone arrival is observed after the actual player has settled on its
supported floor. The provider may initially deliver the player one block above
that floor; the fixture waits for ordinary gravity and grounded state before
recording the observation position. It never adjusts the arrival or moves the
player to make a screenshot pass.

After the first arrival frame, the meal setup turns only the camera away from
the actual hub at horizontal pitch. It waits for a later world frame, invokes
the original native picking owner, and requires a MISS at the unchanged
4.5-block survival interaction range before holding the use key for the paid
bread. The same ray is checked again at the eating action. This prevents the
held key from reopening the looked-at Waystone after native food consumption.
It does not move the player, close an unexpected menu, change capture readiness,
or increase a deadline. The receipt must retain the completed checkpoint
`native meal use faces clear air`; entering a `saved ...` wait in the log is
not proof that its PNG was written.

While either real menu journey is pending, the fixture publishes a bounded
diagnostic heartbeat every 20 client ticks. It retains the provider observer's
original event results and the city generation owners' existing diagnostic
snapshots, with current server time, actual player position and destination
chunk availability. These reads do not request chunks, replay generation,
change guard results, retry travel or complete an arrival. The
`native_travel_diagnostics` observation is diagnostic only; it contributes no
success attestation and cannot substitute for either actual destination.

The observer uses passive native listeners only; it does not append preparation
tasks or complete futures. It records the provider's terminal error and actual
received ActionBar text. A real terminal refusal immediately fails the matching
rendered wait, bound to its original native context, server instance, player
object, source and destination. A newer matching request cannot inherit an old
context's refusal. Successful provider completion still does not establish
arrival: the unchanged actual movement, grounded floor, XP and saved identity
checks must all pass. Chunk diagnostics distinguish a present native ticket from
an actually loaded FULL chunk and include the provider's target-boundary columns
without loading them. Failed reports and screenshots remain failed evidence.
On the exact native server's stopped event, the observer releases its live
context/player/server references and keeps only copied historical rows. Context
IDs continue increasing across reopen. Weak stopped-server keys reject late
callbacks without retaining the closed world; the new server's live contexts
still use exact actor/server identity matching.

The `onboarding` observation retains before/after native class, rank, original
reward markers, bound Hunter ID, public registration, bound Association license,
inventory, private Gold, public Credits, System/job and native XP. Evaluation
must supply exactly its original unopened class starter-pack item where the
pinned native reward owner provides one, plus one bound Hunter ID. Registration
adds exactly one bound Association license. Original SLR 1.3.3 does not provide
an Assassin starter-pack item through this initial reward path; the fixture
does not manufacture one. Level, XP and both wallets remain unchanged, System
and job remain unearned, and the original evaluator session must retire.
Same-world reopen must retain the accepted class/rank, markers, registration,
credentials and their native item components.

This is automated qualification of the initial evaluation and registration
portion. Later supplied money and relocations remain controlled component
inputs; Gate combat, Cartenon, earned progression and first Job Change are
separate requirements. The entire receipt still makes no natural-survival or
human-input acceptance claim.

The following controlled inputs are recorded with exact before/after values:

Before each setup mutation the server thread also annotates the independent
`Alpha1NaturalJourneyObservation` trace through its read-only
`recordFixtureInput` boundary. That trace cannot present this controlled
component session as accepted natural survival.

- Up to 12 observation relocations, each to an actual supported clear floor,
  with at most one explicit native chunk request per relocation. Relocation
  resets the disposable player's fall distance. No terrain or facility is
  placed, replaced, or marked complete.
- Exactly 1,000 test Credits added through the selected public wallet. No
  private System Gold grant is made. The original private Gold value is checked
  throughout purchases and after reopening.
- One controlled hunger input of 8 with zero saturation. Recovery must then
  result from eating the actually purchased bread through native item use.

The fixture buys one bread, two iron ingots, and one stick through actual finite
terminal offers and real button clicks. Each purchase must debit the exact
public price, decrement the advertised stock by one, and deliver exactly one
item. The iron sword must come from the real native workbench menu and recipe,
consuming those paid materials. This proves ordinary early equipment crafting;
it does not prove Hunter equipment drops or earned System progression.

Both Association Waystones must already have genuine native IDs bound by the
production settlement owner. Discovery uses actual block interactions, never
the activation API. Travel uses the native destination screen and its real
buttons. The native block, database, facility receipt, deterministic facility
owner, dimension, and exact generated forecourt location must agree. After
reopen, a second real native menu journey reaches the other original hub.
Alpha's production provider configuration disables travel costs. Both journeys
must retain the exact native experience level, total and progress; this fixture
grants no experience and applies no test-specific cost override.

Native save/reopen compares the same world and player, plan fingerprint,
original Waystone IDs and discovery access, public wallet, private Gold,
inventory slot contents including native item components, food, saturation,
and native XP. The fixture does not restore, reset or re-grant these values
after reopening.

These controlled inputs mean the result always states
`natural_progression: "not_claimed"` and
`human_visual_acceptance: "pending"`. Natural survival and visual review of
the captured frames remain independent release acceptance requirements.

## Required terminal receipt

The output is `alpha1-client-evidence/result.json`:

| Field | Required value or validation |
| --- | --- |
| `schema` | `1` |
| `kind` | `alpha1_rendered_settlement_components_v1` |
| `status` | `passed` only after actual final server shutdown |
| `source_commit` | Exact commit being qualified |
| `run_id` | Exact canonical UUID in the launch marker |
| `observations.world.seed` | Exact requested seed |
| `observations.world.preset` | `minecraft:normal` |
| `observations.world.commands` | `false` |
| `observations.world.planned_facilities` | `24` |
| `observations.world.plan_fingerprint` | Original 64-character native plan hash |
| `transactions` | Four exact finite native purchases |
| `native_waystone_ids` | Two distinct original native UUIDs |
| `observations.reopen_native_item_components_equal` | `true` |
| `relocations`, `explicit_chunk_requests` | Within their explicit limits of 12 |
| `attestations` | Every key below is exactly `true` |
| `screenshots` | Every required frame below, with actual PNG and matching SHA-256 |

The required attestation keys are:

1. `normal_production_world`
2. `unmodified_association_spawn`
3. `native_evaluator_opened`
4. `native_evaluation_accepted`
5. `native_association_view`
6. `native_association_registered`
7. `native_onboarding_retained`
8. `finite_paid_purchases`
9. `native_equipment_crafted`
10. `native_block_discovery`
11. `native_menu_travel`
12. `native_food_consumed`
13. `same_world_reopened`
14. `native_identity_retained`
15. `private_gold_unchanged`
16. `clean_shutdown`

The log must contain `HUNTERS_GATES_ALPHA1_CLIENT_PASSED`. A process exit or an
intermediate `running` receipt is insufficient. Native crashes, missing
screenshots, deadlines, stale source/run IDs, unavailable services, and failed
terrain admission remain failures with their actual current step.

## Required rendered frames

| Name | Actual rendered subject |
| --- | --- |
| `01-creation` | Alpha compact settlement creation settings |
| `02-first-spawn` | Untouched native survival spawn at the actual Association |
| `03-evaluator` | Actual native SLR evaluator screen after accepting its original result |
| `04-association` | Physical Association's scoped Society page after registration and license collection |
| `05-shop-before` | Actual finite shop services before the purchase |
| `06-shop-after` | Actual shop response after paid bread purchase |
| `07-workshop` | Actual workshop services and finite materials |
| `08-crafted-equipment` | Actual purchased-material native iron sword held in world |
| `09-native-waystones` | Actual provider destination menu after two block discoveries |
| `10-waystone-arrival` | Actual native first-hub arrival |
| `11-food-recovery` | Actual native bread consumption and hunger recovery |
| `12-reopened` | Original second hub reached by native menu after same-world reopen |

Each screenshot records exact dimensions, frame counters, screen class,
sampled rendered detail, SHA-256, and actual player position where applicable.
Rendered detail checks identify blank frames; they do not replace inspection
of the actual PNGs for layout, legibility, physical access, or visual defects.
