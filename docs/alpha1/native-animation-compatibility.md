# Pinned native monster animation compatibility

The original source-6b rendered run exposed a separate asset defect in the
pinned `SLR1.3.3.jar`. It did not cause that run's food-input timeout. This
correction retains the original model, native animation names, controllers,
combat logic and selected dependency versions.

## Original defect and authored data

The original SLR archive has SHA-256
`06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb`.
The actual GeckoLib 4.9.5 archive has SHA-256
`a2d5340c5977a5fbfc74df12f6b43f9ed8f13960310b38863b87836775e3a6ca`.
The affected resources contain static transform channels whose only value is
`{"vector":["linear","linear","linear"]}`. These are invalid coordinate
expressions, not valid easing metadata. There are no numeric values or hidden
keyframes in those malformed channel objects.

| Native resource | Invalid static channels | Sequences lost in the original parser |
| --- | ---: | --- |
| `sololeveling:animations/beru_lucid.animation.json` | 65 | `attack`, `attack2`, `walking`, `hurt`, `death` |
| `sololeveling:animations/nocsy_skeleton_necromancer.animation.json` | 9 | `idle`, `projectile`, `teleport`, `death` |

`BeruBossModel` and `BeruShadowModel` select the first resource;
`SkeletonSummonerModel` selects the second. The original
`BakedAnimationsAdapter.deserialize` catches a failed native `bakeAnimation`
before inserting that named sequence. It retains valid sibling sequences but
does not turn the malformed values into linear interpolation.

The same pinned SLR archive contains `beru_final.animation.json`, with a valid
authored numeric channel at all 65 affected Beru paths. The five affected
animations have the same timing and bone sets; every unaffected channel in
those animations already agrees with that original donor after disregarding
explicit linear-easing metadata. The correction restores only those 65
channels. All 232 other Lucid channels remain unchanged, including the distinct
`flying`, `start_flying` and added `flyattack` sequences.

No reviewed original source supplies the missing nine necromancer transforms.
The original author repository's NeoForge revision
[`1bf93aebdad5af632ac3f6c3b8819bd57206bd11`](https://github.com/Efkrdnz/SLR-Minecraft-Mod/tree/1bf93aebdad5af632ac3f6c3b8819bd57206bd11)
contains byte-identical malformed resources; the necromancer file has no earlier
revision in that branch's history. The SLRDungeons necromancer uses a different
rig and is not a valid pose donor.

For these nine necromancer channels, the bounded fallback omits only the invalid
static channel. It supplies no invented numeric transform. GeckoLib's original
unset-channel, model-pose and controller-reset behavior remains in charge.
All 156 valid original channels, sequence names, timing, looping and event data
remain intact. This recovers the four whole sequences that were previously
discarded; it does **not** recover the author's unknown static offsets or certify
their intended final appearance.

## Exact input and profile boundary

The client-only mixin observes `FileLoader.getFileContents(ResourceLocation,
ResourceManager)` at its return. The original loader still chooses and opens
the resource. Its unchanged native Gson parser and baker consume the resulting
string after the narrowly qualified correction.

The correction requires the actual Alpha 1 profile, the exact resource ID and
the original UTF-8 SHA-256. Beru additionally reads its donor through the same
active native `ResourceManager` and requires the donor's exact hash. The donor
read is capped at its original 91,029 bytes plus one rejection byte. There is no
network lookup, added resource pack, copied third-party animation asset, cache
replacement or runtime animation-controller owner.

| Original resource | SHA-256 |
| --- | --- |
| Beru Lucid input | `9074f14303dc74dfd46deb1af1015fa395c8340b3e0649e713d88e31b65d0189` |
| Original Beru final donor | `7f434472cbd56985efb2fc6e083cdbe7a363e8b2785cb7a726c57bd5d4eb085f` |
| Necromancer input | `fb2b960ff10a59d8f713b7a24b084ac308f16763d225712a2ff710e6625b3396` |

Disabled profiles, other IDs, changed resource-pack inputs, already corrected
content and absent or changed donors are returned verbatim. Unrelated parser
errors are not caught or suppressed. The helper catches only an unavailable
donor's `IOException`, in which case it returns the original Beru input and
leaves normal native failure handling intact. No world or player state changes.

The archive identifies SoloCraft: Reawakening, author `efkrdnz`, and declares
`Apache-2.0` in its original `META-INF/neoforge.mods.toml`. This implementation
does not embed or redistribute the original animation files. It reads the
player's existing pinned resources and documents their author and provenance.

## Component verification and remaining acceptance

Six focused JVM tests use the actual pinned SLR archive rather than fabricated
positive animation data. They check all preserved authored channels and Lucid
flight, exactly nine permitted necromancer omissions, profile and resource-ID
refusals, changed/custom inputs, missing or changed donors, deterministic reloads
and propagation of unrelated programming errors.

The bounded standalone parser probe invokes the actual pinned native
`bakeAnimation` method for each original sequence: seven of twelve Beru
sequences and seven of eleven necromancer sequences succeed, with the original
nine failures retained. The complete native public Gson adapter accepts all
twelve Beru and all eleven necromancer sequences after the production helper.
No substitute parser or stub classes are used. Two earlier standalone attempts
to process the original errors through the complete adapter were blocked by
NeoForge platform initialization; those logs remain distinct failed diagnostic
attempts and are not native-client evidence.

| Corrected output | SHA-256 |
| --- | --- |
| Beru Lucid | `d3ccef329c3a9a58ed5e5fb144ae47b77da56015e8acb69db6dc7d2e824b0417` |
| Necromancer fallback | `d383a501a599f56f304e580170dbb8adfa582c90903ac5d4be55d7b23406b5b1` |

The real rendered component must independently observe the actual selected
resources, loader output and existing GeckoLib cache, including all 23 native
sequence names and preserved/recovered keyframe data. Compilation and the
standalone parser do not establish that the client mixin ran at initial load or
that the affected entities look correct in combat. Fresh exact-source rendered
qualification and ordinary human combat/visual review remain required. The
necromancer fallback must remain disclosed until genuine authored replacements
are available and qualified.

## Original client failure and empty-sequence observer correction

The 2026-12-10 client run of source
`70404a59fc91f58f7cf4b14d3981ac21798374e1` (workflow `48654587338`, renderer job
`149543829051`, run `cbce16a0-61ba-4830-9c72-a939a2259225`) failed at the required
animation cache observation before world creation. Its original receipt has
zero of twelve gameplay frames and zero of sixteen attestations. The original
artifact `16461485968` has SHA-256
`59d80a8806d930ed290102bdb36f4750b8747122adb9c83c1ed86481ae603116` and remains a
failure.

The actual client log records both production resource-hook corrections with
the exact source/output hashes above, 65 restored Beru channels and nine omitted
necromancer channels. It contains none of the nine original `linear` parse
errors. The observation then threw a `NullPointerException`: original Beru
`special_attack` and `scream` each contain only `{"loop":true}`, without a
`bones` object. These are valid empty native sequences; the production helper
already preserves them.

The observer correction skips only channel traversal when the original sequence
has no `bones` object. Both empty sequences remain in the complete original
twelve-name Beru inventory, actual native cache comparison and sequence metadata
checks. Direct inspection of the exact original resources still finds all 297
Beru channels (65 malformed, 232 preserved) and 165 necromancer channels (nine
malformed, 156 preserved). No frame, attestation, deadline, channel comparison or
reader requirement changes. The failed original run does not establish the
complete 23-sequence runtime cache proof; a fresh run of the corrected observer
is required.
