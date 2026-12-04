# Sans V2: Unbound Judgment

Development branch `feature/sans-v2-gameplay`. This document supersedes the V1
catalogue/Colossus design for this branch. It does not certify release acceptance.
The published pack pin and installed Test Studio are unchanged.

## Source and integration

The worktree starts from PR #196 head `e0115e0efe2bd53c6899655f4cf84148a2888292`,
including accepted main `86bfb6838065cc5703cf5fb989d1bc70b76e7c15`. PR #165's
merged playable Sans implementation is already an ancestor. Authority attunement,
physical fragment custody, continuous trials, the separate God quest, Ascension,
training-evidence exclusion, native job ownership and original weapon custody are
preserved. PR #196 must remain in this branch's ancestry during later integration.

## Ten powers and native techniques

`/huntersans menu` presents exactly these ten power groups. `SansV2Powers` is the
closed mapping from retained stable IDs to groups. The technical catalogue keeps
legacy native registrations for saved learned ownership and source identities;
the native payment owner still executes the selected technique. Selecting a
parent never grants its advanced techniques.

| Power | Techniques / behavior |
|---|---|
| Bone Manipulation | Barrage, Lance, Spikes, Wave, Storm, Vortex, Blue Bones, autonomous bones, Cataclysm; Orange is an optional technique |
| Bone Construction | Physical Wall, Cage, Platform and Fortress; Prison remains restraint and Armor remains personal protection |
| Osteoforge | One original paid arsenal; native Agony, reviewed original JinGuBang and Moonless; Battle Trance refinement and earned Counter |
| Gaster Blaster Manipulation | Original ordinary formations, defensive techniques, Blastermination, Judgment Rain and Constellation; paid variants, placement and bounded quantities |
| Blue Soul Manipulation | Grip, impulses, slam, crush, immobilization, reversal, Dominion, levitation and Marionette; optional earned multi-target link |
| Shortcut | Directional/pursuit/evasive travel, anchor return, exchange, native-authorized dimensional route and finite linked Corridor passages |
| Soul Restoration | Instant native recovery and interruptible Reconstruction; shared native recovery cooldown |
| Last Corridor | New Transcendent personal territory; retained fields, stances and paid reaction/modifier profiles belong to this group |
| Final Judgment | Original Authority single-target sequence, weighted by actual owner-bound Karma, vulnerability and wounds within its finite paid package |
| Gaster Armageddon | God/Ascension-gated finite combined personal bone/blaster/gravity package; native melee and separately paid movement continue |

The native System archive also projects one selected technique per group. New
learning fills native slots with the group's selected technique rather than all
siblings. Existing retained V1 slot choices remain readable. Command-level
diagnostics can still address retained technique IDs.

## Combat controls

Bind any of the ten **Cast** actions under **Hunters & Gates: Sans V2**. All start
unassigned to preserve Epic Fight, original staff, SLR and ParCool bindings.
The next/previous technique actions operate on the last power requested with
those bindings. Selection also updates existing native slots belonging to that
power, so native skill-bar buttons keep working. Already admitted sources retain
their captured composition, costs, range and timing.

```text
/huntersans power bone_manipulation next
/huntersans power blue_soul_manipulation select sans_soul_grip
/huntersans power shortcut cast
/huntersans preset save 1
/huntersans preset load 1
```

There are four saved preset slots and four optional quick-load bindings. Presets
include selected techniques, variant/mixes, quantity, independent blaster matrix,
bone projectile profiles, sustained recovery intent, soul target count, placement mode, reserve and
independent bone/blaster offense permissions. Loading does not cast, pay, refund
or reset a clock. A stale advanced entitlement rejects the preset before mutation.
An unearned baseline stays locked. The actual manually marked placement point
remains the current observed marker; a preset cannot invent coordinates.

Blaster formation names: `single`, `twin`, `quad`, `wall`, `crossfire`, `circle`,
`orbital`, `tunnel`, `dome`, `aerial`, `surround`, `converging`. Ordinary offensive
sources now capture formation, firing and targeting independently. Firing modes
are `continuous`, `sweeping`, `rapid_fire`, `charged`, `delayed`, `converging`,
`pursuit`, `manual`; targeting is `manual`, `tracking`, `predictive`, `execution`.
Each selection requires its own learned, usable native technique. Execution
prioritizes observed wounded targets; it never grants an instant kill. Rapid
fire staggers releases four ticks apart. Charged and delayed modes lengthen the
native warning; charged pays a bounded premium for up to15%extra finite beam
damage. The existing variant price ceiling limits both its price and bonus.
Each actual victim has a bounded aggregate ledger for the source's original
damage windows, including every staggered skull. Increasing quantity cannot copy
that paid package into additional windows. Balance and all384 rendered
combinations remain acceptance work.

