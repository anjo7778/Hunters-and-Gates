# Combined runtime verification — December 4, 2026

Source: `eca39d43112073e99ad5d006430cd41ca9e20009` on
`planning/infinite-evolution-living-time`.

[Hosted run 47445002033](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47445002033)
retains the original reports, native files, process logs and client screenshots.
Its overall result is **failed**. The two passing jobs and the three verifier
failures have separate meanings; this run is not relabeled as a passing release.

| Job | Observed result |
| --- | --- |
| Combined checkpoint | Passed: 384 affected unit cases and 35 native cases, checked against the exact committed source |
| NPC Authority source | Passed: one original encounter, fragment discovery, pickup, custody and attunement journey; earned Authority remains `NONE` until separate later trials |
| Windows offline recovery | Compilation, 114 offline unit cases, and the disabled audit restart sequence passed. All five enabled gameplay JVM stages reached their intended outcomes; the final independent verifier rejected the second operation's owner roster |
| Linux offline recovery | Compilation and the disabled audit restart sequence passed. All five enabled gameplay JVM stages reached their intended outcomes; the same independent roster check failed |
| Integrated calendar client | The actual client completed 62 native checks, then the independent dependency-pin check failed. Three original framebuffers and the original completion/interruption/save/rejoin files were retained |

The runtime profile was `pack-no-cities-no-transport-society-no-tacz`, with the
existing hash-pinned Minecraft 1.21.1, NeoForge 21.1.259 and Java 21 dependencies.
This does not qualify the optional city or transport runtime profiles.

## Offline verifier correction

The ecology adapter freezes its full admitted journal, ecology-day anchor and
growth choice into its owner ID. The original ecology saved file persists across
operations, while each genuine stopped interval has a distinct adapter binding.
The verifier incorrectly compared the second operation's roster to the first
operation's roster.

The unmodified Windows receipts show `APPLIED` sequence 1 for recovery/reopen and
`APPLIED` sequence 2 for the later absence. Each committed 100 ticks, retained
three native owners and retired its own completed batch. Both terminal batches
exactly prove their own consumed journals. The second operation correctly has a
different ecology binding. The sole false condition in the rejected terminal
check was equality with the first operation's roster.

The corrected verifier independently reconstructs each original adapter binding
from its own complete admission and frozen policy. It requires that binding in
both prepared and terminal records, retains the native-file digest checks, and
also requires the reported sequence to match the original journal. Its new
rejection controls reject a reused earlier roster, changed admission, changed
growth/day policy, and missing, extra or renamed owners. The full gameplay
rejection suite now contains 27 passing cases.

## Client verifier correction

The actual runtime combines `pack.lock.json` with `external_runtime` and the
existing `addon/dependencies.lock.json`. The client verifier initially checked
only the first list. Curios API was correctly pinned in the addon lock and its
original bytes matched, but that valid pin was absent from the verifier's map.

The corrected verifier uses the existing dependency merge routine and the exact
runtime-profile filter. It requires the complete, unique provider roster and
every original hash; it adds no checksum exception and changes no pack pin.
Imported validation sources are included in the new source manifest.

The original chat renderer returns visible wrapped lines in reverse visual
order, including an indented continuation. The calendar's `no leap day` phrase
crossed that native line boundary. The verifier now normalizes whitespace only
after reconstructing those actual visible lines. Missing content, changed
numbers and reversed token order still fail. The client rejection suite now
contains 16 passing cases.

All three untouched framebuffers were visually inspected. They show the local
calendar before waiting, the completed 1200/1200-tick wait, and the retained
63/126000-tick interruption after rejoin. The saved files independently preserve
the selected 60/35/5/5-minute clock, original epoch, actual elapsed ticks and the
unchanged interrupted receipt. The native provider's existing HUD and story
messages remain visible in these screenshots.

## Scope of the follow-up checks

The next local integration also passed two annual-tournament native cases, three
medical-support native cases, and four public-trend/phone native cases. Focused
Gradle unit runs passed 32 tournament cases, 68 affected medical cases, and 19
public-trend/phone cases. These counts are from separate focused runs and are
not added together as a unique combined total.

The optional-provider check initially exposed two older Society-only fixtures
that were compiled in the absent-Society profile. The Authority acquisition
holder is now excluded with its native provider. The managed-supernatural
payment method moved unchanged into a `NativeSociety` holder, retaining the
common player tests in their existing holder. A fresh absent-Society process
then passed all three selected portal, phone and policy cases. These local
results supplement, and do not relabel, the failed hosted jobs above.

The corrected helper checks were evaluated against the retained original Windows
and client artifacts without editing receipt bytes, manifest hashes or failed
host reports. Those diagnostic checks passed. A new committed-source hosted run
is still required to qualify the corrected verifier and subsequent gameplay
changes together. The previous failed run remains retained as the record of
what was actually observed.
