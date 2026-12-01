# Hunter powers — 0.3.0-alpha.1 source candidate

This is the first playable **player-power implementation**, not the complete
Hunters & Gates world overhaul. It uses Minecraft 1.21.1, NeoForge 21.1.259,
Java 21 and the exact SLR 1.3.3 already pinned in the pack.

The current source moves these same skills into the [JSON power platform](POWER_PLATFORM.md)
and replaces the item prototypes with licensed standalone Sans and Spirit Arsenal
models, jaw animation, charge/fire audio and bounded emissive effects. Skill ids,
native costs, cooldowns and saved progress are retained. [Asset provenance](../asset-library/)
travels with the addon. Source status and the active published pack pin are separate.

## What is implemented

An awakened player receives one saved family: Sans, Lightning, Spirit Arsenal,
or Kinetic. Default weights are 1 / 4 / 3 / 4. The initial selection uses player
identity and world seed; the chosen id is then serialized in a versioned NeoForge
attachment and copied on death. Saving, loading and reassessment do not reroll it.
An unknown saved id is preserved and fails closed instead of selecting a new one.

Native SLR continues to own class, rank, stats, System eligibility, mana, skills,
slots and cooldowns. This addon does not grant System status, levels or skill
points. The four families are additional ability packages alongside the native
class, not replacements for the six existing classes. More detailed
class-compatible awakening distributions are future balancing work.

| Family | Ability | Native cost band | Cooldown at 20 ticks/s | Initial behavior |
|---|---|---|---|---|
| Sans | Bone Barrage | Low | 3 s | Three aimed bone projectiles |
| Sans | Hunter Shortcut | Low | 5 s | Up to six blocks to loaded, supported, clear ground |
| Sans | Gaster Blaster | High | 12 s | One summoned skull, visible charge, one damaging beam |
| Lightning | Lightning Mantle | Medium | 16 s | Eight seconds of +15% movement speed and +20% attack damage |
| Lightning | Hunter Arc Lightning | Medium | 5 s | An aimed strike and at most two weaker nearby jumps |
| Spirit Arsenal | Hunter Spirit Arsenal | Medium | 8 s | Three floating swords released in sequence, aimed at release |
| Kinetic | Kinetic Release | Low | 5 s | A forward shockwave spending stored guard energy |

Kinetic energy comes only from confirmed vanilla shield or supported Epic Fight
guard results. It stores 50% of blocked damage, caps at 40, and decays one point
per second. The adapter observes Epic Fight's completed blocked result and does
not replace guard, stamina costs, damage handling or animations. At most one guard
is credited per player per game tick to avoid counting an event twice.

Attacks use native SLR magic damage attribution and native target validation,
including party allies, owned pets, shadows, scoreboard teams and PvP rules.
Projectiles and beams stop at collision geometry. Bones and sword formations are
temporary entities; they do not edit city blocks. No cast should force generation
of an unloaded chunk. Beam wind-up and projectile lifetimes are finite.

Transient buffs, kinetic energy and cast-session tokens are cleared on logout,
dimension change and respawn. Old constructs cannot continue a cast after that
session ends, even if another player entity has the same UUID. Active constructs
are not written into world saves.

## Existing controls and UI

The contributed abilities are learned through `HunterSkills`, fill free native
skill slots once without overwriting existing choices, and appear in the existing
skill list. SLS 1.2.2 displays its generic addon icon for these names.
SLS's window itself requires the native System-player flag; awakening alone does
not grant that flag. Native skill controls also require native SLR combat mode.
Epic Fight battle mode and SLR combat mode are separate upstream states.
Before the System window is unlocked, native hunter slots still work. The
`equip` command below can rearrange an owned learned power in those same slots;
it grants no additional ability or System status.

Use the native Controls menu to inspect the bindings in the selected pack. No new
skill wheel, mastery tree or player-animation system is introduced by this addon.

## First-use setup

