# Public rising-Hunter trends

**Rising Hunters** compares disclosed achievement momentum. It appears alongside the existing public standings in Society **News → Standings** and the smartphone **Ranks** tab. It is a read-only view of original public history and current native identities, with no new progression or save owner.

## Metric and time basis

For current original Hunter Society cycle `C`, the comparison uses two equal windows:

| Window | Included source cycles |
| --- | --- |
| Previous | `C − 60` through `C − 31` |
| Recent | `C − 30` through `C − 1` |

The current cycle `C` is incomplete and excluded. These are **native Society source cycles**. They are independent of Living Time calendar dates, country offsets, and calendar years.

Each qualifying archived individual raid clear, rescue, or discovery contributes one fact. Momentum is `recent count − previous count`; only positive increases enter Rising Hunters. An empty previous window produces an ordinary difference, with no invented percentage. Equal increases sort by current public name, then original identity, so repeated views and reloads remain stable. The phone shows the top three per national or international scope, alongside the existing categories.

For example, one earlier disclosed achievement and three recent disclosed achievements produce **+2**. This describes public recorded activity. It does not predict innate talent, hidden potential, combat power, future rank, or actual capability.

## Eligible evidence and privacy

The original `CivicHistoryFacts` publisher produces the accepted archive kinds: `HUNTER_RAID_CLEAR`, `HUNTER_RESCUE`, and `HUNTER_DISCOVERY`. The projection requires an archived event with committed origin, public visibility, one original native subject, and the original individual-fact shape.

News, reports, rumors, generated backstory, pending records, generic achievements, rank reassessments without a direction, recognition receipts, group outcomes, tournament subjects, and private events do not contribute. Source identities already deduplicate the original archive; repeated native identities do not multiply a count.

The subject must currently hold an active, disclosed public registration with a matching original native Hunter or player identity. Native Hunters that are injured, retired, dead, or requesting retirement are excluded. A connected player must be alive. Original identity-kind conflicts make the comparison unavailable; conflicting public disclosures are excluded instead of choosing an input order. Concealed, unregistered, suspended, retired, deceased, missing, or mismatched records never become public trend entries.

National filtering uses the subject's current public registration. It does not infer nationality from a historical event location. Current concealment removes the subject from the view without deleting or altering the original archive.

## Available, empty, and unavailable

The portal and phone carry comparison status separately from numeric rankings. A complete comparison with no positive increases is a valid empty result. It never creates a placeholder Hunter or score.

Comparison is unavailable when history is absent, quarantined, from different country records, too recent to cover both windows, or contains relevant unarchived facts in those windows. Current-cycle, out-of-window, private, unrelated, concealed-subject, and out-of-scope pending records do not affect the selected public comparison.

Any saved capture gap makes comparison unavailable. The existing gap diagnostic retains only its first cycle and a count; it cannot prove that some later interval is complete. The view neither clears that diagnostic nor assumes a missing count is zero.

Reading the projection does not initialize, import, drain, backfill, acknowledge, or generate history. It changes no native cycle, rank, talent, XP, wallet, or achievement counter. Source and native owners retain all authority.

## Transport and verification

The smartphone receives at most two bounded comparison-status records in addition to ordinary numeric rank entries. Its rank bound grows from 48 to 54 to fit nine categories in both scopes without discarding an original category. Following the existing protocol convention, the changed open payload advances from `phone_open_v17` to `phone_open_v18`; matching addon builds are required for that payload. Other phone payloads retain their existing identities and registration version.

Pure tests cover exact cycle boundaries, insufficient history, gaps, pending facts, current privacy and career status, original identity matching, duplicate identities, provenance exclusions, nationality, ordering, positive-only differences, source-cycle overflow boundaries, and bounded phone text/records.

`NativeSocietyRisingHunterGameTests` installs a private original Society fixture synchronously, publishes actual successful raids through the transformed native `HunterLifeSimulation.recordRaidProfiles` owner, observes the real pending archive, and explicitly commits it through the existing archive drain. Source cycles are controlled through the original native counter for those declared prerequisites; the fixture does not claim to have played sixty complete simulation cycles or sixty calendar days. It checks the actual Society portal and phone output, native phone wire decoding, original `DimensionDataStorage` save/reload, current concealment, and unchanged native fields during reading. Separate coverage preserves absent and quarantined history and exposes capture gaps.

The integrated local build passed all 19 focused unit cases, both native history/portal/disk cases, the complete phone projection round trip and the oversized comparison-status rejection case. The separate runtime without Hunter Society passed its selected read-only portal, full phone projection and policy cases. The expansion qualification run must still bind the combined implementation to its exact committed source. These tests do not claim rendered-client or multiple-process acceptance.
