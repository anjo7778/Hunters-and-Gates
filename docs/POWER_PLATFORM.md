# Data-driven power platform — combined 0.4 development

All 74 requested families now have authored starter kits and player-only Authority
definitions: 223 native skills (149 starters, 74 Authorities). The installed pack
still follows `pack.lock.json`; development definitions are promoted only after
verification. [Every family and its evidence](FAMILY_STATUS.md) is tracked separately.

The seven original native skill names, IDs, saved family IDs, slot integration and
cooldown keys remain stable. Saved families are never rerolled. The shared
[world policy](POWER_POLICY.md) now controls availability, typed worldwide
ownership, awakening odds and NPC mastery. All 74 implemented kits can be selected
explicitly when current availability, ownership and actor capability permit.
New default rules give zero random weight to families whose catalogue
`automatic_awakening` flag is false, retaining the original four-family default
pool with its availability restrictions. The owner can change those weights;
existing saved rules are preserved. The flag seeds defaults rather than disabling
an authored kit. Rarity changes acquisition frequency, never maximum strength.

The separate family lane's [verification report](VERIFICATION_0_4_0.md) and the
society baseline's [acceptance matrix](PHASE3_ACCEPTANCE.md) describe different
source checkpoints. Neither substitutes for rerunning the combined candidate.
`manifest.json` and `pack.lock.json` now pin the verified starter-kit pack to `0.4.0-alpha.1`.
A published addon tag does not by itself activate a new pack pin.

## Authoring

`data/huntersgates/powers/catalog.json` defines families, native text/cost/cooldown,
progression tier and ordered operations. `visuals.json` assigns each family its
palette, silhouette, licensed sprite and form. `tools/build_family_kits.py` is the
reviewable source for the new kits; it preserves the original seven definitions.
Definitions are immutable after startup: rebuild/restart both sides after edits.
Live datapack skill registration/reload and catalog negotiation are not implemented.

Schema 1 supports 256 families, 2,048 skills and eight operations per composition.
Unknown parameters/operators and unsafe numeric bounds fail startup. Range/radius
are at most 64 blocks, duration/lifetime 1,200 ticks, per-cast count/targets 16,
damage/capacity 1,024, healing eight per pulse and effect amplifiers four. Narrower
runtime limits apply to summons, movement, repairs and resource transfer. Text
metadata cannot execute commands, scripts, paths or arbitrary Java classes.

| Operation | Real behavior and visuals |
|---|---|
| PROJECTILE | Loaded-world sweep, native targets, finite life, bounded piercing and on-hit effects; Sans bone or family-shaped spell geometry/trails |
| BEAM | Native charged, wall-clipped one-hit ray; standalone Gaster model/audio for Sans, family charge/firing geometry and slash/crosscut presets otherwise |
| FORMATION | Native attributed weapon projectiles, bounded safe orbit/retraction, convergence at release; three CC0 Quaternius blades, treasury portal volley |
| CHAIN / AREA_ATTACK | Native protected targets, wall checks, finite jumps/targets, cone/knockback/status options; actual arcs and burst effects |
| TELEPORT / DASH | Loaded bounded movement, safe supported teleport destinations and collision checks; portals/trails. Dash stops at its configured distance |
| ANCHOR / PORTAL | Same-level return marker or temporary two-endpoint return gate; existing marker/gate state is finite and cleared on lifecycle changes |
| BUFF / TRANSFORMATION | Reversible native attributes, scale, slow falling/resistance and optional healing. Attached licensed Wings art, Saiyan aura/hair, native beast mantle and weapon form preserve the real player skeleton |
| DOMAIN / AURA | Timed bounded damage/control or allied healing/cleanse; family sigils/vortices and an original Shrine structure effect |
| SUMMON | Wolf, golem, skeleton, phantom, allay or puppet only; temporary native models, owner-attributed attacks, healing, following and cleanup |
| BARRIER | Per-hit mitigation while active, bounded guarded reflection, repeated-type adaptation, kinetic or native-player mana absorption; themed dome |
| AUTOMATIC_DEFENSE | Probability/dodge lease, hostile-projectile reversal or finite projectile-slowing Infinity. No general infinite invulnerability |
| CONTROL / DEBUFF | Root, lift, pull, magnetic gear, stasis, confusion, interruption, suppression, sensing, blink strike, drain and native potion effects; target tether/sigil |
| HEAL / REPAIR | Actual allied HP/negative-effect changes or bounded durability repair, with burst/sigil cues |
| DECOY | Finite attackable native-owner images with copied appearance; no saved clones or drops |
| COPY | Temporary reviewed starter capture and replay. Theft adds finite suppression. No permanent skill deletion, Authorities or recursive copying |
| COUNTER / REVIVE / PHASE | One real melee augmentation, one real lethal-hit rescue, or temporary collision lease with safe-position recovery. No game-mode or permanent flight changes |
| KINETIC_RELEASE | Actual confirmed shield/Epic Fight/brace mitigation stores bounded energy and discharges it once; player and NPC actors |

Native runtime sounds supplement the imported Gaster sounds. No Mojang sound or
texture files are copied into the distribution. [Asset provenance](../asset-library/)
records every imported/derived file and its notices. No donor power mod, equippable
donor item or donor Java class is required.

