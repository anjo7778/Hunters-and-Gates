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

It reads actual generated counters and their original full-footprint completion
owner. The player walks through the real Association doorway using ordinary
native movement input before evaluator interaction, then walks back to the
public forecourt. Every block interaction must use a real unobstructed native
outline ray within ordinary survival reach. It opens the generated native SLR evaluator through block interaction,
observes that evaluator's real session, and renders its native screen. Native
evaluation acceptance is a separate journey; this fixture grants no class. It
opens the existing facility-scoped Society Association page through the real
terminal control.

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
4. `native_association_view`
5. `finite_paid_purchases`
6. `native_equipment_crafted`
7. `native_block_discovery`
8. `native_menu_travel`
9. `native_food_consumed`
10. `same_world_reopened`
11. `native_identity_retained`
12. `private_gold_unchanged`
13. `clean_shutdown`

The log must contain `HUNTERS_GATES_ALPHA1_CLIENT_PASSED`. A process exit or an
intermediate `running` receipt is insufficient. Native crashes, missing
screenshots, deadlines, stale source/run IDs, unavailable services, and failed
terrain admission remain failures with their actual current step.

## Required rendered frames

| Name | Actual rendered subject |
| --- | --- |
| `01-creation` | Alpha compact settlement creation settings |
| `02-first-spawn` | Untouched native survival spawn at the actual Association |
| `03-evaluator` | Actual native SLR evaluator screen and session |
| `04-association` | Existing physical Association's scoped Society page |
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
