# Hunter powers — 0.4.0-alpha.1 starter-kit alpha

This is the historical family-system guide. The current source uses native
hunter classes and earned job advancements; see [Hunter classes](HUNTER_CLASSES.md).
Independent family assignment, draw weights and the old `assign` command below
are retired in that source. These historical instructions are not current class
setup or proof that the class conversion has been released.

The source implements development kits for all 74 requested families.
[Every kit, its current ability count and its evidence](FAMILY_STATUS.md) is listed
in the implementation table. [The engine contract](POWER_PLATFORM.md) documents
the actual scope, bounds and limitations. The installed profile follows the
verified `pack.lock.json` release pin, rather than an arbitrary development JAR.

Minecraft 1.21.1, NeoForge 21.1.259, Java 21 and pinned SLR 1.3.3 remain unchanged.
This is a power platform alpha; it does not implement the full living-world,
tournament, expanded society-growth or parkour roadmap.

## Awakening, progression and controls

1. Complete SLR's native Hunter Rank Evaluator assessment. An additional saved
   family is assigned automatically. Native class, rank and existing progress
   remain intact. Natural awakenings temporarily retain Sans, Lightning, Spirit Arsenal and
   Kinetic with their original weights; all 74 kits are available for explicit
   assignment/testing while shared availability settings are developed. Existing
   saved families never reroll. Rarity controls frequency, not maximum strength.
2. Run `/hunterpowers status` for your family, native class/rank, System access,
   combat mode, page, skills, native costs/cooldowns and slots.
3. In Controls → Solo Leveling Keybinds, inspect Toggle Combat Mode and Skill
   Page 1 / 2. Native SLR combat mode enables skill hotbar input. Epic Fight's
   battle mode is separate. The System window requires native System ownership;
   awakening does not grant it, and native slots work before that later unlock.
4. New skills fill free native slots without overwriting existing choices.
   `/hunterpowers equip <1-16> <ability_id>` rearranges owned learned skills.
   Slots 1–8 are page one and 9–16 page two. `/hunterpowers cast <ability_id>`
   still uses the native registry, costs and cooldowns. `/hunterpowers help`
   gives first-use guidance.

### Switching ability hotbar pages

The ability hotbar already has **two pages of eight slots**. In the pinned
SLR 1.3.3, **Skill Page 1 / 2** defaults to **Z**; use the current assignment
shown under Controls → Solo Leveling Keybinds if you have remapped it.
Enable native **Toggle Combat Mode** to use the skill bar. Number keys 1–8
cast the corresponding skill on the active page.

The page switch changes the ability bar and preserves the vanilla item slots.
Page one holds equipped slots 1–8; page two holds slots 9–16. For example,
`/hunterpowers equip 9 gaster_blaster` places a learned, owned Gaster Blaster
in the first visible slot of page two. `/hunterpowers status` shows the active
page and equipped skills. Both pages share the same native mana pool, and an
ability keeps its cooldown when changing pages or equipped slots.

Legacy true Authorities retain native System ownership plus native level 100
gates. Current policy has 16 Authority candidates; the other 58 historical
Authority IDs are Master signatures, as tracked in [family status](FAMILY_STATUS.md).
The addon never grants the System, levels, rank or a separate XP pool.
NPC hunters have saved independent hidden human potential at or below X and use
native cooldowns without a fabricated player-capability mana pool. Player-only
Authorities cannot be learned/cast by NPCs. Wider society growth and expanded
native-rank integration remain separate work.

With cheats enabled, `/hunterpowers assign @s fire` selects a family for an
already awakened hunter; it is an administration/test command, not a survival
awakening bypass. `/locate structure sololeveling:evaluator` finds the pinned
native evaluator. Neither command grants System eligibility.

## Original skills and saved compatibility

The original seven ids/names are retained: `bone_barrage`, `shortcut`,
`gaster_blaster`, `lightning_mantle`, `arc_lightning`, `spirit_arsenal`, and
`kinetic_release`. Existing learned skills, equipped choices and cooldown keys
remain compatible. Arsenal Guard and Impact Brace extend the original families.
The skill catalogue is data-driven; it is not a promise that each fictional
family already has every possible move or final encounter balance.

Sans uses extracted MIT FxUndertale model/texture/animation/audio assets without
the donor mod or equipment. Spirit Arsenal uses three CC0 Quaternius 3D blades.
New families use reviewed Kenney masks, original geometry, native runtime
particles/sounds, native temporary summon models, and MIT Wings art for attached
mantles. [Provenance and permissions](../asset-library/) travel with the addon.
The earlier item-model prototypes have been replaced.

