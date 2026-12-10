# Natural NPC locomotion

## Direction and supported candidate

Human NPCs should have natural idle, walk and run animations. Standard Minecraft
humanoid walking is not the intended final presentation. NPC intelligence and
visible animation are separate integrations: better decisions alone do not
change the model's gait.

This candidate attaches the pinned Epic Fight 21.17.3.1 BIPED armature and
weighted mesh to the exact SLR 1.3.3 `HunterEntity` and `SecretaryEntity` types.
It uses the installed native animation assets; it does not copy third-party
models or animation files into this addon.

| Actor | Candidate behavior |
|---|---|
| Managed Hunter Society Hunter | Native Epic Fight idle, walking and running, with the original synchronized skin, name and equipment. Existing Society navigation and combat remain authoritative. |
| Ordinary SLR Hunter | The same locomotion adapter, including the native clothing/face variants on the same animated mesh. |
| Association secretary | Native Epic Fight presentation while retaining the original stationary `NoAI` service role. The adapter does not make the secretary wander or fight. |
| Other canonical characters, bosses, shadows and summons | Their existing individual rigs and controllers; no admission based solely on a humanoid-looking model. |
| City civilians from a separate development lane | Await integration with their actual owning population and representation. Tagged villager bodies are not automatically remapped to a human skin. |
| Without Honor NPCs | Not part of this candidate's pinned runtime. No compatibility is claimed for an uninstalled dependency. |

The same native animation selector registers jump, fall, sneak, swim and float
assets, but successful walk/run acceptance must not be represented as visual
verification of every registered motion.

## Runtime ownership

`NativeNpcLocomotion` installs exact entity registrations only when Epic Fight
is available. `NativeHumanLocomotionPatch` extends `MobPatch` rather than
`HumanoidMobPatch`: the latter installs combat goals, changes weapon attributes
and can take over mounted movement. The adapter preserves the existing goal
objects, navigation, target policy, equipment, resources and native damage owner.

The animation choice reads the NPC's real movement, sprint and body state. It
does not move the NPC to fit an animation or grant a dodge, attack, invulnerability,
speed bonus or free skill. Existing optional Epic Fight global-stun behavior
remains with its native implementation. A distinct non-null presentation faction
does not make unrelated NPCs or monsters allies.

The original renderer remains authoritative during native swing/item-use actions,
hurt/death, riding, climbing and unsupported body/control states. This preserves
native action visuals; **this is not a completed NPC Epic Fight weapon-combo or
combat-animation conversion**. Foreign cosmetic composite animations are not
cleared or reset by the locomotion adapter.

## Appearance

The patched renderer calls the original native texture selection, including the
Hunter Society skin integration. Epic Fight's existing held-item and armor layers
follow the animated skeleton. SLR's anonymous face/clothing layers require a
specific adapter: each original layer's real texture and transformed visibility
predicate are reused on the same posed BIPED mesh. Reattaching those layers as
rigid vanilla models would produce clothing that separates from moving limbs.

This change does not install another NPC population, replace saved identities,
import the player's private skin, or promise compatibility with unreviewed
third-party layers.

## Acceptance

The `NativeNpcLocomotionGameTests` cover actual registered humans and armatures,
original goals/navigation and attributes, normal equipment and living-mount
callbacks, real navigation-driven walk/run/stop, excluded creature rigs, and
hostile Epic Fight mob target eligibility. They run in the complete native suite,
including its separate Hunter Society absence profile.

The isolated `runNpcLocomotionSmoke` client profile uses actual tracked bodies
in a disposable world. A disclosed fixture goal reserves the short walking route;
the original navigation and normal entity ticks perform the movement. The probe
requires server/client displacement, the correct native animation, changing leg
joint poses, completed weighted draws, retained skin/equipment and original
identity. It captures real game frames and observes completed native clothing
overlay draws. Secretary idle coverage retains its original disabled AI.

`tools/verify_npc_locomotion.py` checks exact-source evidence, actor identities,
motion/displacement, complete frames, preservation/cleanup and capture hashes.
The hosted `Rendered NPC locomotion` workflow runs alongside the complete native,
rendered client and city gates. Compiling, passing a server test, and observing a
correct rendered animation are separate milestones. Results must be tied to the
tested source in the review record before declaring acceptance complete.

This source change does not itself merge a pull request, publish a release or
activate a different Test Studio pack.
