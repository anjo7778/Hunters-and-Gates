# Playing Sans

> **This development branch is Sans V2 and is not activated in Test Studio.** Use [the V2 controls and gameplay guide](SANS_V2_GAMEPLAY.md) for its ten powers, saved presets, earned evolution and migration. The V1 installation instructions, 69-entry catalogue and Colossus controls below are historical and do not describe V2 acceptance.

Sans uses the pack's native awakening, learned skills, mana, cooldowns and skill
slots. The expanded source contains 69 ability entries: the existing 47 entries
and 22 additions. This development branch adds the earned Authority/God route
for the four previously locked skills. The stage section below names their
requirements. Several other upgrades are selectable profiles or passive effects,
so they do not require additional hotbar slots.

The installed version is the one selected by `pack.lock.json`. A development
branch or this guide alone does not update an installed Minecraft profile.
Close Minecraft and Prism, open Test Studio 0.5.1 or newer, and choose
**Hunters & Gates → Get latest build**. Confirm **Pack 0.6.0-alpha.1** and
**Powers 0.6.0-alpha.1**, then launch the synchronized profile. The
[release and activation receipt](verification/sans-0.6.0-alpha.1.json) records
the exact published build and completed delivery checks.

## Start playing

After awakening as a Sans owner, use `/huntersans menu` to open the Sans control
panel. Its Loadout, Blasters, Automation, Colossus, Appearance and Progression
pages show server-observed
state and use the existing native controls. Loadout shows the actual next-cast
mana quote, cooldown, equipped slots and lock reason. The optional **Open Sans
Control Panel** keybinding starts unassigned in Minecraft Controls.

For a new world, you can choose the owner's first extra family before creation:
open **Hunters & Gates → Hunters & Gates Settings → Awakening odds**, set
**World owner's first awakening** to **Choose family**, select **Sans**, and
press **Use for this world**. Availability and unique ownership still apply;
this setting preserves an already assigned family and does not grant levels,
mastery or a native job.

1. Complete the native SLR Hunter Rank Evaluator assessment. The world assigns
   your extra family according to its availability and awakening rules; the
   assessment does not guarantee Sans. Confirm your family with
   `/hunterpowers status`.
2. Open **Controls → Solo Leveling Keybinds**. Bind **Toggle Combat Mode**, your
   skill buttons, and **Skill Page 1 / 2**. Epic Fight battle mode is separate.
3. Eligible abilities are learned automatically within 20 player ticks
   (normally one second), including after meeting a new unlock requirement.
   A newly learned ability fills the first empty native slot when one is
   available, without replacing an existing choice. In **Loadout**, select an
   ability, choose a slot and press **Equip**. Slots 1–8 are page 1; slots 9–16
   are page 2. The equivalent commands are:

   ```text
   /hunterpowers equip 1 bone_barrage
   /hunterpowers equip 2 shortcut
   /hunterpowers equip 3 gaster_blaster
   ```

4. Use those skill buttons in native combat mode. To try a learned ability by
   its stable ID, `/hunterpowers cast gaster_blaster` goes through the same
   native resource and cooldown checks.
5. Earn mastery and complete the required skill challenges. Use
   `/hunterjudgment status` to see branch certificates, trial prerequisites and
   the exact reason a higher qualification is unavailable.

The starter Bone Barrage, Hunter Shortcut and Gaster Blaster remain awakening
abilities. Existing learned abilities and their original gates are preserved.
Native skill slots do not require the separate System-window unlock. There is
no additional Learn button or skill-purchase command for these addon abilities.
For intentional world-owner testing, `/hunterpowers assign @s sans` changes
the family after awakening, subject to the world's availability and ownership
rules. It does not grant levels, mastery, certificates or a native job.

## Learning and ordinary mastery

Native level and Sans mastery are separate requirements. The panel shows your
current level and mastery; `/hunterjudgment status` also reports ordinary
mastery and the later branch certificates. Ordinary stages advance in order
through these [authored combat milestones](../addon/src/main/resources/data/huntersgates/powers/mastery_challenges.json):

