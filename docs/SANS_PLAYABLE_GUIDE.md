# Playing Sans

Sans uses the pack's native awakening, learned skills, mana, cooldowns and skill
slots. The expanded source contains 69 ability entries: the existing 47 entries
and 22 additions. Several upgrades are selectable profiles or passive effects,
so they do not require additional hotbar slots.

The installed version is the one selected by `pack.lock.json`. A development
branch or this guide alone does not update an installed Minecraft profile.
After the release is activated, close Minecraft and Prism, open Test Studio
0.5.1 or newer, choose **Get latest build**, and launch the synchronized profile.

## Start playing

Use `/huntersans menu` to open the Sans control panel. Its Loadout, Blasters,
Automation, Colossus, Appearance and Progression pages show server-observed
state and use the existing native controls. Loadout shows the actual next-cast
mana quote, cooldown, equipped slots and lock reason. The optional **Open Sans
Control Panel** keybinding starts unassigned in Minecraft Controls.

1. Complete the native SLR Hunter Rank Evaluator assessment. Confirm that your
   character owns Sans with `/hunterpowers status`.
2. Open **Controls → Solo Leveling Keybinds**. Bind **Toggle Combat Mode**, your
   skill buttons, and **Skill Page 1 / 2**. Epic Fight battle mode is separate.
3. Equip learned abilities in the 16 native slots. For example:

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
World-owner test assignment is separate from ordinary progression and does not
grant levels, mastery, certificates or a native job.

## What is available at each stage

Ordinary progression adds Osteoforge, Bone Platform, Shortcut Anchor, Bone Cage,
Spatial Pursuit, Spatial Exchange, Phantom Step, Orange Bones, Soul Drain,
Soul Levitation, Soul Marionette, Bone Fortress, Soul Overdrive, Spatial Prison,
Dimensional Shortcut and Battle Trance. Each has its own learned-skill,
mastery and native-level requirements. Dimensional Shortcut additionally needs
the native travel permission and a discovered native anchor.

The new Transcendent qualification adds Causality Lock, Gaster Constellation
and the Legion profile. It requires ordinary Transcendent mastery, six branch
certificates and the separate Judgment Hall Transcendence trial. Selecting the
Soul Warden job is not required to keep ordinary Sans skills or earn this
qualification.

The pinned SLR runtime does not expose the verified native Authority/God
qualification hooks required by the new design. **Absolute Dominion, Final
Judgment, Infinite Corridor, Gaster Armageddon, the Judgment blaster variant,
Condemn and the new Authority profile therefore remain explicitly locked.**
The existing legacy `sans_authority` cast retains its original native gate;
owning it does not grant these separate qualifications.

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
The detailed weapon and trial guides are [Osteoforge](SANS_OSTEOFORGE.md) and
[Judgment Hall](SANS_JUDGMENT_HALL_RUNTIME.md).
