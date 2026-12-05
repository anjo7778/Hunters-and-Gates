# Native learned-skill comparison in Adaptive diagnostics

The fifth transformed diagnostic passed the original position-loader regression
and the solo fixture's strict whole-Instance disk reload. All three journeys
then failed because the raw native `Plist` changed only its leading period. No
XP difference was observed in those failures. This increment corrects the
fixture's skill comparison; it does not change any production reward guard or
native player state.

## The native representation is not a stable byte invariant

Pinned `SLR1.3.3.jar` has multiple original skill writers. Public
`HunterSkills.write` starts its builder with `.`. Public
`JobSkillManager.syncJobSkills`, called by its original player callback every
40 actual player ticks, uses `writeSkillList`, whose builder has no prefix.
Original class/Assassin/Mage migration serializers also write the leading
period. `HunterSkills.learned` is the native reader: it strips leading periods
from tokens, removes empty tokens and duplicates, and preserves learned-skill
order.

The fifth-run NBT proofs show unprefixed raw skills before consent, prefixed
raw skills at actual admission, and an unprefixed value at the later failing
observation. The same two learned abilities remain in the same order. The
isolated source audit confirms these competing original representations; it
does not claim a runtime stack trace identifying which particular prefixed
writer executed between those observations.

The previous one-time `JobSkillManager.syncJobSkills` setup did not establish a
persistent invariant and is removed. No replacement normalization, skill write,
synthetic native callback, or late baseline recapture is introduced.

## What is now asserted and retained

The original `HunterSkills.learned` result is copied into an NBT string list at
admission and every measured observation. Equality requires the entire ordered
list to remain unchanged, alongside the existing exact XP, level, skill points,
rewards, daily objectives, titles, campaign compatibility and family-mastery
snapshot. A newly learned skill still fails the comparison.

Each distinct actual raw encoding is retained in a separate native NBT proof,
bounded to 32 values per participant. Every row includes the original raw
admission text, observed raw text, native game time, phase, and both comparable
progression snapshots. The final result also retains the current raw text.
There is no fixture-owned parser or punctuation rewrite. The real ordinary PvP
kill control now checks the exact native `HunterSkills.hasLearned` query for
`Murderious Intent`, instead of a raw substring search; that later real skill
award remains required.

The same read-only comparison is applied as a separate delta to the frozen
optional-provider-absence fixture. Its original paid Bone Barrage, actual
projectile damage, zero practice mastery, later ordinary mastery/XP and real
return assertions are unchanged.

## Evidence and qualification

Original fifth-run evidence is retained in
`build-support/adaptive-fifth-failed-native-world-originals`, with the complete
verified world archive SHA-256
`b959595ac5978da7771e89489de3586137d3968a9437a400879bfca28069b80e`.
Selected original writers/readers are retained in
`build-support/adaptive-native-skill-semantics-increment`. This source increment
requires a new compile and actual transformed native run. It does not relabel
the fifth run as passing.
