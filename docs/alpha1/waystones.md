# Alpha 1 Waystones integration

## Source and delivery boundary

The isolated candidate pins **Waystones 21.1.48** and **Balm 21.0.68** for
Minecraft 1.21.1 / NeoForge. `addon/alpha1-waystones.lock.json` records exact
upstream identities, required ranges, byte sizes and hashes. Both original
archives were downloaded independently from their official CurseForge CDN and
Modrinth mirrors; each pair had identical SHA-256. The Modrinth SHA-1 and SHA-512
also matched the downloaded bytes. This is artifact verification, not gameplay
acceptance. The active published pack lock is not changed by this audit.

| Provider | CurseForge project/file | Modrinth project/version | Bytes | SHA-256 |
| --- | --- | --- | ---: | --- |
| Waystones 21.1.48 | 245755 / 10031522 | LOpKHB2A / EpHwPiaA | 1,254,655 | `55d35d06bc273a97324c0a24728d199dc9e42f43c57f62d3ec61969eb09bae06` |
| Balm 21.0.68 | 531761 / 10032224 | MBAkmtvl / b9HO7oBA | 786,009 | `41aec12fadabbde86c6cad44b69996d6b23e1b8ac3a64ae64e4affeac82f18c5` |

Waystones requires Balm >=21.0.59. Balm includes its native Kuma API 21.0.8+1.21
provider in its JAR; it must not be installed a second time. Its embedded archive
is 32,710 bytes with SHA-256
`cf04355de63f96a84a10309d1c985200eb54b7bc614c7c3b556b39209e829f40`.
Neither artifact declares another required external mod for this loader/version.
Shogi, mentioned in current upstream descriptions for newer Minecraft versions,
is not a dependency of these 1.21.1 archives.

Official sources:

