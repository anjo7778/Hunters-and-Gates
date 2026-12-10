# Native SLR integration

This note records the API inspected in the exact dependency files pinned by
`pack.lock.json`. The Java bridge is original addon code; third-party binaries
and inspection output stay outside the source tree.

The current [hunter class contract](HUNTER_CLASSES.md) replaces independent
family selection. Ordinary contributed abilities bind to their exact registered
native class. Shared utility runes and guarded rare-job techniques may have
classless registry metadata; every execution still checks actual class/job
eligibility. Saved family identifiers are archival compatibility data.

## Inspected dependencies

| File | SHA-256 |
| --- | --- |
| `SLR1.3.3.jar` | `06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb` |
| `sls-1.2.2.jar` | `04bbce31305aa29ee806eb88ebfa2f7c4a031f44a95ba824ddf366af50fa8d0b` |

SLR declares mod ID `sololeveling`, version `1.3.3`, Minecraft `[1.21.1]`,
NeoForge `[21.1.244,)`, and GeckoLib `[4.9.2,5)`. The pack's NeoForge 21.1.259
and GeckoLib 4.9.5 satisfy these declarations. That is metadata validation;
runtime compatibility still requires the build and integration tests.

## One owner of progression

`com.huntersandgates.integration.NativeHunterAccess` reads the native state.
It never writes the native hunter class, rank, System flag, level or mana.

| Concern | Native API / state |
| --- | --- |
| Whether a hunter has awakened | `HunterClassRegistry.isAwakened(Entity)` |
| Assigned native class | `HunterClassRegistry.of(Entity).id()` |
| Rank | `HunterProgress.rank(Entity)` |
| System bearer | `SololevelingModVariables.PlayerVariables.Player` |
| Level | `SololevelingModVariables.PlayerVariables.Level` |
| Effective strength, agility, perception, vitality, intelligence | `HunterStats` accessors, which include native temporary bonuses |
| Current mana | `HunterMana.current(Entity)`, backed by native `MP` |
| Maximum mana | `HunterMana.maximum(Entity)` |
| Learned skills | `HunterSkills.learned`, `hasLearned`, `learn`, `forget` |
| Equipped skill slots | `SkillSlotHelper.getSlot` / `setSlot`; native `Pslot1` through `Pslot16` |

The native `Mana` field is not the current spendable resource. Use `HunterMana`.
Missing capability state fails closed. Stat reads reject non-finite and negative
values. Skill grants are server-side, require an awakened hunter, and are
idempotent through `HunterSkills.learn`.

## Registration and casting

Register each ability on both logical sides during common setup:

```java
HunterAbilityRegistry.register(
    HunterAbility.instant(id, name, summary, detail, accent, cost, cooldownTicks, null),
    context -> execute(context)
);
```

`owningClass = null` in this original API example makes an ability classless.
Current ordinary class skills supply the actual native class ID instead. A
classless entry never authorizes a retired skill or an unearned job: executors
must enforce the current native class or authenticated job and claim. Registry
keys use unique display names, not just resource
IDs; avoid names already used by native skills.

`AbilityExecutor.AbilityContext` provides the server player, server level and
ability. The native registry verifies learned status, its own cooldown and a
base mana cost. It then runs the executor, spends mana and starts the cooldown.
The addon must not charge the same cost again.

Important observed behavior:

- The registry does not independently check awakening, death, spectator state or
  addon family. Executors must reject those cases before creating any effect.
- The executor runs before the final mana charge. Keep the context's default
  stage, target count and execution modifier when using the prechecked flat
  cost. Raising them can make the final cost exceed the amount checked before
  execution. This first module should not use that dynamic-cost path.
- `context.noEffect()` changes the charge to zero, but native cooldown still
  begins. An invalid or obstructed cast may therefore consume its cooldown.
- The registry returns a handled flag, not a success flag; `cast(...) == true`
  does not prove that an effect occurred.
- `HunterSkillCastEvent` is only posted for skills the registry did not handle.
  It is not a cancellation hook for registered abilities.
- Native `HunterSkills.forget` removes the learned entry without clearing slots.
  The addon bridge additionally clears matching equipped slots and selection
  when removing a skill. Native learned checks and addon family checks remain
  active to protect against stale or externally modified slots.

Use native `AbilityCooldowns` when inspecting cooldowns. Do not create a second
cooldown or mana user interface.

## Existing System skill interface

In SLS 1.2.2, `SkillListWindow` obtains available abilities from native
`SkillListHelper`, which reads `PlayerVariables.Plist`. `HunterSkills.learn`
updates and synchronizes that list. SLS's equip message selects a native skill
slot; normal SLR skill controls then reach `HunterAbilityRegistry.cast`.