| Stage earned | Required useful actions | Minimum distinct targets / encounters |
|---|---|---|
| Intermediate | 3 Bone Barrage hits | 2 / 1 |
| Advanced | 4 Hunter Shortcuts of at least two blocks while an eligible hostile is nearby | 3 / 2 |
| Expert | 6 Gaster Blaster hits while eligible hostiles threaten the encounter | 3 / 3 |
| Master | 8 Gaster Blaster hits, each following a useful outcome from a different owned Sans technique within four seconds | 4 / 4 |
| Ordinary Transcendent | 12 Blaster Wall hits from its coordinated formation | 5 / 5 |

Only confirmed useful outcomes count. Each milestone credits a given target
once per encounter, with minimum intervals of 4, 5, 7, 9 and 12 seconds
respectively between credited outcomes. The encounter record starts a new
encounter after more than 30 seconds without a useful family outcome. Misses,
temporary summons and repeated hits on the same target in one encounter do not
replace the distinct-target and encounter requirements. The later new
Transcendent qualification adds certificates and a trial to ordinary mastery.

## What is available at each stage

Ordinary progression adds Osteoforge, Bone Platform, Shortcut Anchor, Bone Cage,
Spatial Pursuit, Spatial Exchange, Phantom Step, Orange Bones, Soul Drain,
Soul Levitation, Soul Marionette, Bone Fortress, Soul Overdrive, Spatial Prison,
Dimensional Shortcut and Battle Trance. Each has its own learned-skill,
mastery and native-level requirements. Dimensional Shortcut additionally needs
an existing native **Shadow Monarch** job, its Shadow Exchange permission and
an already-discovered native anchor. Soul Warden does not grant this permission.

The new Transcendent qualification adds Causality Lock, Gaster Constellation
and the Legion profile. It requires the effective level-100 threshold,
ordinary Transcendent mastery, six branch certificates and the separate
Judgment Hall Transcendence trial. Selecting the Soul Warden job is not required
to keep ordinary Sans skills or earn this qualification.

**Absolute Dominion, Final Judgment and Infinite Corridor require claimed True
Authority. Gaster Armageddon requires the separately earned God quest and
Ascension completion.** This addon supplies the earned qualification route;
SLR's native job and displayed rank remain intact. After new Transcendence,
collect its Judgment Fragment, attune it with the actual finished Soul Warden
lineage, and complete `/hunterjudgment enter authority`. The Judgment blaster
variant, Condemn command and new Authority profile use that same gate.

Then use `/hunterjudgment god start`, earn its new combat objectives, and
`/hunterjudgment god claim` before `/hunterjudgment enter ascension`. See the
[full earned route, commands and recovery rules](SANS_AUTHORITY_RUNTIME.md).
The existing legacy `sans_authority` cast retains its original native System
and level-100 gate; owning it does not grant these separate qualifications.

Low world level caps can make preserved certificate prerequisites unreachable.
The trial status and world settings report the actual unmet prerequisite.
Already earned progress is preserved; the addon does not silently award a
certificate or change an existing skill's gate to bypass a low cap.

## Blaster variants and placement

These settings apply to future compatible casts. A deployed source keeps the
composition, price, charge time, width and damage allocation it was admitted
with.

| Command | Effect |
|---|---|
| `/huntersans blasters variant standard` | Select the original Standard variant. |
| `/huntersans blasters variant phantom` | Select Phantom after its earned qualification. |
| `/huntersans blasters variant titan` | Select Titan after its earned qualification. |
| `/huntersans blasters range extended` | Use earned extended targeting on compatible casts. |
| `/huntersans blasters range local` | Return future compatible casts to local targeting. |
| `/huntersans blasters position personal` | Place skulls around their original personal formation. |
| `/huntersans blasters position adaptive` | Let the bounded placement director choose valid positions. |
| `/huntersans blasters position manual` | Use a marked location when the cast can safely reach it. |
| `/huntersans blasters mark` | Mark the loaded point under your current view. |

