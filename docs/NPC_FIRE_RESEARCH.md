# NPC Fire field research and Forked Flame Pillar

Status: integrated source implementation. All 22 new focused model controls pass; native gameplay and hosted acceptance remain pending. The approved proposal remains `build-support/ie03-fire-research-design-v1/PLAN.md`, SHA-256 `4410842c33ce619d16834288cefcf3556692d021df543e6a86ae5aa7d83c5398`.

## The first complete research component

The independent, default-off `NPC_RESEARCH` option permits one prospective NPC Fire discovery. A managed Hunter who already owns Fire and has the earned `fire_intermediate` and `fire_advanced` milestones can complete three paid Kindled Mark → Flame Pillar experiments in distinct original dungeon encounters. Each successful experiment requires actual surviving primary and secondary HP loss and the original mark's consumption. The third sample earns `fire_research_forked_pillar_v1` in that Hunter's existing `FamilyProgress.completed` set.

That certificate permits the authored **Forked Flame Pillar** (`fire_forked_pillar`) through the existing managed cast, fatigue, deadline, field geometry and damage owners. The technique requests two narrower columns at HIGH cost and a 220-tick ability cooldown. Loaded geometry may clip a column; the existing shared formation hit budget prevents overlapping cells from multiplying a victim's exposure. This is an initial authored technique, not a universal balance calibration or an automatic numeric power multiplier.

The option does not grant Fire, ordinary mastery, XP, rank, System, Authority, God, a new talent score or a player skill. Existing theft research and player laboratory records are not repurposed. Research status is available through the existing owner-authorized `/hunterevolution researchstatus <hunter-uuid>` command; `/hunterevolution npc_research enable|disable` uses the existing policy permission and revision owner.

## Existing owners and exact boundaries

| Responsibility | Existing owner and observation |
| --- | --- |
| Original raid admission | The final pinned `GateEntryManager.spawnRaidHelpers` return, after native body creation and the complete `hs_active_gate_npcs` roster. No helper, profile, power session or admission is created by this observation. |
| Original encounter | The current `DungeonInstanceSavedData`, exact `Instance` and active `EncounterState`, tracked mob UUIDs, marker records, and actual placed-room bounds. The original room/passages remain the party geometry. |
| Mark payment | `PowerMarks.kindle` stages an `afterCommit` observation of the same actual native invocation. Only a positive, nonborrowed `MANAGED_FATIGUE` receipt activates it. |
| Field payment | The actual added `PowerFieldEntity` and its private step lease stage their separate later positive receipt. Definitions, holder scope, catalogue fingerprint and Evolution revision are bound. |
| Useful outcome | The exact synchronous original `LivingEntity.hurt` return and `LivingEntity.actuallyHurt` HP write inside each original leased field hit. Both targets must lose at least 1 HP and survive with at least 1 HP. |
| Completion | The original removal of that exact Kindled Mark after a real primary/secondary field interaction. The observation does not change damage, hit return, mark lifetime, effect, fatigue or cooldown. |
| Durable knowledge | Existing `PowerPortfolio` revision CAS, `FamilyProgress.evidence/completed`, and `ChallengeProgress`. No additional SavedData, identity ledger, XP curve or resource balance. |
| New consumer | An exact new-ID gate in `PowerEvolution.canUse`, before ordinary mastery/legacy fallbacks. Existing managed AI candidate and executor paths already consult this gate. Old IDs retain their prior behavior. |

The final helper return is the third pinned RETURN in `spawnRaidHelpers` (bytecode offset 1048), after the roster write at 945 and native dirty mark at 961. The native HP observation targets the single original `LivingEntity.setHealth(F)V` call in `actuallyHurt` (offset 249). Each mixin requires exactly one matching injection. The source-only classfile audit and provider hashes are retained in `build-support/fire-research-implementation/native-seams/manifest.json`; no Java was executed to obtain that audit.

## Lifetime, pauses and preservation

The original admission witness retains exact player/connection, helper bodies/profiles, native owners, party/gate IDs, Instance and geometry. It never discovers replacement helpers by scanning later. Ordinary gate chunk unloading may rematerialize only the same saved gate UUID after the original `UNLOADED_TO_CHUNK` removal; discarding or replacing a still-live gate cannot inherit admission.

Each paid mark and field owns a separate one-way invalidity latch. An actually observed profile, session, party, policy, catalogue, target, encounter or time mismatch retires that experiment. Restoring A after observing B cannot revive its payments. The unchanged original admission can support a genuinely fresh paid experiment after restoration. A failed or incomplete attempt adds no persistent evidence.

