# Titan — implementation status

At exact native source `3745afb834a2e7ab1a49bac315b92eeb0367ff6c`, the ordinary connection/body driver makes the full body/held-melee/foreign-scale cleanup case pass. The actor expands its actual collision box, settles real ordinary held-weapon damage with the pinned Epic Fight stack installed, and restores its precise previous body while retaining the foreign permanent modifier. The active-form NBT case also passes. This verifies those particular native operations, not animated Epic Fight combo retargeting or complete Titan acceptance. The full suite is 490/493; the remaining Titan clearance negative reports actual `scale=2.0 prior=1.0 mana_debit=440.0 cooldown=true` under the loaded ceiling. The other two failures are the retained funding regressions. Source/XML/log evidence is retained under `test-results/forms-support/3745afb-native-body-pass-clearance-gap/`.

At native source `d5639a32066435f4c7d62fec320810986c7b512e`, the active-form entity save/load case passes: Titan ownership, learned skill and a foreign permanent scale modifier survive while transient form scale remains unsaved. The low-ceiling admission negative fails; the current legacy cast accepts expansion where the required full standing body does not fit. This is an actual FORMS-004 reproduction, not collision acceptance.

The companion real-body/held-melee/cleanup case fails at its first body-dimension assertion before reaching melee. Pinned native source inspection distinguishes `ServerPlayer.tick()` (game mode/spawn grace) from `ServerGamePacketListenerImpl.tick()` -> `player.doTick()` (ordinary living-body/pose/scale updates). Mock login does not register its transport in the native connection listener. The revised family test drives that exact ordinary connection tick once per real server tick only when the native connection list does not own it; it forces no bounding box, clock or expiry. Diagnostic output and a new native run are required before deciding whether any production body-refresh gap exists. No shared fixture or transformation owner is changed. The original four-failure full report is retained under `test-results/forms-support/d5639a3-native-persistence-and-titan-gaps/`.

Owner: `forms-support`. Stable family ID: `titan`.

Full-family acceptance: **pending**. Preserved registration, starter or component
evidence does not establish complete moveset, mastery, Transcendence, Authority,
fusion, balance or performance acceptance. Keep unverified content explicit.

## Preserved checkpoint row

| Titan | Titan Form; Titan Stomp; Titan Authority | titan_authority — signature | Passed locally | Passed locally | Pending |

## Lane evidence

Record source SHA, commands, native outcomes, rendered artifact links, counters,
cleanup/save checks and remaining shared-interface requests here. Do not commit
runtime worlds, private logs, credentials or third-party mod JARs.

## Forms/support lane intake — 2026-12-01

Branch `power/forms-support` starts at verified READY `09715a8d83e702d53210b8a11a768352b99ec642`. Family-local asset research now records primary project links, permission decisions and preserved reusable resources. Research remains `in_progress`: no new donor art was imported, no comparative rendering is claimed and the complete moveset/Transcendence is not yet accepted. Native costs, stable skill IDs/names and existing gameplay remain unchanged by this research checkpoint.

## Shared dependency map

Pending contracts: `FORMS-002, FORMS-003, FORMS-004`. Confirmed impact protection, reversible giant-frame attributes and safe scale admission/recovery. These are required reviewed capabilities, not delivered interfaces or family-completion evidence. See the [lead-owned shared API register](https://github.com/anjo7778/Hunters-and-Gates/blob/feature/complete-power-families/docs/POWER_SHARED_API_STATUS.md) and the detailed Healing, Reflection, Saiyan and Angel requests in this lane.
