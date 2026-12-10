# Sans — implementation status

Owner: `lead`. Stable family ID: `sans`.

Full-family acceptance: **pending**. Preserved registration, starter or component
evidence does not establish complete moveset, mastery, Transcendence, Authority,
fusion, balance or performance acceptance. Keep unverified content explicit.

## Player-summon retirement reconciliation

The municipal continuation ports the player-owned Gaster Colossus retirement
from Sans V2 PR 205, preserving stable IDs and the separate hostile Judgment
boss. New dependent progression uses paid personal combat. The
[source and qualification contract](../../../docs/modern-city-overhaul/MUNICIPAL_SANS_RETIREMENT_RECONCILIATION.md)
records the limited scope and the required refusal, progression and rendered
evidence. This is not acceptance of the complete Sans V2 overhaul.

## Historical development integration — 2026-12-02

Source `6b37c95728996733e5cfc771d4da6bed1aec2ff7` contains **43 registered Sans
abilities** (42 ordinary techniques plus Sans Authority), including the six
[additional techniques](../../../docs/SANS_TECHNIQUE_EXPANSION.md). The
[Colossus integration](../../../docs/SANS_COLOSSUS_COMBAT_CORE.md) combines the
earned three-slot roster with the owner management menu; those slots are
instances of the same Colossus ability. Five saved Eye of Judgment modes and
left/right selection are integrated; steady glow remains continuous over casts.

The full-pack Java 21 build and all source sets compiled. Verification passed
241 JVM tests, 499 full-pack native GameTests, 295 GameTests with Hunter Society
absent, and 239 Python tests. Native executable sources are unchanged from the
fully tested `e634d4c2` tree; the latest integration adds client-only Eye coverage.
Generated-content and 67 licensed-asset/notice checks passed. Registered menu
packet dispatch and scripted native earning of both additional Colossus slots
now pass. These fixtures do not establish a natural-world mastery playthrough.