This provides the integration path for names, descriptions, equipping and
casting without a separate skill tree, menu or keybinding. The rendered-client
workflow separately verifies synchronized skills, native keybindings and actual
world frames; its outcome is independent of the dedicated GameTests.

SLS's `SystemHudManager.canUseSystem(LocalPlayer)` reads the native System bearer
flag through `SLRPlayerData.isPlayer`. Ordinary awakened hunters cannot open that
System interface before the native unlock. The addon keeps this access rule;
granting a power family does not grant System progression.

For the initial awakening, the bridge equips learned powers into free native
slots using the same public `SkillSlotHelper` and synchronization method as SLS.
Slots are numbered 1–16 across two pages of eight. Automatic equip preserves
occupied slots and never duplicates a power already equipped. The explicit
equip command can select a slot after validating the assigned family. No second
skill inventory is maintained.

The native `UseSkillMessage.pressAction` hotbar path does not require the System
flag. Action codes 10–17 select slots 1–8 on the current page; action 0 changes
pages. `SkillCycleButtonMessage.pressAction(player, 0, 0)` toggles native combat
mode. The addon uses the player's existing native controls and does not silently
switch modes. This allows an awakened hunter to use equipped powers before
System access, while the System interface remains available after its unlock.

SLS 1.2.2's icon resolver is a fixed switch. Unknown addon skills use its native
`icon_template.png` fallback. Registering an addon icon does not by itself make
SLS display that icon. The V9 exact-JAR inspection confirmed com.nexs.sls.slr.SLRSkillIcons.texture
(String): ResourceLocation in both native skill windows. An optional client-only
mixin now targets that descriptor and returns a bundled original texture only
for one of the seven exact contributed names on the pinned SLS release 1.2.2.
The actual internal metadata version is 1.2.0; the runtime bridge verifies
that version plus exact installed JAR size/SHA-256. Other names and missing
resources retain the original resolver. Actual resolver and equipped-window
render evidence passed in run 46579633237; full interactive skill-list navigation
remains pending.

The normal native hotbar casting path also requires native `combatmode`.
Selecting an Epic Fight mode does not prove that SLR's mode is enabled; the
combat bridge and client checks must verify this behavior.

## Targeting and damage

The bridge's `isValidTarget` delegates to native
`MageCombatHelper.isValidTarget(Entity, Entity)` after checking caster state.
The native helper protects the caster, team allies, SLR party members, owned
pets, shared shadow ownership, creative/spectator players and native PvP rules.

The bridge's `hurt` uses `MageCombatHelper.hurt`, retaining the native mage
damage type and caster attribution. It also rejects non-finite or nonpositive
damage. Effects should still check line of sight and their own range. Target
validity is not an NPC hostile-intent test, and the helper is not a complete
guild/faction diplomacy API.

The 0.4 adapter assigns saved families and independent hidden potential to native
HunterEntity actors. Inspected SLR NPC spell-manager paths use native cooldowns
without player-capability mana. NpcPowerProfiles follows that contract, keeps
native target/navigation and adds finite recovery decisions outside combat.
It does not invent an NPC mana pool or replace guild/faction diplomacy. Authorities
require a real native System player at level 100; NPCs remain excluded. Broader
society growth and expanded-rank integration remain separately tracked.

## Test boundaries

The test source set uses actual SLR registry, mana, class, slot and targeting
APIs against NeoForge's dedicated GameTest server with the pinned runtime mods.
Test-only players are real survival `ServerPlayer` objects with an in-memory
transport using NeoForge's supported mock channel negotiation, including SLR and Epic Fight payloads. The native capability provider explicitly
excludes `FakePlayer`, and Minecraft's convenience mock hardcodes creative mode,
which would incorrectly make mana tests free.

These tests check server behavior and the native list consumed by SLS. They do
not establish a rendered client UI, keyboard ergonomics, multiplayer network
handshake compatibility, camera quality, or custom skin rendering. Those need
the corresponding client acceptance checks.

The separate `clientTest` source set starts a real singleplayer client in an
isolated build directory. It uses synthetic `KeyMapping` transitions through the
native SLR hotbar input and local network connection, checks server-owned outcomes
and captures the framebuffer. Test-only native class setup is explicitly labeled;
the Authority gallery temporarily sets native System/level 100 on its disposable
actor and restores both before reconnect. This is not a survival awakening bypass
in the production addon. Its save/reconnect
check uses an actual world save. Passing this job does not certify physical
keyboard ergonomics, Epic Fight weapon-guard feel or custom body rendering.

The command diagnostics read native combat mode/page, costs and cooldowns. Their
preflight checks improve error messages without replacing the registry's final
validation, mana spending or cooldown ownership. `/hunterpowers help` directs
new players to the native evaluator and existing Controls categories.