Other placement choices are `blind_spot`, `surround`, `aerial`, `ambush` and
`predictive`. Every mouth position and ray still checks observed loaded terrain,
cover and its own range. A long range does not load distant terrain or permit
an invisible hit against a remote player.

To set a mixed composition, use
`/huntersans blasters mix <ability_id> <comma-separated variants>` with one
earned variant per node. `/huntersans blasters reset <ability_id>` clears that
future composition. Heavier variants change the native price and divide the
formation's finite damage budget; more skulls do not duplicate a full attack's
damage onto each skull.

## Sustained formation profiles

Select a profile, then cast its original learned ability from your normal slot.
Profile selection itself does not create a source or pay its native entry cost.
The original finite version remains the default.
These profile toggles and the **Release refinements** button are on the panel's
**Colossus** page; the **Colossus management** button opens the separate native
Colossus controls.

| Profile command | Original skill | Sustained behavior |
|---|---|---|
| `/huntersans refinement armor on` | `sans_bone_armor` | Paid armor upkeep and qualified damage mitigation. |
| `/huntersans refinement guardian on` | `sans_blaster_shield` | Paid defensive interceptions with their own cadence. |
| `/huntersans refinement orbit on` | `sans_orbital_blasters` | Eight skulls with commanded four-node volleys. |
| `/huntersans refinement bone_barrage on` | `sans_autonomous_bone_manipulation` | Paid volleys of eight real bone projectiles. |
| `/huntersans refinement legion on` | `sans_absolute_judgment` | Qualified coordinated Legion stance and paid volleys. |

Replace `on` with `off` to select the original finite version for future casts.
Use `/huntersans refinement <profile> release` to end that active source.
The panel's **Release refinements** button, or `/huntersans refinement release`,
ends your active sustained profiles together while respecting safe stance exits.
Orbit, Bone Barrage and Legion accept
`/huntersans refinement <profile> volley` while their paid source is active.

For Gaster Constellation, cast `sans_gaster_constellation`, then use
`/huntersans blasters volley` to command a paid three-skull shot at your observed
target. `/huntersans blasters dismiss` dismisses your Gaster formations.

## Automation and resource reserves

Independent offense and the new automatic reactions start disabled. Enable
only the behavior you want:

```text
/huntersans blasters offense on
/huntersans bones offense on
/huntersans reactions survival on
/huntersans reactions counter on
/huntersans reactions reversal on
/huntersans reactions spatial on
/huntersans reserve 20
```

Each switch also accepts `off`. Enabling a switch never grants a missing skill,
qualification, source, resource or cooldown. The shared reserve accepts 0–90
percent and defaults to 20 percent. Automatic Colossus spending respects both
this reserve and its separate local reserve, using the higher requirement.

## Osteoforge controls

Once `sans_osteoforge` is learned, cast it from Loadout or a native skill slot.
Under **Controls → Hunters & Gates: Osteoforge**, bind **Cycle Bone Arsenal
form** and **Dismiss Bone Arsenal**; both start unassigned. Cycle moves through
the actual native Agony, Staff and Moonless forms when the current native
action allows a safe switch. The Sans package includes the original JinGuBang
staff port at its exact reviewed version. The staff provider is selected once
for a paid manifestation and displayed by the controls. A missing or unreviewed
provider uses the original Weapons of Miracles Staff fallback.

For JinGuBang, enter Epic Fight battle mode and use its ordinary basic attack,
weapon innate and dodge controls. The original staff bindings are listed under
**Controls → Epic Fight: Wukong Moveset**:

| Native staff action | Default binding |
|---|---|
| Smash stance | Z |
| Pillar stance | X |
| Thrust stance | C |
| Great Sage stance | G |
| Staff spin | V |