The published `686157f` client run passed 3,650 checks and 444 screenshots across
296 abilities. The new six-frame menu and fifteen-frame Eye scenarios require
their own rendered run, tracked in
[development PR 69](https://github.com/anjo7778/Hunters-and-Gates/pull/69).
Earlier rendered receipts below apply only to their recorded source. Full-family
acceptance and release/installed-instance promotion remain pending.

## Osteoforge request and updated staff choice

The native registry/Vessel resolvers and ordered Judgment trial rules are now
integrated as groundwork. Equipment manifestation, native form-state custody,
trial encounters and job claims still require implementation.

The lead is investigating Osteoforge (Bone Arsenal) under
[`docs/SANS_OSTEOFORGE.md`](../../../docs/SANS_OSTEOFORGE.md). The requested forms
are native WoM Agony, preferred original Wukong JinGuBang with native WoM Staff
fallback, and native WoM Moonless with independent Recto/Verso. This feature is
not yet implemented or in-game accepted. Native equipped-item custody, safe
switching without charge/cooldown resets, and the actual 1.21.1 Wukong API port
remain required before registration/shipping. No original combat animation is
to be recreated. The new HD skull conversion is separate work and supplies no
proof of this equipped-weapon feature.

## Preserved checkpoint row

| Sans | Bone Barrage; Shortcut; Gaster Blaster; Blaster Wall; Twin Blasters; Quad Blasters; Crossfire; Blaster Barrage; Tracking Blasters; Blaster Shield; Counter Blaster; Orbital Blasters; Blaster Formation; Concentrated Judgment; Blaster Dome; Blaster Tunnel; Judgment Rain; Bone Spikes; Bone Wall; Bone Prison; Bone Wave; Bone Armor; Blue Bones; Bone Storm; Autonomous Bone Manipulation; Blue Soul; Soul Slam; Gravity Reversal; Soul Immobilization; Chain Shortcut; Emergency Shortcut; Instinctive Dodge; Karmic Retribution; Judgment Domain; Absolute Judgment | sans_authority — authority | Passed locally | Passed locally | Pending |

## Lane evidence

The lead retains Sans and its shared Authority/fusion integration work. The
preserved component work includes the 14 requested blaster formations, eight
bone techniques, nine soul/gravity/movement techniques and coordinated Absolute
Judgment, alongside the original native skills and licensed appearance.
The all-family Fire checkpoint `aab5133` includes its current native/rendered
coverage in hosted run 46658357920. The 1/4/8/16/24/32/64 formation measurements
are machine-specific component evidence, not crowded-battle or Complete
Authority acceptance. The 128-node target remains disabled pending its gates.

The published Society baseline is 0.5; this parallel source baseline is 0.6
development. Its release/runtime pins are lead-owned.

Record source SHA, commands, native outcomes, rendered artifact links, counters,
cleanup/save checks and remaining shared-interface requests here. Do not commit
runtime worlds, private logs, credentials or third-party mod JARs.

## Caster-animation candidate research

Pinned KayKit Adventurers source `672074b73ba276876a19e8816ecdc5241817ab47`
contains 76 actual Mage glTF clips. Its root and nested notices both explicitly
identify CC0. These four clips are inspected **candidates**, with no imported
production bytes or Minecraft cast-animation acceptance yet:

| Original clip | Source length | Proposed Sans use |
|---|---:|---|
| `Spellcast_Shoot` | 0.933 s | Bone Barrage or a blaster release gesture |
| `Spellcast_Raise` | 2.100 s | Bone Spikes/Wall or Blue Soul/Gravity Reversal |
| `Spellcast_Long` | 2.533 s | Blaster formation or Judgment Domain preparation |
| `Spellcasting` | 0.667 s | Candidate sustained-cast loop |

These assignments are proposals inferred from clip names and channels; they
are not a rendered motion-quality verdict. The existing Epic Fight runtime
also exposes wave/salute/call resources; those need comparison rather than
renaming an unrelated combat attack as a finished casting animation. Preserve
all historical donor permission exclusions.

These donor candidates remain unused. The user subsequently selected original
simple gestures instead of importing a casting pack. Existing FxUndertale construct
animations and licensed models remain untouched.

## Original caster gesture pilot

Three small original motions are authored in Java, without donor keyframes:
FLICK (8 ticks), RAISE (10 ticks) and SLAM (8 ticks). The native Epic Fight
path uses a client-only composite layer and an enabled right-arm mask; the
server animator and native commitments are untouched. The original native
hunter/vanilla player model receives a single-arm offset only when appropriate.
Source hints expire, cancel with their lease and do not stop a later foreign
animation. Automatic Shortcut/dodge/passive actions acquire no caster gesture.

The gesture component is verified. Source
`8a99f26be466469a971a1b008c3d837133213330` passed the complete actual-client
run: **3,258 checks / 404 captures**, followed by the unchanged independent
verifier for all 277 skills, firing beams, native NPCs, settings and reconnect.
The native follow-up source `beda457872f5172efd45f3ff0b3fde0ff287a98b`
passed all four source-set compilations, 200 JVM, 419 full native and 219
absent-Society tests. Those native cases prove one actual payment,
no-effect/foreign-family denial, expiry, cleanup, source generations, swing
preservation and managed hunter fatigue/AI/physics preservation.

The client probe arms short-phase screenshots before native input, samples the
actual native draw matrices or original humanoid renderer, and checks motion
across separate drawn frames. All three motions are observed through the native
Epic Fight player renderer, with unchanged standing root/thigh transforms. The
vanilla player raise and autonomous managed-hunter flick have separate current
frame evidence. The lead assistant inspected five close actual screenshots;
this does not assert user/human style approval. Exact image hashes and source
identities are in the [component receipt](../../../docs/verification/sans-casting-8a99f26/receipt.json).

The earlier close-capture attempt `c3ad162` missed a short-lived Fire projectile
frame before reaching Sans. Its failed result is retained. The later fixture
uses a longer real single-projectile flight path while preserving production
speed/lifetime and requiring the same actual draw evidence; the full gate passed.
No donor casting motion was imported. Full family completion, moving/slim-player
combinations, final balance and release/Test Studio promotion remain pending.


### Facing correction and HD asset research (2026-12-01)

The reported skull-forward/beam-behind mismatch is corrected in shared source
`483b50d332c5c783a08820ff9a7fdd62233dc16a`: use GeckoLib4.9.5's actually invoked
scale-aware rotation hook and the synchronized ray's yaw/pitch convention.
202JVM/all4source sets and the independent3361-check/414-capture full client
gate pass. Six real native no-target casts cover front/rear/left/right and two
pitched views; actual production pose-to-ray dots exceed0.9999. Non-blaster
native rendering and combat geometry are preserved. See the lead receipt
`docs/verification/sans-facing-483b50d.json` for exact source and limitations.

These are alignment proofs, not final art-quality frames: the artificialY85
fixture let the player fall and cropped some close photos. A compatible
0.5.0-alpha.3 hotfix is isolated for its own native/client acceptance and grounded
visual review. No installed instance, managed release pin or HD art is changed.

The new HD research records distinguish acquired geometry from previews:
KayKit Bone C is actually downloaded/parsed/rendered offline from its pinned
CC0 creator source, with the requested straight shaft and double-lobed ends;
white/nonmetal material and rounded-cap adaptation remain. Pend00's CC0 energy
beam source is downloaded/inspected but needs a bounded Minecraft adaptation.
Parkurp/Pagodnik attribution-licensed skulls are preview/API candidates behind
official authenticated archive access. Pipann's current FBX terms remain
unverified. None is falsely marked imported, superior in Minecraft or complete.

### Isolated HD visual acceptance and compatible update work

The combined isolated visual source `f34c67f30dd005a9348ebc557c3a8d06b0dd264e`
compiles all four source sets and passes 211 JVM, 450 full native and 248
absent-Society native tests, with 78 asset records/notices. It includes the
Pagodnik skull/jaw and source-preserving LODs, rounded KayKit bones and the
bounded pend00 beam adaptation. These assets are not yet integrated into this
branch's runtime or a released JAR.

The first full-detail skull source passed its full rendered client, but 32/64
full-detail skulls were too expensive. The later combined client correctly
failed a new test assertion that wrongly required exactly one hero mesh even
when every small formation fit the triangle budget; that failure is retained.
The corrected assertion keeps all admitted-node, real-draw and budget checks.

Actual classic-palette close previews then confirmed a separate quality issue:
the thin beam core was overwhelmed by the legacy BLASTER particle stream.
Cosmetic refinement is in progress: remove only redundant BLASTER particles and
strengthen the Sans core within the existing native hit allowance, preserving
other powers' beam rendering. Clear bone-cap/shaft frames, final rendered-client
verification and formation performance remain pending. An emitted mesh or passed
native cast is not final visual acceptance.

A compatible alpha.3-based visual adapter is being prepared independently from
the verified facing-hotfix source, with the old engine/entity/caps/save rules
preserved. Its first candidate uses a documented classic presentation default;
it does not import the newer saved appearance system or formation engine. Asset
verification, compilation, native/client/reload and native-cap performance tests
must pass before it is offered as a new visual update. The already delivered
alpha.4 facing test JAR is separate and contains none of this new art.

Osteoforge/native equipment, the conditional original Wukong port, true
Authority/fusion and full-family acceptance remain unfinished. No installed
instance, main branch or Test Studio/release pin is changed by these candidates.

## Sovereign implementation, 2026-12-06

The sovereign addition records actual hostile harm to the owner or native allies and discharges a bounded share through a finite Judgment field. Escaping or breaking visibility clears pending debt. The manifestation owns eight ordinary bone-guard nodes and native attributes. It does not unlock player-only Osteoforge, Colossus, six-chamber rewards or Authority.

New source IDs: `monarch_judgment_domain`, `monarch_judgment_manifestation`.

The full-pack Java and native fixture sources compile. Focused player and NPC effect matrices passed the new paid field and manifestation with explicitly synthetic completed-lineage prerequisites. The separate native Judgment case passed actual hostile harm to a native-recognized ally, debt loss on a brief exit between observed field pulses, a finite 24-unit base return budget, no refill after exhaustion, actual source expiry and original native profile persistence. Its assertions track the exact field's confirmed-hit discharges independently of unrelated native melee.

Current combined acceptance and its limits are recorded in [the Monarch implementation record](../../../docs/MONARCH_NPC_OVERHAUL.md); existing family features retain their prior evidence status. Synthetic Master/lineage prerequisites in effect fixtures are explicitly reported and are not a natural progression playthrough. Rendered and final-profile acceptance must use the current combined record, not these focused native results alone. No protected player trial or Authority prerequisite was relaxed.