Samples require three distinct original Instance-plus-encounter identities and secondary targets, at least 200 actual native ticks apart. Their UUIDs are deterministic hashes of the original instance, encounter, Hunter, targets and two actual invocation UUIDs. The stored magnitude is one completed experiment; it is not labeled as damage. Exact HP observations authenticate the transition separately.

Only successful samples enter the existing bounded portfolio. Partial records hold at most two samples; completion replaces that pending record with the certificate. Existing limits of 64 evidence records and 128 completed IDs remain unchanged. Full or malformed storage refuses the new sample while preserving the original state. The transition leaves ordinary `earned`, `legacyAbilities` and `lastOutcomeTick` untouched, so research cannot consume another technique's same-tick mastery slot.

Portfolio schema 2 is unchanged. Evolution schema 9 appears only after explicit research adoption; earlier constructors and optional adoption fields retain their previous behavior. Pausing retains completed knowledge, retires live experiments and suspends this new variant. Enabling after a raid has already entered does not fabricate an admission witness. A server restart retains successful saved samples but reconstructs no half-finished mark or field experiment. Cross-file crash atomicity is not claimed.

The exact version-one catalogue shape is checked for both experiment techniques and the new consumer. An edited cost, duration, damage, node count, operator, required stage or numeric parameter type cannot silently broaden this certificate. Other original Fire techniques remain available according to their existing rules. The research facade does not initialize Society/Dungeon code when those providers are absent.

## Planned native qualification

The dedicated native holder will reuse the existing real capital, original player registration and generated dungeon fixtures. It will select the shipped `slrdungeons:kobold_fortress`, whose original normal encounters spawn two to five native Kobolds, depending on the original room. The fixture will create disclosed valid available native helper profiles, then use public-team selection and confirmation, original reservation/payment, queue/generation, and the actual helper-spawn return. No helper roster, Instance, encounter, target UUID, research receipt or discovery certificate will be installed by the fixture.

Initial owned Fire, earned Intermediate/Advanced milestones, native aptitude and ordinary entry funds are disclosed setup. They establish prerequisites for the new component and are not evidence of a complete newly earned Fire journey. Any controlled position input must remain inside original loaded room geometry with actual collision/LOS checks; no pathfinding acceptance is inferred.

Three required journeys are planned:

1. **Earned discovery and consumer:** verify pre-certificate refusal, three distinct real paid mark/pillar experiments, exact original HP writes/mark removals, the existing portfolio transition, a later paid Forked Flame Pillar cast with actual installed cells and useful native damage, and original profile save/factory reopen. Ordinary source XP or mastery may progress through its own real combat owners; the research writer itself must leave those fields unchanged at its exact commit boundary.
2. **Paused, non-useful and replay:** preserve blocked/absorption-only/no-secondary outcomes as nonqualifying, refuse another sample from the same encounter, observe an actual option pause during a paid delayed source, restore the option without reviving it, and require fresh later paid evidence. Existing ordinary Fire still operates while research is disabled.
3. **Owner and session lifetime:** observe a controlled exact owner/session mismatch, restore only the fixture-owned change in `finally`, prove no old payment revival, then prove a fresh paid experiment under the unchanged original admission. Replacement, cleanup and subsequent ordinary behavior remain separate assertions.

The reader will bind actual native XML, untouched proof NBT and original Society/Instance files to the complete unchanged compiled/resource/provider inputs. It will independently recompute native fatigue/deadline deltas, original float HP changes, payment-to-mark/field/consumption joins, tracked encounter and marker membership, deterministic sample IDs, certificate transitions and the authored geometry. Runtime object identity is a source-bound observed fact, not something NBT value equality alone can establish. Corruption controls will exercise coherent false payment, source, target, encounter, lifetime, certificate and owner claims. Model controls and source review will remain distinct from actual native acceptance.

The authoritative per-family input is `powers/families/fire/abilities.json`. Lead-owned deterministic generation has added exactly `fire_forked_pillar` to the aggregate catalogue, from 327 to 328 abilities. Every prior ability remains byte-equivalent as a JSON value and in its prior relative order; all nine other generated outputs remain byte-identical. The original source handoff remains frozen separately from this integration.

The isolated model gate compiles in 2.838 seconds and passes 22 cases in 1.521 seconds, with no skipped, aborted or failed cases. Its source/dependency manifest is `9f57d922b161fde6f354d25ec7a9beb9436459a97a5eceff8dcb7b87b63be870`; its unit log is `a208f2ccad21b6f3c7d3ce89acdb54138ce05b205a819d0392eb57171077633e`. The ordered 19-source-path and one-aggregate integration receipt is `de1e734cd25c3435f6ed4e23662441c846322408b6bc08ca3c82c6a192d484ec`. These are model and source-generation results, not native experiment receipts.