1. Complete the native **SLR Hunter Rank Evaluator** assessment. The extra family
   is assigned automatically within a second of the native awakening. The addon
   does not need or grant the later System unlock.
2. Run `/hunterpowers status`. It reports whether native awakening is complete,
   your extra family, native class/rank, System access, combat mode, skill page,
   learned abilities, slot numbers, mana costs and cooldowns.
3. In **Controls → Solo Leveling Keybinds**, check **Toggle Combat Mode** and
   **Skill Page 1 / 2**. Enable SLR's combat mode to use the native skill hotbar.
   Epic Fight's battle mode is a separate setting.
4. New abilities fill free native slots. If all slots were occupied, choose one
   explicitly with `/hunterpowers equip <1-16> <ability>`. Slots 1–8 are page one;
   slots 9–16 are page two. Existing choices are preserved during automatic equip.

Use `/hunterpowers` or `/hunterpowers help` for the same guidance in game. With
cheats enabled, `/locate structure sololeveling:evaluator` locates an evaluator
structure in the pinned SLR 1.3.3. Visit it and complete its assessment; the locate
command itself does not awaken the hunter.

The earlier message “Choose a valid family after completing native awakening”
combined two failures. This version distinguishes an unknown family from an
unawakened character and gives the next step. A full hotbar or an unrecognized
saved family is also reported explicitly without replacing progress.

Diagnostic controls for a disposable test world:

```text
/hunterpowers help
/hunterpowers status
/hunterpowers cast bone_barrage
/hunterpowers cast shortcut
/hunterpowers cast gaster_blaster
/hunterpowers equip 1 bone_barrage
/hunterpowers assign @s sans
/hunterpowers assign @s lightning
/hunterpowers assign @s spirit_arsenal
/hunterpowers assign @s kinetic
```

`assign` requires operator permission and an existing native awakening. It is a
test utility, not a survival reroll. It clears previous addon skills and combat
state while preserving native class/rank/System progress. `cast` still uses native
learned-skill, mana and cooldown validation and enforces the assigned family and
Epic Fight action locks. Failed target/destination checks spend no mana, but SLR's
contributed-skill API still applies that skill's cooldown.

The diagnostic `cast` command works without native combat mode; normal skill
keys require that mode. It explains missing awakening, wrong family, unlearned
skills, active combat actions, insufficient mana and cooldowns. Dispatching a
valid cast is not reported as a guaranteed hit: targets or destinations can still
be rejected by the actual skill.

## Build and test

From the repository root with Java 21 and Python 3.11+:

```text
python -m unittest discover -s tests -v
python tools/fetch_addon_dependencies.py --full-pack
cd addon
./gradlew --no-daemon -PfullPackRuntime=true build runGameTestServer
```

On Windows use `gradlew.bat` instead of `./gradlew`. The output is
`addon/build/libs/huntersgates-0.2.0-alpha.2.jar`. `runGameTestServer` uses a
disposable generated world under `addon/build/`; it never targets an existing
Minecraft installation. `python tools/collect_addon_results.py` from the repository
root gathers bounded, scrubbed evidence and reports native tests as `not_run` when
their report is absent.

The downloader verifies file sizes and SHA-256 hashes against the pack and addon
dependency locks. Third-party JARs stay in ignored runtime caches. Production JARs
exclude both those dependencies and the test-only mod. CI publishes the built
addon and test reports; generated worlds are not uploaded.

For a client development run, prepare the dependencies then run
`./gradlew -PfullPackRuntime=true runClient` in `addon/`. Use a fresh test world.
The managed Studio profile uses the separately published release described below;
development builds do not replace its installed addon.

The separate `./gradlew -PfullPackRuntime=true runClientSmoke` task creates only
`addon/build/client-test-world/`. It drives a real rendered singleplayer client
with synthetic native keybinding transitions and the normal client/server
connection. `python tools/verify_client_smoke.py` requires successful evidence
and actual framebuffer captures for the current source. On Linux CI this runs
under Xvfb and Mesa software OpenGL. The client-test mod is excluded from the
production JAR and normal client run.