Kinetic charge comes from confirmed vanilla/Epic Fight/Impact Brace reductions,
stores half of the reduced damage up to 40 and decays over time. It cannot charge
from an asserted guard intent. Native player and NPC actors share the bounded
store. Reflection, control, phasing and temporary summons have explicit cleanup;
defeated summons disappear without progression rewards. Native party, team, pet,
shadow and PvP protections remain authoritative.

Forms preserve the real player skeleton and native weapon movesets. Wings are
visual mantles with configured slow falling; powered flight is not claimed.
Copy/Theft borrow bounded starter techniques temporarily, not permanent native
progress or Authorities. Suppression applies to this platform's casting; it is
not a universal cancellation hook for every third-party mod.

## Development and verification

From the repository root, run `python tools/fetch_addon_dependencies.py --full-pack`
to fetch hash-pinned external dependencies into the ignored development cache.
From `addon/`, use Java 21 and:

```text
gradlew --no-daemon -PfullPackRuntime=true build runGameTestServer
gradlew --no-daemon -PfullPackRuntime=true runClientSmoke
```

`runClient` starts normal development gameplay. `runClientSmoke` creates the
disposable `addon/build/client-test-world/`; no launcher profile or personal world
is used. Production excludes both test mods and all third-party mod classes.

For a local regression diagnosis, `-PclientSmokeGallery` accepts exact,
comma-separated gallery ability IDs. Empty, unknown, duplicate and legacy
standalone selectors are rejected. For example, from `addon/`, this selects all
six Sans refinement roots plus Constellation's remote-view and management-menu
probes:

```sh
./gradlew --no-daemon -PfullPackRuntime=true \
  -PclientSmokeGallery=sans_bone_armor,sans_blaster_shield,sans_orbital_blasters,sans_autonomous_bone_manipulation,sans_absolute_judgment,sans_authority,sans_gaster_constellation \
  runClientSmoke
```

The selected scenarios retain their ordinary native creation/settings setup,
awakening, survival payment, qualification, real input, gameplay and framebuffer
assertions. Shield completes its original hostile-arrow interception and firing
frame before its separate Guardian profile is tested. Constellation includes
the real eight-chunk view setting, remote warning/firing frames at 110 and 180
blocks, and the 69-entry menu. This local mode skips unrelated gallery, movement,
performance, resource-pack and reconnect stages. It uses the baseline renderer
and the separate disposable `addon/build/client-gallery-test-world/` directory;
its `client-evidence/result.json` and PNGs are local diagnostic evidence.

A successful selection reports `status: focused_passed`,
`verification_scope: focused_gallery` and the exact `gallery_selection`.
`verify_client_smoke.py` rejects these receipts as full acceptance, including if
their status is changed to `passed`. Complete CI and release verification still
use the unfiltered `runClientSmoke` command and full verifier.

The native family matrix exercises every player skill, every NPC starter and
each NPC Authority denial. Safety checks cover actual damage, recovery, control,
save/AI cleanup, projectile reflection, phase expiry, summon rewards and native
NPC autonomy. The rendered suite casts through the actual native hotbar/network,
captures every skill and beam stage, verifies native summon models and walks
through a real wall during the temporary phase lease. It temporarily grants
native System/level 100 only to the disposable Authority fixture, then restores
them before an actual save/reconnect test. Known tutorial screens use their
session-only Later handlers; production tutorials remain intact.

`python tools/verify_client_smoke.py` rejects incomplete/stale/changed captures,
missing production renderers, no-effect casts and kit-definition hash mismatches.
Linux CI uses Xvfb/Mesa with Epic Fight and Weapons of Miracles loaded together.
Bounded allocation benchmarks and frame intervals are performance evidence;
they do not certify 200 simultaneous families at a particular frame rate.
Physical keyboard/guard feel, broad multiplayer combat, shaders and custom player
appearance remain separate acceptance work.

## Verified delivery

Use Minecraft Test Studio 0.5.1 or newer → Hunters & Gates → Get latest build →
Launch test instance. The pack details must match `manifest.json` and the exact
first-party release version/hash in `pack.lock.json`.

The managed pack has seven pinned third-party mods and this first-party addon.
Weapons of Miracles is additionally pinned for development compatibility tests;
it is not silently added to the installed pack. Epic ParCool and other bridges
remain separately reviewed additions.

Studio captures one `main` commit, validates all downloads, backs up changed
managed files and journals installation/rollback. Saves, accounts, personal
controls and loader-owned rewritten settings remain preserved. Source code,
runtime caches and managed Minecraft profiles have separate ownership. Existing
SAO and MineColonies instances are outside this project. See [release and recovery
instructions](RELEASING.md) for activation and rollback.
