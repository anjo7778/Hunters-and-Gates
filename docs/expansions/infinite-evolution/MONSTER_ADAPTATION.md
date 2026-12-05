# Observed monster tactics

The existing monster-growth option now permits one authored form of tactical learning: a conserved ecological individual can learn to reposition after meaningful projectile wounds. The original ecology owns this memory alongside that individual's identity, health, finite supplies, growth and objective receipts.

Only the original native health write during an accepted projectile hit can supply an observation. The attacker must be a currently visible, loaded, living enemy with the original live projectile ownership; creative or spectator players, invisible attackers, allies, farm-marked actors, environmental damage, melee damage, absorption-only damage and rejected damage do not qualify. Each observation requires at least half a health point or 0.5% of the monster's maximum health, whichever is greater. Separate observations need distinct projectiles and at least 200 original simulation ticks. A raw health edit or standalone event-bus damage report supplies no observation.

After two observations, goblins, orcs, dragons and demons can seek a reachable piece of cover when facing a visible enemy at range. After three, these species and beasts/insectoids can make a short lateral reposition when cover is unavailable. This route is not authored for fungal creatures or undead. It grants no damage reduction, immunity, extra speed, teleportation, XP, resources or new population.

The actual native navigation evaluates at most twelve nearby positions every forty ticks. Every accepted path node must remain in loaded terrain, the world border and the guard's existing home restriction; remaining nodes are checked again during movement. Paths longer than 128 nodes are rejected. The path lasts at most twenty ticks, and ordinary retreat, combat and objective rules retain control. Losing sight allows only the already admitted short path; it does not reveal a hidden enemy's new position. A failed route leaves ordinary navigation available.

Memory retains the identities of at most three distinct projectile observations per original individual. A completed three-observation lesson remains fixed for fourteen committed ecological days, then requires new learning. Reusing either earlier projectile cannot create a third observation. Surviving unload/reprojection retains the same identity and memory. Death retires that memory; a successor does not inherit it. Disabling future monster growth retains already learned, still-current behavior and permits no new observations. No absent-time encounter is invented by offline processing.

Ecology records without adaptation retain their original schema-10 or schema-11 bytes. A first observation uses schema 12. Decoding checks the original individual and home, bounded observations, chronology, duplicates and trailing bytes; malformed data follows the existing whole-record preservation path.

## Verification

Focused model tests cover unchanged older encodings, no XP/resource changes, rate and identity rejection, bounded memory, original lease replacement, death, expiry and malformed records. All three native adaptation cases passed in the combined local run of 483 unit cases and 52 native cases:

- Actual awakened native projectile hits supply three distinct wounds. The real goal moves the original body, and original disk save/reopen and reprojection retain its identity, health and memory without XP or extra supplies.
- Cancelled, absorbed, hidden, occluded, allied, creative, farmed, invulnerable, unowned and disabled sources cannot teach. The unowned conventional attack remains rejected by the original magical-beast protection; it is not relabeled as accepted damage.
- The native pathfinder produces a reachable endpoint inside the home whose actual obstacle detour crosses outside it. The goal rejects that route. A subsequent safe route runs, then a changed home restriction rejects its remaining outside nodes.

Earlier failed fixtures remain retained. Corrections supplied an actually awakened shooter, native physical footing and valid obstacle geometry; they changed no production damage, navigation or home protections. The independent gate requires every named case. Exact committed-source hosted qualification follows the local run. These authored numerical choices remain provisional gameplay tuning, not completed balance testing or all planned monster adaptations.