## Managed Test Studio installation

This pack definition requires **Studio 0.5.1 or newer**, which is published. Choose
**Hunters & Gates → Get latest build → Launch test instance**. The details show
**Pack 0.2.0-alpha.1** and **Powers 0.2.0-alpha.1** after verified installation.

The lock includes the six baseline mods, Epic Fight 21.17.3.1, and our published
addon: eight installed JARs. The first-party pin uses the versioned
`huntersgates-v0.2.0-alpha.1` GitHub release. Studio verifies the file's size,
SHA-256, mod id and version, including on cache hits. The addon and Epic Fight
share the same update and rollback transaction. Worlds, launcher accounts,
personal controls and tutorial progress stay outside the managed file set.

Studio captures one `main` commit before fetching the pack definition. The
instance is under the approved shared test Prism instances folder: with the
configured `E:\Minecraft` folder, it is `E:\Minecraft\MTS-Hunters-and-Gates`.
The project cache and backups stay under
`<Studio data>/modpacks/hunters-and-gates/`. Studio migrates the older isolated
profile on explicit synchronization after Minecraft and Prism are closed.
The source checkout under `E:\GitHub` is separate. Use **Get latest build** to
repair a missing managed addon; manual JAR copies can create unmanaged conflicts.

The earlier isolated-profile delivery implementation passed 36 pack/release
tests and 202 Studio non-GUI regression tests. The shared Prism follow-up has
additional migration, rollback and GUI tests awaiting the Windows build. Its dedicated-server CI also boots the actual released JAR
alongside the pinned dependencies. [The release procedure](RELEASING.md) records
the application-version gate; passing source tests alone does not publish a
Windows executable or certify client graphics.

## Verification history and completion gate

The initial source passed a production build and the following automated checks
with the six locked baseline mods plus Epic Fight 21.17.3.1:

- 10 pack definition, update, backup and rollback tests.
- 16 JUnit tests for saved assignment rules and bounded kinetic energy.
- 23 Minecraft GameTests for native learning, both skill pages, command
  authorization, mana, cooldowns, family persistence through save/load and death,
  protected targets, projectile/beam collision, thin-wall targeting, supported
  teleport destinations and cast cleanup.

All completed with zero failures or skipped tests. The production JAR contains
the addon only, with no test mod or bundled third-party mod classes. CI produces
fresh reports for subsequent commits; `test-results/powers/result.json` explicitly
separates native test results from the untested client visuals.

The 0.2.0-alpha.2 source adds command/guard/chunk-boundary regressions and a
rendered-client job. Publication requires both the native build/tests and that
client job. The release is then pinned in the pack and its distributed JAR is
tested by the server compatibility workflow. Final counts and results belong to
the corresponding CI run; a source change alone does not mean a release is live.

Synthetic native keybinding checks and captured frames do not certify physical
Epic Fight guard input, subjective appearance, or a particular Windows graphics
driver. Those are separate client playtests.

## Visual and integration boundary

The first visual pass reuses Minecraft bone, sword and skeleton-skull item models,
plus particles and sounds. The blaster is a **prototype skull visual**, not a
finished Undertale Gaster Blaster model. No custom player-body animations were
created. Client appearance, effect readability, shaders, camera, the user's 8K
body and the full Epic Fight/WoM/parkour selection require a separate client run.

The initial development runtime contains the six locked baseline mods and the
exact Epic Fight 21.17.3.1 addon dependency. Weapons of Miracles, Epic ParCool and
the third-party SLR animation bridge are not silently installed by this change.
The bridge's 1.0.2 JAR declares more required mods than its description implies;
its integration needs an explicit tested dependency selection.

NPC casting/growth ceilings, expanded ranks, tournament suppression, polished
icons, ability upgrades and later power families remain on the roadmap. No test
here certifies those unimplemented systems.