The offensive Dome uses the learned Formation damage/payment owner and also
requires learned Dome geometry. The original zero-damage defensive Dome keeps
its shield contract. Advanced extension controllers and sustained refinements
retain their separately reviewed fixed allocations and behavior.

```text
/huntersans blasters formation wall
/huntersans blasters quantity 17
/huntersans blasters firing sweeping
/huntersans blasters targeting predictive
/huntersans blasters position predictive
/huntersans blasters variant phantom
/huntersans blasters authored
```

Quantity accepts 1â€“24 and requires an owned authored formation that can support
that count. Zero restores authored quantities. A smaller selected quantity never
unlocks a larger formation, duplicates an exposure budget or changes an existing
deployment. Constellation, Armageddon, Final Judgment and sustained refinements
retain their own fixed reviewed allocations.

**Formation / firing** in Blasters displays actual server configuration and
cycles only choices currently admitted by the server's earned-option masks.
The original **Variants / placement** view remains available. The menu uses
the optional `sans_menu_state_v2` readout protocol; commands still own every
mutation and native casting still owns payment. Existing V1 menu clients do
not decode the new payload as the old packet.

Bone Manipulation's **Options** controls configure the original Barrage and
Lance projectile paths. Other bone fields keep their authored patterns and
their own technique selection. Quantity0 restores authored count;1â€“16 and
size0.5â€“2 are further limited by earned mastery. Arced needs Intermediate and
predictive needs Advanced; assisted targeting chooses an actually observed
hostile. Additional nodes divide the original total damage budget and pay a
positive size/quantity-weighted native price. The quote captures physical hit
width and rendered scale; later preference edits cannot resize an active volley.
Malformed saved profiles refuse casting before payment.

```text
/huntersans bones quantity 6
/huntersans bones size 1.4
/huntersans bones trajectory predictive
/huntersans bones targeting assisted
/huntersans bones authored
```

Recovery **Options** selects instant, sustained or advanced recovery. Preset
selection/save/load is available from Blasters and Refinements as well as the
four optional quick-load bindings. Configuration never purchases a cast.

Existing reserve and automation controls remain available on Automation. The
former Colossus page is now Refinements. Existing eye configuration and native
weapon form bindings remain available. Multi-target soul intent uses:

```text
/huntersans soul targets 1
/huntersans soul targets 4
```

Parallel soul links require separately learned Marionette and Soul Dominion plus
new Transcendence. They capture at most four currently observed targets and pay
an additional native 3% at admission tick and per active second, in addition to
the ordinary link upkeep. All targets share the original total displacement
budget. Each impulse independently checks resistance, freedom intervals,
collision and protection. The six existing directional inputs and Release work
on the captured group while normal native melee remains available.

## Colossus retirement and save migration

The version-2 `sans_v2_loadout` native attachment is serialized and copied on
death. Migration is idempotent and only clears exact retired native skill slots.
It retains learned skill names, legacy IDs, legitimate family evidence, mastery,
job ownership, Authority/God journals, cooldown state, resources and inventory.
An unknown future version is preserved and configuration edits fail closed.

`sans_gaster_colossus`, `sans_soul_drain` and `sans_causality_lock` remain readable
compatibility identities but cannot execute. Shared eligibility and pre-native
cast checks reject them, including old commands and skill slots. Their leases
therefore become invalid. Colossus sessions close before optional recovery;
player-owned Colossus bodies/anchors are refused on entity admission. The owner
management command is not registered and stale menu requests are ineligible.
No refund, item issuance or experience conversion is performed. Shared assets
and the hostile Judgment boss remain registered.

The former Blaster/Colossus branch certificate becomes a personal-combat goal:
six useful paid outcomes, three targets and three encounters, alongside the
unchanged formation certificate. A legitimately completed old certificate is
recognized; partial summon evidence is not reinterpreted as personal combat.
Transcendent Blasters now requires three formation outcomes on two targets,
six personal outcomes on three targets and20 seconds of recent personal combat.
Authority Coordination replaces its20 summon seconds with20 personal seconds.
Ascension Command requires six personal outcomes on three targets alongside its
three melee, three formation and wave/time objectives. Old Colossus witnesses
cannot satisfy those rooms. The real three-phase hostile boss remains.

## Territory, recovery and finishers

