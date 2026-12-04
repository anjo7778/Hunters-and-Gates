# Sans: Osteoforge (Bone Arsenal)

> **Sans V2 development:** Osteoforge remains one power using the original paid custody, Agony, reviewed JinGuBang and Moonless systems from merged PR #165. V2 does not replace their melee clips. New magic presentation is coordinated in [the animation contract](SANS_V2_ANIMATION_CONTRACT.md); its proposed exports remain separate from verified runtime integration. See [V2 controls](SANS_V2_GAMEPLAY.md).

This document preserves the original source investigation and equipment
contract. Its foundation-stage status statements below are historical. Current
controls and provider behavior are in [Playing Sans](SANS_PLAYABLE_GUIDE.md#osteoforge-controls);
the exact native staff source, packaging and acceptance boundaries are in
[the JinGuBang port record](WUKONG_STAFF_PORT.md).
Owner: lead. This extends Sans in Hunters & Gates; it is not another power or
progression mod. Existing Sans abilities, native SLR progression/resources and
the six other development lanes remain intact.

## Requested native forms

| Form | Preferred original native system | Functional fallback |
| --- | --- | --- |
| Bone Spear | Installed Weapons of Miracles: Agony | None; do not approximate its attacks |
| Bone Staff | Wukong: JinGuBang, after a reliable permitted 1.21.1 port | Installed Weapons of Miracles: Staff |
| Bone Eclipse | Installed Weapons of Miracles: Moonless | None; preserve native Recto/Verso |

The 2026-12-01 user update supersedes the initial WoM-only Staff choice.
Retain full native combos, sprint/aerial/charged attacks, movement, recoveries,
innates, transitions, sounds, guard/parry and each weapon's original state.
Do not substitute the project's previous experimental combat animations.

## Integrated read-only foundation

The foundation from `755173ac` is included in integrated source `1c940f3d`.
[`OsteoforgeNativeForms`](../addon/src/main/java/com/huntersandgates/families/sans/OsteoforgeNativeForms.java)
resolves `wom:agony`, `wom:netherite_staff` and `wom:moonless`, rejecting missing
or air entries and explicitly identifying the WoM Staff fallback. Its
`completeNativeFallback()` reports **item registry availability only**, not
moveset, state-continuity or equipment readiness. The dependency GameTest checks
these identities and the native job reader; it does not equip or cycle weapons.
Reuse this foundation. Playable Osteoforge remains pending; see the
[foundation scope](SANS_NATIVE_PROGRESSION_FOUNDATION.md).

## Verified source and compatibility investigation

The addon runtime pins Epic Fight `21.17.3.1` for MC1.21.1 NeoForge (SHA256
`8b882554cf10086398340fbdc741819ee72a801a3adce516c7f4768326a39526`),
Weapons of Miracles `2.0.178` (SHA256
`0c36ba17bc812c65f5e37f9227d8b6a5185aac70b82a88d1bf52ee13103592cc`)
and GeckoLib `4.9.5`. The installed jars are inspected as runtime dependencies;
WoM meshes, combat animations and audio are not copied or relicensed.
WoM is pinned in `addon/dependencies.lock.json` and included by
`-PfullPackRuntime=true`; the minimal development runtime omits it.

The [original Wukong project](https://www.curseforge.com/minecraft/mc-mods/epic-fight-wukong-moveset/files/all)
currently lists Forge1.20.1/1.19.2/1.18.2, not NeoForge1.21.1. Its linked
`GaylordFockerCN/WuKong` repository returns404. Its project license is All Rights
Reserved; public download alone is not permission to republish a port.

The [authorized Compact continuation](https://www.curseforge.com/minecraft/mc-mods/epic-fight-wukong-moveset-compact-unofficial-port)
states the original developer authorized its port/modification/publication and
lists LGPLv2.1. Its linked public source is
[`genkiproject/WukongCompact`](https://github.com/genkiproject/WukongCompact/tree/8fabccd3e2753907cbb102a8c0d6e84aa150f65c),
exact inspected commit `8fabccd3e2753907cbb102a8c0d6e84aa150f65c`.
The root `LICENSE` is LGPL2.1; `LICENSE.txt`/`CREDITS.txt` also retain the Forge
MDK notices. `gradle.properties` declares LGPL. Keep the grant, original credits,
applicable source and change notices with any derivative; do not relicense
upstream code/art as original Hunters & Gates content. Asset-specific exceptions
and provenance must be checked before redistribution.

This source targets Java17, Forge47.4.10, Minecraft1.20.1, Epic Fight20.14.17
and GeckoLib4.8.3. It contains93 Java files /10,806 source lines,117 animation
JSON resources and34 OGG files. Those counts are inspected files, not a feature
parity or sound-permission claim. No donor build, jar or gameplay has been run.

Concrete port boundaries include Forge event/registry/capability/network APIs,
Java21 and Minecraft item components, GeckoLib package/render signatures, and
Epic Fight event/registry/skill changes. For example the pinned21 jar no longer
contains the old `api.forgeevent.WeaponCapabilityPresetRegistryEvent`,
`world.entity.eventlistener.PlayerEventListener`, `api.utils.PacketBufferCodec`
or `skill.BasicAttack` classes. The native21 WeaponCapability builder still has
style combos and innate providers, but this is not binary compatibility.
Wukong has ten required mixins, including animation internals; their exact21
targets and interactions with WoM require dedicated review and actual tests.

The original staff capability connects `wukong:wk_staff`, the `WK_STAFF`
category, native `STAFF_STYLE`, staff spin, stance-specific heavy innates and
the authored animation accessors. Item-description and item-identity checks
also appear in upstream rendering/gameplay. Assigning a generic staff category
alone does not establish the complete original JinGuBang behavior.

## Native equipment integration requirements

Build on the resolver with a tested adapter for each complete native weapon
system. Start the custody/state proof with owner-bound native stacks; a custom
item reusing a preset still needs separate parity evidence. Preserve native
runtime behavior and exact original state instead of copying an animation list.

Use a family-scoped staff-provider choice with an explicit availability reason.
JinGuBang becomes selectable only after its exact version passes dedicated
server, client, WoM and full mechanic parity gates. An absent/unverified port
must not silently display Wukong while running WoM Staff. The fallback must
remain a complete original native WoM Staff. Future staff providers must not
require rewriting the summon/equipment owner.

Summon costs/innate resource integration must use actual native commits. A cast
receipt or mana/cooldown snapshot is not an equipment funding capability.
No equipped item, old source replacement, refund or resource conversion may be
inferred from observation. The lead-owned native admission/equipment custody
boundary must establish a real paid source before equipping it. Do not reset,
refill or merge Wukong focus, Moonless Recto/Verso, innate gauge/cooldowns or
SLR resources during a free form switch.

There is no existing equipped-native-item adapter in Morphing/Projection:
those powers use leased world constructs and logical slots, never native hand
stacks. Reuse their reviewed owners where applicable without treating their
world meshes as an equipped-item capability or copying their active files.

### Pinned native switch and state blockers

The inspected WoM `2.0.178` / Epic Fight `21.17.3.1` bytecode establishes:

- `ServerPlayerPatch.updateHeldItem` calls
  `CapabilityItem.changeWeaponInnateSkill`, which replaces distinct innates with
  `SkillContainer.setSkill` and removes an absent weapon passive. This resets
  resource, stack, activation/duration and skill data. `CHANGE_INNATE_SKILL` is
  posted afterward: capture outgoing state before the reset and restore only
  after native initialization. An ItemStack swap alone loses state.
- Moonless selects its native TWO_HAND/OCHS styles from
  `WOMSkillDataKeys.VERSO` in `WEAPON_PASSIVE`, not the item. Its innate also uses
  `LUNAR_ECLIPSE_STACK`, `TIMER`, `ECHO`, `CRESCENT` and `REGISTERED_POSITION`.
  Native timer expiry clears the bonus stack; inactive form storage must not
  freeze or refill it.
- `SkillContainer.transferDataTo` omits `replaceCooldown`; its data-manager
  transfer is a shallow `putAll` without network synchronization. Moonless's
  `REGISTERED_POSITION` is mutable `Vec3f` and requires an independent copy.
  Restore state only to the same form/skill, with replacement cooldown and
  owner/observer synchronization handled explicitly.
- `updateHeldItem` cancels held skills. Before any mutation, refresh native
  entity state and check `EntityState.canSwitchHoldingItem()` plus active/held
  commitments. The existing `EpicFightGuardBridge.isActionLocked` does not check
  hand-switch permission and is insufficient on its own.
- Native Staff `CharybdisSkill` consumes Epic Fight stamina (default six) and refreshes
  its displayed resource to six. That display is not transferable earned
  charge or an SLR mana balance. Retain native behavior pending the reviewed
  resource adapter.

### Next adapter acceptance

1. Extend the full-pack dependency probe from item identity to the actual
   Agony/Staff/Moonless capabilities, original innates and Moonless passive.
   Keep JinGuBang unavailable until a pinned, permitted port passes its gates.
2. Exercise real native charging and Recto/Verso transitions, then cycle all
   forms through the actual change boundary. Verify same-form resource/stack,
   timer expiry and replacement cooldown, independent mutable state, and
   synchronized clients. Attempt switches during attacks, held skills and
   denied hand-switch windows; rejection must leave the native action and
   equipment unchanged.
3. Establish the native paid equipment issuer and single custody owner before
   exposing summon/cycle controls. Current `NativeCastCommits.Funding` is bound
   to `LeasedFamilyController`; neither a cast receipt nor a registry match grants
   equipment. Prove original-stack/component restoration and the custody and
   lifecycle cases in acceptance 6–7 below.

Native-stack adoption also needs an owner-scoped durability decision: Agony and
Moonless default to conventional durability. Moonless's renderer draws a separate
`WOMItems.MOONLESS_HANDLE`; bone cosmetics must retain that native hand/tool
relationship and disappearing behavior. These adapter checks do not replace
the summon, combat or rendered acceptance below.

## Summoning and transformations

The approximate22-tick summon sequence is: dominant arm rises0–5, ground
energy5–8, distinct bone rises8–15, travels toward the real hand15–19, catch
and native combat handoff19–22. Ground emergence must be visibly rendered from
supported loaded geometry. Use a deliberate airborne/no-ground fallback, not an
inventory-only spawn. Cover both dominant hands and normal/slim/native rigs.
Before the actual catch the presentation weapon cannot cause native attacks.

Free configurable keybind cycles Spear → Staff → Eclipse → Spear. Spear tip
retracts into the staff; staff contracts into a curved Eclipse blade; Eclipse
fragments extend into the spear. Fragment/glow/trail colors use the existing
Sans bone and energy customization. The keybind is independent of native staff
stance keys and Moonless Recto/Verso input. Only an original native safe switch
window may change capabilities/colliders/innate state; no attack-cancel exploit.

Create distinct smooth bone weapon geometry, proper native hand transforms and
white/cyan/crimson-black presets. Retain source attribution for permitted donor
components. The new HD Gaster Blaster is a separate model/conversion, not one
of these equipped weapons. Photon2 is a VFX library, distinct from the Photon
shader pack already used by isolated shader experiments. Its
[official API](https://low-drag-mc.github.io/LowDragMC-Doc/en/photon2/java-api/)
supports MC1.21.1 NeoForge with LDLib2; playback is client-only. Dependency pins,
dedicated-server isolation and bounded teardown remain unverified. No Photon2
dependency or installed instance has been changed.

## Required acceptance, all pending

1. Real native inputs exercise every form's complete basic, sprint, aerial,
   charged and innate attacks, sounds, transitions, attack movement and colliders.
2. JinGuBang additionally proves original focus gain/spend/decay, extension,
   spin/deflection, perfect dodge/counter, Resolute Strike and branching.
3. Moonless retains Recto/Verso and disappearing attacks across Osteoforge
   switches without resetting its native resource/cooldown/stance state.
4. Actual frames show floor emergence, flight to dominant hand, catch, each
   morph and dismissal; normal/slim, both dominant hands and airborne fallback.
5. Existing awakened progression supplies appropriate melee scaling; no
   conventional durability or continuous/ordinary-melee mana cost. Native
   innates retain behavior with reviewed native power-resource integration.
6. Server-authoritative single equipment custody rejects trading, tossing,
   container moves, copied/foreign/stale items, reentrant or unpaid replacement
   and switching during attack commitments. Preserve real pre-existing items.
7. Actual save/logout/rejoin, death, dimension change and revocation retire old
   transient sources exactly once and cannot resurrect or duplicate equipment.
   A codec-only roundtrip is not actual rejoin evidence.
8. Other Sans attacks/teleports/controls remain usable; palette/resource packs,
   multiplayer observers, dedicated server and finite effects stay compatible.
9. Compile, JVM/native regressions, full source-matched rendered acceptance,
   combat/performance and final Test Studio delivery pass before completion.

No checklist item is marked complete merely because a native API exists or a
prototype compiles. Port feasibility research, component proof and full feature
acceptance remain separate evidence.
