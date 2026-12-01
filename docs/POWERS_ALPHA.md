# Hunter powers — 0.2.0-alpha.1

This is the first playable **player-power implementation**, not the complete
Hunters & Gates world overhaul. It uses Minecraft 1.21.1, NeoForge 21.1.259,
Java 21 and the exact SLR 1.3.3 already pinned in the pack.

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

Diagnostic controls for a disposable test world:

```text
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

## Build and test

From the repository root with Java 21 and Python 3.11+:

```text
python -m unittest discover -s tests -v
python tools/fetch_addon_dependencies.py --full-pack
cd addon
./gradlew --no-daemon -PfullPackRuntime=true build runGameTestServer
```

On Windows use `gradlew.bat` instead of `./gradlew`. The output is
`addon/build/libs/huntersgates-0.2.0-alpha.1.jar`. `runGameTestServer` uses a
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

## Managed Test Studio installation

This pack definition requires **Studio 0.5.1 or newer**. Once that application
update is published and this pack definition is promoted to `main`, choose
**Hunters & Gates → Get latest build → Launch test instance**. The details show
**Pack 0.2.0-alpha.1** and **Powers 0.2.0-alpha.1** after verified installation.

The lock includes the six baseline mods, Epic Fight 21.17.3.1, and our published
addon: eight installed JARs. The first-party pin uses the immutable
`huntersgates-v0.2.0-alpha.1` GitHub release. Studio verifies the file's size,
SHA-256, mod id and version, including on cache hits. The addon and Epic Fight
share the same update and rollback transaction. Worlds, launcher accounts,
personal controls and tutorial progress stay outside the managed file set.

Studio captures one `main` commit before fetching the pack definition. Its
dedicated instance will be under the approved shared test Prism instances folder
(for example `E:\\Minecraft\\MTS-Hunters-and-Gates`). Pack backups and caches stay
under Studio data. An existing isolated instance is moved only after explicit
user approval; duplicate destinations and cross-drive moves are rejected.
The source checkout under `E:\GitHub` is separate. Use **Get latest build** to
repair a missing managed addon; manual JAR copies can create unmanaged conflicts.

The earlier isolated-profile delivery implementation passed 36 pack/release
tests and 202 Studio non-GUI regression tests. The shared Prism follow-up has
additional migration, rollback and GUI tests awaiting the Windows build. Its dedicated-server CI also boots the actual released JAR
alongside the pinned dependencies. [The release procedure](RELEASING.md) records
the application-version gate; passing source tests alone does not publish a
Windows executable or certify client graphics.

## Verification of the initial alpha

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

These checks do not certify keyboard-driven Epic Fight guard inputs, renderer
appearance or Windows Test Studio installation. Those require client acceptance
testing using the published application and managed pack.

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
