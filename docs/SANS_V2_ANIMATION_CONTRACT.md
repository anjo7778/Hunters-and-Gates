# Sans V2 animation contract

Contract version 1 · 3 December 2026 · gameplay branch `feature/sans-v2-gameplay`.
Animation worker branch: `feature/sans-v2-animations`.

Gameplay source starts at `e0115e0efe2bd53c6899655f4cf84148a2888292` (PR #196),
which includes main `86bfb6838065cc5703cf5fb989d1bc70b76e7c15` and merged playable
Sans PR #165. Preserve every native Agony, original JinGuBang and Moonless clip,
combo, Focus state, charge, stance, innate and recovery. No Colossus clips are
requested; the hostile Judgment trial boss and shared assets remain separate.

## IDs and authority

`sans_v2` is the proposed animation asset namespace, **not a registered runtime
namespace yet**. Suggested asset keys below are coordination names. Do not claim
that a Blender export is loaded until the gameplay adapter and native client
test verify the exact identifier. The current runtime registers cosmetic clips
with Epic Fight's `huntersgates` builder:

| Actual current identifier | Role | Duration |
|---|---|---:|
| `huntersgates:families/sans/caster/flick` | Bones / blaster release | 8 ticks |
| `huntersgates:families/sans/caster/raise` | Soul, field, armor and arsenal admission | 10 ticks |
| `huntersgates:families/sans/caster/slam` | Soul slam release | 8 ticks |

`SansCastGesture`, `SansEpicFightAnimations`, `SansCastMotions` and
`SansCastNetwork.Hint` are the current adapter boundary. An authoritative native
cast receipt precedes funded presentation. Clips must never cause damage, debit
mana, qualify a trial, spawn equipment or shorten a native action. A resource
or action rejection emits no new authoritative attack. Visual completion never
proves gameplay completion.

## Event vocabulary

All times are game ticks (20 ticks/second) relative to the **server-admitted
phase**, not wall time. Playback can interpolate locally. Frozen/paused client
frames must not advance server simulation. Events include owner UUID, source
native ability ID and source generation; older generations cannot revive a
cancelled effect. Event names below are the proposed `sans_v2` export contract.

| Event key | Tick / window | Attachment and layer | Loop and cancellation |
|---|---|---|---|
| `cast_start` | 0 | Dominant shoulder/arm/hand, additive upper body | Once; cancel before release on native denial |
| `charge` | 1 to authored charge boundary | Dominant palm, skull mouth or ground marker | Optional phase loop; no early release |
| `manifestation` | Arsenal 8–19; physical constructs use their own build ticks | Ground socket to dominant tool socket | Once; remove cosmetic duplicate at actual handoff |
| `release` | At actual admitted shot/cast release | Palm / skull mouth; recoil only | Once; cannot replay a paid shot |
| `sustain` | After charge, while current paid source remains live | Additive hand/eye or world territory root | Loop; stop on source cleanup or failed upkeep |
| `impact` | Actual observed hit only | Server-reported target/terrain position | Once per observed exposure; cosmetic only |
| `recovery` | After release to gesture end | Dominant arm blends to current native pose | Once; never overwrites melee recovery |
| `cancel` | Immediate invalidation | All layers owned by this source generation | Blend out ≤2 ticks; discard source-only FX |
| `dismiss` | Actual safe dismissal | Weapon tool socket / source root | 0–6 cosmetic ticks; custody restoration is immediate/native |
| `stance_transition` | Native admitted form/stance boundary | Tool socket and additive upper body | Once; no imported melee root motion |
| `eye_activation` | Admitted eye setting/state change | Eye socket, head-local | 2-tick fade; pulse only while current state permits |

## Ability phase timing

| Power | Gameplay timing to respect | Proposed export family |
|---|---|---|
| Bone Manipulation | Existing per-technique `charge_ticks`, then native finite projectile/formation lifetime | `sans_v2:bone/*` |
| Bone Construction | Platform 10 build +240 life; Cage 20+120; Fortress 24+240 | `sans_v2:construction/*` |
| Osteoforge | Approximately 22 ticks: arm 0–5, ground 5–8, emerge 8–15, hand approach 15–19, catch/handoff 19–22 | `sans_v2:osteoforge/*` |
| Gaster Blaster Manipulation | Immutable per-shot variant charge and authored firing window; ordinary aim locks 4 ticks before firing | `sans_v2:blaster/*` |
| Blue Soul Manipulation | Marionette finite link 120 ticks; ≥15 ticks of target freedom between resisted impulses | `sans_v2:soul/*` |
| Shortcut | Native validated relocation; no moving the authoritative player through a cosmetic clip | `sans_v2:shortcut/*` |
| Soul Restoration | Instant profile or original 24-tick reconstruction channel; interruption wins | `sans_v2:restoration/*` |
| Last Corridor | 20-tick charge, then 400-tick territory; upkeep every20 ticks; normal melee remains possible | `sans_v2:last_corridor/*` |
| Final Judgment | 16-tick commitment; warned bones at20–120, ring at140, finish at200; source ends by240 | `sans_v2:final_judgment/*` |
| Gaster Armageddon | Opening gesture; waves at30–205 every25 ticks; paid coordination through240; finite cleanup | `sans_v2:armageddon/*` |

The arsenal arm elevation should peak near90° from neutral without moving the
player root or replacing original native attacks. Ground emergence must originate
from observed loaded ground; airborne/no-ground presentation must not invent a
solid landing or an equipped weapon before native custody commits.

## Rigs and sockets

Support Minecraft classic and slim player models, both dominant hands, and Epic
Fight BIPED/HumanoidArmature. Current legacy gestures explicitly use right-arm
joints `Shoulder_R`, `Arm_R`, `Hand_R` plus their Elbow/Tool masks; left-hand
mirroring is a required V2 worker deliverable and is **not verified by those
legacy clips**. Export joint names and bind-pose transforms for both rigs.

Socket names for exchange: `palm_r`, `palm_l`, `tool_r`, `tool_l`, `eye_l`,
`eye_r`, `ground_root`, `blaster_mouth`, `territory_root`. Document each socket's
coordinate system, units and forward axis alongside the export. Match actual
native tool transforms at the catch frame; do not bake weapon length into player
scale. Root motion and pelvis/leg authority remain with Minecraft/Epic Fight/
ParCool. Unknown rigs fail to the existing supported presentation.

## Integration and acceptance

Magic clips use a composite/additive upper-body layer and the current arm mask.
Skip or blend out during legitimate melee, held skills, hurt, dodge, parry,
knockdown, ParCool commitment or custody recovery. Cosmetic cancellation does
not cancel a paid simulation source unless its actual gameplay rule says so.
Death, disconnect, world transfer, suppression and source revocation tear down
only their own generation. Native form switching remains escrow-owned.

Worker delivery must include exact source commit, resource hashes, rig/socket
metadata, tick durations, loop markers, all cancellation cases and recorded
client playback. Gameplay integration must add an explicit actual-ID mapping and
paid/native-action regression evidence before marking any proposed ID available.
Neither worker merges main, changes pack pins, publishes a release nor activates
Test Studio through this contract.
