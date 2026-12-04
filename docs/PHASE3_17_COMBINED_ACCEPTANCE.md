# Phase 3.17 consolidated acceptance candidate

## Source identity

This branch combines the exact reviewed development snapshots, not the
published distribution and not the newest unreviewed work in other lanes.

| Lane | Parent or included ancestor |
|---|---|
| Independent history #57 | e3343fe5ed1c53651ccd956b9591c9d193f870fa |
| History + smartphone #77 | 426374e63421224fb4220303db66f0bad9d0f452 |
| History + founding #78 | 5e19142cde161572571beea9d7d97a15fc27830a |
| History + city #81 | 5d95d321cff5afc3ba57678acf9310b911543d98 |
| City aid + emergency evacuation #83 | d92666d2263ec22f2225942d875027105bad4562 |

The three-parent consolidation commit is
`6ab170828a49cdc1c022ee6de992e14c51190b1f`, complete tree
`7bb0eb44c46a57bf9738e779d3d857506e1028ca`.
A full recursive leaf comparison against all parents and the common
history base found 1,229 files, 1,218 exact expected parent
blob/mode matches, eleven deliberate reconciliations and zero unexplained
differences. The city and rescue lane is the first parent; the phone and
founding candidates are additional parents. No original branch moved.

## Explicit reconciliations

Preserved both mod registrations, Society News/city services and founding
actions, public civic memorial lookup, phone/academy life state, and all
native Society mixins. The asset manifest now retains both the existing
smartphone provenance and the modern vehicle art (47 records).
The existing strict verification/notice allowlists and release tests include
both original art sources and their exact notices; no permission check was
removed. The original phone and history rendered steps, city journeys,
history-specific acceptance verifier, city smokes and native tests remain
present.

The overlapping SocietyServicesState/Storage definitions are unified under
save schema 3. This retains the original native owner and all existing
constructors, founding summit/tactical options, bounded native raid
debriefs, city life and transport. Schema 1 accepts the original required
modules and the founding lane's validated optional fields. Schema 2
accepts the original exact city/transport envelope. Schema 3 requires
city/transport and accepts the validated optional founding fields. Unknown
fields, incompatible schema combinations, malformed flags/debriefs and
missing modules are quarantined as an unchanged original tag before any
domain is exposed. No partial loading or inferred missing history.

Added a native saved-data fixture for unified schema 3, founding-schema-1
migration, city-schema-2 migration, bad flags, malformed debriefs, missing
domains, ambiguous and future fields. This fixture is authored, not
executed yet. It is not permission to downgrade a combined save to an old
candidate.

## Verified independent baselines

- [History #57 addon run 46959620633](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46959620633)
  passed build/unit/native/optional-dependency/city jobs and rendered client
  on PR checkout 6344ab37d68403dc358bfa4b27697f744aed1639.
  GitHub comparison to e3343fe reports zero changed files. The rendered
  log reports 2,502 checks and 313 screenshots. The dedicated
  verify_history_client.py step passed, including actual owner opt-in,
  scout commands, privacy, archive page/filter/navigation and world reopen.
- [Phone #77 addon run 46963184025](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46963184025)
  passed all addon jobs on PR checkout b6fd95102a19606315cf3793d97406858394e391.
  GitHub comparison to 426374e reports zero changed files. The rendered
  log reports 2,546 checks and 321 screenshots. The same focused verifier
  passed with the actual phone-to-archive frames before and after rejoin.
- Founding #78 and city #81 history-rules and pinned-distribution
  compatibility runs passed; their full addon jobs remain pending.
- City participation/rescue #83 final independent verification remains
  pending. New source-specific native health/repair/arrival fixtures have
  not been accepted. The upstream Phase 4 modern journeys and absent-Society
  failures are not resolved merely by this consolidation.

These results establish the original exact-tree baselines, not a green
build for the combined source. This branch includes no release/version bump.

## Final gates

Run every existing full addon, absent-Society, rendered client, city and
modern independent/actual journeys, history and asset validation job on
the consolidated exact head; inspect original retained evidence and fix
failures without weakening assertions. Confirm the real original-world
starting-era behavior, which remains experimental/guarded in the pinned
Phase 3.16 owner. Verify actual native city memorial, rescue and repair
play, not only the disposable inputs/position fixtures. Check newer
upstream work and reconcile it before final reviewed main merge.
Follow RELEASING.md for a new immutable release and managed-pack
activation; do not replace existing alpha.5 bytes. Neither main nor the
current Test Studio installation is changed.