- [Waystones file](https://www.curseforge.com/minecraft/mc-mods/waystones/files/10031522)
- [Balm file](https://www.curseforge.com/minecraft/mc-mods/balm/files/10032224)
- [Waystones exact metadata](https://api.modrinth.com/v2/version/EpHwPiaA)
- [Balm exact metadata](https://api.modrinth.com/v2/version/b9HO7oBA)
- [Waystones exact source](https://github.com/TwelveIterations/Waystones/tree/7e28aca5f0a71827fb2cfbbfb151ca76519149f8)
- [Author permissions](https://mods.twelveiterations.com/permissions)

The artifacts are All Rights Reserved. The author's modpack permission permits
modpack use and prohibits publicly rehosting the JARs or associated material.
Delivery must reference official downloads. The adapter neither modifies nor
embeds either upstream archive or source. The upstream return-scroll and warp
stone icon attribution remains in the upstream JAR and is not copied here.

## Runtime policy

`Alpha1Waystones` is loaded and registered only when both provider mods are
installed. Its handlers act only when `Alpha1Profile.enabled()` selects
`alpha1-awakening-v1`. Other development profiles retain their original behavior.

The player travels between actual ordinary Overworld Waystones that the same
player has activated. A selection packet, modified configuration, an inventory
button, a scroll, a warp plate, a transient target or a forced provider API call
does not bypass discovery, physical-source proximity, permissions or native
danger state. Mob/pet/leash transport is unavailable in this profile. Native Gate
entry, return portals, death recovery and Job Change controls are unaffected:
the adapter observes Waystones events only.

Admission reads native dungeon/preparation flags and instance/owner records,
the native Job Change states, existing tournament and training owners, recent
native incoming/outgoing combat timestamps, the actual loaded hostile targets,
and existing current-action and movement-control owners. It creates no combat
timer, teleport registry, progression value, currency balance or NPC scheduler.
Existing property admission applies to both stones and the final landing.

The supported provider boundaries are deliberately distinct:

1. `WaystoneTeleportEvent.Pre` refuses before requirements are consumed or
   destination chunks are requested.
2. `WaystoneTeleportEvent.Prepare` adds a supported preparation task that rechecks
   the same actor, source, destination and native state after loading and before
   requirements consumption, including the provider's own resolved safe landing.
   Merely cancelling this event would be insufficient:
   the pinned provider does not read its cancellation flag. A refused forced
   request also clears the event's supported chunk-position set.
3. `WaystoneTeleportEntityEvent.Pre` rechecks the actual final entity, native
   state and landing immediately before movement, including provider forced/direct
   paths. An existing override result cannot turn a denied move into success.

Final landings must remain close to the selected native stone, loaded, inside
the world border and build height, supported, collision-free and permitted. The
adapter does not generate a destination, replace obstructing blocks or teleport
somewhere else when arrival is unsafe.

The pinned provider's original block-entity load callbacks can record either
half of a two-block stone as its native coordinate. The adapter observes the
actual lower/upper block properties and requires the same native UUID in both
matching halves. It does not rewrite that coordinate or create a second ID.
FULL chunk completion can precede NeoForge's original block-entity `onLoad`
pass. The supported preparation future waits until `ServerTickEvent.Post` in
a strictly later native tick, then rechecks the original actor, stone UUIDs,
physical site and every travel guard before consumption. The same boundary
applies to warm requests. The queue permits one request per original player
and at most 256 total; a stopped server, disabled Alpha profile or rolled-back
clock refuses pending work. The adapter never calls `onLoad`, accepts NBT as
an alternate identity owner or requests extra terrain. See the
[cold-load review](waystone-cold-load-review.md) for the retained refusal,
native lifecycle proof and test scope.
The provider resolves its own arrival at a block center, so a native upper-half
anchor may arrive 1.5 blocks above the floor. The guard checks the player's full
body and entire short descent for collisions, fluids and hazards, and requires
solid safe support across the body width. It never invents a floor or moves the
native destination to make an unsafe arrival pass.

The candidate `config/waystones-common.toml` should contain:

```toml
[general]
defaultVisibility = "ACTIVATION"
allowEveryoneToManageGlobalWaystones = false

[teleports]
enableCosts = false
transportPets = "DISABLED"
transportLeashed = "DISABLED"

[inventoryButton]
inventoryButton = "NONE"

[worldGen]
wildWaystonesDimensionAllowList = ["minecraft:overworld"]
spawnInVillages = "REGULAR"
```

These settings use the exact 21.1.48 configuration fields. The server-side
restrictions remain enforced if those display/generation defaults are changed.
The ordinary native Waystones requirement and payment implementation remains
in charge; the addon does not replace it with a second fee system.

## Settlement hub identity

`ensureHub(level, facilityId, pos, facilityOwner, expectedNativeId, label)`
requires the current infrastructure plan, a genuinely ready Association facility,
its exact reserved forecourt position, and the deterministic facility owner
derived from the current plan fingerprint and facility ID. The position mirrors
the existing terminal: entrance minus three blocks along the perpendicular axis.

First creation uses `WaystonesAPI.placeWaystone`; Waystones creates the actual
UUID and its two native block entities. The adapter sets the reserved facility
owner, readable name and activation visibility through `MutableWaystone` before
returning to the native server tick. No player is activated automatically. The
calling infrastructure owner records the returned native UUID in its own saved
facility state; it does not become a teleport registry.

On repeated ticks or reopen, an exact matching native UUID and facility owner is
reused. If the caller's receipt was not persisted before a crash, the intact
native stone can be reconciled only when its type, both blocks, position and
reserved owner match. A foreign stone, mismatched UUID, occupied block entity,
missing previously recorded hub, missing ground or unsafe landing refuses
without replacement. An unreadable or partly saved world is a repair blocker,
not permission to create a second destination or overwrite a player's blocks.

## Verification inventory and remaining proof

The dedicated Waystones `alpha1Test` inventory contains thirteen original native cases:

- Activated physical stone travel moves the original survival ServerPlayer and
  preserves existing XP, Hunter progression and mana, including a forced
  original codec-to-onLoad gap immediately after native FULL completion.
- Cold native block-entity deserialization waits for original initialization
  before one native requirement consumption and actual travel.
- Removing a cold target's physical half during preparation refuses before
  requirement consumption or movement.
- An undiscovered destination refuses without consuming requirements or granting
  activation.
- Native Gate preparation, instance ownership and each active Job Change stage
  refuse while preserving those native records.
- Portable/unbound travel, additional entities, leashes, outgoing combat and fire
  refuse without clearing their original state.
- Forced provider travel and direct final-boundary calls cannot bypass trial
  restrictions, keep an earlier cancelled success override or redirect a valid
  stone to an arbitrary coordinate.
- A trial entered while asynchronous preparation is pending refuses before
  requirement consumption.
- Moving away during asynchronous preparation refuses without charging;
  changed source/target UUIDs, site and actor identity are also refused during
  the cold wait.
- An obstructed native arrival refuses before the original requirements owner
  consumes anything and retains the player's discovery.
- Native hub creation, exact-identity reuse, crash-receipt reconciliation and
  native serializer round-trip preserve one provider-owned stone.
- Native block-entity deserialization and original lower/upper load callbacks
  retain one usable recorded hub identity.
- Foreign/occupied sites, unsupported ground, missing recorded blocks and
  blocked landings never create a replacement destination.

These fixtures use declared controlled native setup. They are not evidence of
natural survival onboarding, an earned Gate loop, human-input play, a whole-JVM
same-world reopen, a generated-settlement journey or rendered UI acceptance.
Record actual compilation and native results on the final integrated source;
the original artifact audit and authored fixtures alone do not qualify release.
The concurrent-candidate reconciliation retains the production adapter from
`35fe6da9` and the compatible deterministic cold-load fixtures from `49eb9fc7`.
The complete inventory remains 74 cases. These combined fixtures require fresh
execution on the integrated source; earlier source-bound results do not
qualify the reconciliation.