The pinned Solo Leveling defaults also use **Z** for **Skill Page 1 / 2**,
**X** for **Quick Skill: Melee**, **C** for **Quick Skill: Ruler's Authority**,
and **V** for **Quick Skill: Dash**. Rebind the overlapping staff keys or those
Solo Leveling actions in Minecraft Controls before using both combat systems.
Stance changes happen after key release at a safe native action boundary. Focus, innate progress, original
stance state and the temporary staff dodge belong to their native systems;
cycling Bone Arsenal does not refill them. Dormant timers continue to elapse.
The staff-only component supplies no independent Wukong spells. Its separate
Smash transformation derivation retains the original Da Sheng armor prerequisite;
Great Sage stance selection does not grant that armor or bypass the derivation.

Dismiss safely to return your displaced equipment. If recovery is still owed
after the source has ended, make an inventory slot empty and use
`/hunterosteoforge recover`. The recovery command does not summon a weapon.
Leaving Staff restores the preceding native dodge, and dismissing the paid
source returns the displaced equipment through the same custody journal.

## Soul, movement and stance controls

| Action | Control |
|---|---|
| Return to your active nearby Shortcut Anchor | `/huntersans anchor return` |
| Capture a view basis for your paid Marionette link | `/huntersans marionette view` |
| Direct a Marionette impulse | `/huntersans marionette push`, `pull`, `left`, `right`, `up` or `down` |
| Release Marionette | `/huntersans marionette release` |
| Release your active Soul channel | `/huntersans release` |
| Request your qualified Causality recall | `/huntersans recall` |
| Request manual Reflex | `/huntersans reflex` |
| Request qualified, enabled Soul Reversal | `/huntersans reversal` |
| End a paid combat stance at a safe action boundary | `/huntersans stance off` |
| List or choose a discovered native travel anchor | `/huntersans waypoint list` or `/huntersans waypoint select <1-7>` |

Optional Reflex, Reversal and Soul-control keybindings are listed in Minecraft
Controls. They start unassigned. Bind the Soul control modifier, six directions
and Release if you want direct Marionette input. Holding the modifier captures
your view and directs the link; the server still enforces response windows,
resistance, collision, mana and the finite displacement budget.

Movement techniques respect native combat actions, ParCool full-body movement,
teleport restrictions and tournament rules. Soul Drain can be interrupted, and
Soul control retains resistance and diminishing returns. These are gameplay
restrictions rather than missing hotbar bindings.

## When a cast is refused

Check `/hunterpowers status` for ownership, learned state, native mana,
cooldowns and equipped slots. Check `/hunterjudgment status` for qualifications
and certificates. For targeted abilities, use a current observed hostile in
loaded terrain and leave room for the skull, weapon, enclosure or destination.
For paid channels, release an incompatible active stance or wait until the
native action finishes. A failed admission does not create a free effect.

The design identity record is [Sans ability mapping](SANS_ABILITY_MAPPING.md).
Current detailed guides cover [progression, Judgment Hall and native travel](SANS_PROGRESSION_RUNTIME.md)
and [sustained profiles](SANS_SUSTAINED_REFINEMENTS.md). The older Osteoforge and
Judgment foundation documents are historical implementation checkpoints, not
the current player entry flow.

## Release screenshots

These original captures accompany the release's native client checks. The
[release receipt](verification/sans-0.6.0-alpha.1.json) records their exact
source and the corresponding gameplay and rendering results.

| Feature | Original captures |
|---|---|
| Bone Arsenal | [Spear](verification/sans-0.6.0-alpha.1/bone-spear.png), [Staff](verification/sans-0.6.0-alpha.1/bone-staff.png), [charged Staff](verification/sans-0.6.0-alpha.1/bone-staff-charged.png), [Eclipse](verification/sans-0.6.0-alpha.1/bone-eclipse.png) |
| Saved Eye appearance | [Eye after rejoining](verification/sans-0.6.0-alpha.1/eye-rejoined.png) |
| Distant Gaster Constellation | [Warning](verification/sans-0.6.0-alpha.1/remote-warning.png) and [firing](verification/sans-0.6.0-alpha.1/remote-firing.png) at the tested 180-block distance |