Last Corridor requires separately earned new Transcendence. It charges20 ticks,
then maintains a radius-12 territory for 400 ticks, paying 20% entry and 1% per
active second through the native owner. Each bone/blaster lane warns for 12 ticks;
each
captured pair shares one finite exposure allocation. Four targets are supported
at Transcendence, eight at claimed Authority. Its logical nodes reserve the
existing shared Sans formation capacity. Leaving, failed upkeep, suppression or
source invalidation ends it. Loaded terrain and target protections remain real.
Immune bosses retain control immunity while eligible damage still uses their
native defenses. Normal weapon combat and paid spatial actions are available.

Soul Restoration profiles share `huntersgates:sans_v2_recovery` in the existing
native cooldown store. A profile switch cannot erase recovery. Interrupted paid
Reconstruction does not refund resources or replace prior history.

Final Judgment captures one victim and snapshots a 55â€“100% effectiveness fraction
of its existing package. Only the same owner's actual successful Karmic pulses,
current soul-vulnerability stacks and actual target wounds contribute. The
sequence cannot assign target health or guarantee death. Armageddon's48 logical
nodes are eight waves of four skulls and two bone eruptions, with resisted
downward impulses and bounded Karmic effectiveness. Its existing total exposure
budget is divided across these manifestations. No creature participates.

## Growth beyond God

Hunter level/rank, family mastery, native job, Transcendence, Authority and God/
Ascension remain separate. After actual God/Ascension, start a fresh evolution
cycle, complete its six real-combat branch goals, all three paid arsenal forms
and native defense, then claim:

```text
/huntersans evolution
/huntersans evolution start
/huntersans evolution claim
```

Five successive earned cycles qualify Supreme, Primordial, Cosmic, Origin and
Boundless. Further cycles refine Boundless without a final native level grant.
The journal reuses the existing anti-farm, real-only, distinct-encounter quest
rules; earlier certificates and training outcomes do not complete a new cycle.
Each stage requires fresh evidence. No rewards, ranks or resources are minted.

Full finite native level values feed logarithmic refinement without the integer
milestone reader's truncation. The earned divine tier and later fresh refinement
cycles contribute separately. The runtime hooks are:

| Axis | Bounded runtime effect |
|---|---|
| Manifestation speed | Compatible skull charge shortens, retaining at least four warning ticks |
| Precision | Captured skull tracking can turn faster; manual aim remains manual |
| Effective range | Compatible ordinary and extended skull ranges grow within the1024-block loaded trace bound |
| Simultaneous control | Earned bone projectile quantity capacity grows toward16; it never grants another technique |
| Mana efficiency | Compatible native skull quotes become more efficient, with an integer positive payment |
| Cooldown recovery | The native cooldown write shortens toward a positive tick |
| Soul strength | Requested control grows before unchanged immunity, native resistance, freedom and rolling-control admission |
| Construct durability | The original physical bone panel's finite health grows |
| Parallel combat | A paid Marionette group's total displacement work grows from12 toward24 blocks; each impulse stays at most3 blocks and each target keeps resistance and freedom checks |
| Spatial manipulation | Pursuit chooses a more precise frontline stop within the same loaded collision and three-candidate distance search |
| Regeneration | Native passive recovery gains a bounded contribution within its existing total cap |
| Karmic effectiveness | Actual same-owner Karma can improve Final Judgment, Armageddon and Last Corridor effectiveness inside the same finite paid package |
| Adaptive targeting | A captured placement director weights corroborated observed velocity more strongly, retaining the same eight-candidate/four-tick work allowance |

Native invocation leases capture refinement once; editing preferences or native
level later does not resize an admitted attack or strengthen its source. Entity,
target, range and simulation ceilings stay separate from abstract growth.
Existing mastery, advanced profile entitlements and spatial permissions remain
independently earned. Numerical bounds on stored journals and loaded work are
safety budgets, not native level caps. No mathematical infinity or zero-tick/
zero-cost attack is admitted. Natural earned post-God journeys and the balance
of every higher-level technique/profile still require acceptance playthroughs.

## Acceptance status

See `docs/verification/sans-v2/STATUS.md` and `RESULTS.json` there for executed
checks, exact candidate hashes, runtime profiles and limits. V1 release receipts
do not certify V2. The complete locked Society/city/transport native run and the
Society-absent run passed. Actual death/respawn, disk logout/reconnect and a
separate-JVM normal restart have native receipts. Original Colossus-positive
fixtures have been replaced with strict retirement and personal-combat checks.

Natural earned evolution journeys, every high-level technique/profile, all
rendered matrix/variant/placement and hand/rig/camera combinations, arbitrary
crash-phase recovery, and crowded player battles remain acceptance work.
Existing cohort and maximum-road-planning hitches are disclosed. CI remains
strict and must pass against the integrated source. The animation worker's
exports are unavailable and have not been integrated. This branch stays a draft.