## Native ownership and evolution

SLR owns awakening, class, current rank/stats, player mana/cooldowns, learned skills
and UI. Its registry prechecks and spends the player cost once. Failed effects use
SLR's existing no-effect semantics. Successful earlier composition steps are not
rolled back if a later step has no target. Native party/team/pet/shadow/PvP and
damage-event protections remain authoritative. Epic Fight action locks and guard
observers remain; the addon does not replace weapon movesets or the player skeleton.

An Authority requires native System ownership and native level 100. Every family
has one. Learning/casting never grants the System or changes XP, class or rank.
This is the initial evolution milestone, not a claim that the full fictional
God-class move set or final encounter balance is complete.

## Native Society identity, resources and policy

Managed Hunter Society NPCs bind family, ability/global deadlines and earned
power mastery to the stable `SocietyHunterProfile.hunterId`, rather than a
replaceable presence UUID. Inline native growth owns the hidden human ceiling,
training/capacity unlocks and public reassessment. Valid legacy entity family and
cooldown data is captured before native removal and adopted once; malformed or
future state is preserved in quarantine. Initial legacy potential can supply the
first ceiling before earned extension growth, with native awakening as its floor.

The managed adapter uses native fatigue and shared action pacing. It preserves
canonical priority and native heal/taunt/defense/escape decisions, offers custom
powers for a selected offensive slot or a genuinely unused native window, and
retains native retreat/protection intent. Targeting applies native hostility,
visibility, guild-support/raid protection, loaded line of sight and the hunter's
own stats. Kinetic credits actual confirmed native block outcomes; its native
defense countdown advances without running the suppressed SLR action loop.

Catalogue implementation, actor support, world availability, ownership, earned
mastery and the effective NPC cap are independent gates. New managed Kinetic
acquisition additionally requires a verified native blocking class. Every
Authority remains player-only, even when NPC mastery is Unrestricted. E through
X are the only human NPC ceilings; power-mastery Transcendence does not grant the
player's System or beyond-X progression. The native adapter remains the single
managed-NPC resource/decision owner as the all-family operators are integrated.

See [NPC_GROWTH_FOUNDATION.md](NPC_GROWTH_FOUNDATION.md),
[NPC_COMBAT_INTEGRATION.md](NPC_COMBAT_INTEGRATION.md) and
[POWER_POLICY.md](POWER_POLICY.md) for migration, costs, selection and persistence.
The original four families have dedicated Society guard/beam/squad/workload
fixtures; the all-family matrix is separate coverage and must pass again with
these managed-NPC contracts on the merged source.

## Lifecycle, bounds and verification

At most 12 constructs per actor and 256 in the queried 128-block area are allowed,
including borrowed casts. Timed states share a four-entry per-actor budget;
runtime states are limited to 512 server-wide, operations to 256 actors and controls
to 256 targets. FX are limited to 128 in the queried area, with finite life up to
1,200 ticks. This is not a global cap across infinitely separated regions.
Summons are limited to four per summon; decoys to three per cast/six nearby per owner.

Logout, death/respawn, family changes, dimension changes, expiry and shutdown clear
transient state. Saved controlled AI restores its original flag on disk load;
temporary summons cannot return from saves. Phase retains and restores collision/
gravity, forbids attacking while phased and returns from solid/unsupported space.
Reflection recursion, repeated hit credit and over-budget movement are guarded.

JUnit and native GameTests are separate from the rendered client. The family
matrix requires all 223 player skills, all 149 NPC starters and all 74 Authority
denials. Additional safety tests cover real projectile reflection, binding/AI
recovery, wall-phase expiry, single-use resurrection, shared limits and autonomous
NPC casting. The rendered suite uses native SLR hotbar input, production renderer
callbacks and frame captures for every new skill, including beam firing stages.
Release packaging requires exact current-source matrix coverage; publishing also
requires the rendered job. Frame intervals and bounded allocation benchmarks are
diagnostic evidence, not a claim of 200 simultaneous families at steady-state FPS.

## Verification and parallel work

Run the unit suite, full native suite, a separate run without Hunter Society,
licensed-asset/package checks, and the combined rendered client on the same source
revision. The rendered job retains both the family gallery and real world-setting,
country, squad, loot, public-rank and save/rejoin probes. Its source/catalog hashes,
production renderer observations and screenshot hashes must match; previous-lane
counts do not certify a merged binary. Native performance logs keep the 48-loaded /
1,024-offscreen cohort separate from bounded gallery/frame measurements.

Shared gameplay work owns progression, acquisition policy, targeting/resources,
NPC integration and lifecycle contracts. Power-family work owns individual kits,
models and entity animation; resource-pack work owns reviewed art, glow, particle,
beam and colour presets. The authored 74 starters/Authorities are preserved.
Broader fictional move sets, family-specific Transcendent mechanics and fusion
remain distinct accepted work, as do the later planned Phase 3.1–3.15 careers,
relationships, organizations and services. The original society baseline has its
own acceptance scope; it does not mark the expanded roadmap complete.
