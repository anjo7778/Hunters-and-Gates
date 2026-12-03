# Draft PR: Add earned Sans Authority and God progression

Head: `feature/sans-authority-god`

Base: `integration/sans-playable-completion`

## Why

Four authored Sans techniques remained permanently gated because the pinned
native runtime has no Sans fragment-attunement or God-qualification provider.
This change implements the user-approved earned route through real native
lineage, item custody, separate trials and a post-Authority God quest.

## Behavior

- A real Transcendence completion records one Judgment Fragment achievement.
  Earlier certified players can earn it through a fresh full challenge. The real
  item must be delivered, held and consumed for attunement.
- Authority uses three continuous encounters and a three-phase boss. Sanctuary
  rejects offense at the native admission boundaries and protects the guardians.
- The separate God quest requires new useful outcomes from all six branches in
  three encounters, all three paid native arsenal forms, and a native defense.
  Claiming it permits the independent timed Ascension trial.
- Claimed Authority unlocks Dominion, Final Judgment and Corridor. Earned God
  qualification plus claimed Ascension unlocks Armageddon and the second Corridor
  pair. Final Judgment retains one captured victim and one finite damage budget.
- Server menu readouts and the client Judgment/profile controls use the actual
  earned requirements. All four trials also expose reward-free practice entry.
- The existing world owner stores fragment custody, consumption and distinct
  earned claims. Schema migration preserves prior policy and ownership. Lost
  item recovery invalidates old copies; missing claims require a fresh real
  continuous trial. Corrupt journals are retained and quarantined.

Native rank, level, job, legacy `sans_authority`, learned ownership and ordinary
resource rules remain owned by their existing systems. This does not publish a
release, change the installed pack pin or include the separate Motion Lab work.
The Wukong/Osteoforge changes remain on the integration branch; this PR is stacked
on its published `ba834946d` commit.

## Validation

- 579 Java unit tests passed with zero failures, errors or skips.
- 22 focused native tests passed with the full mod pack loaded, including paid
  execution of all four roots, cleanup, resource checks and actual Hall mechanics.
- Production, native test and client test sources compile; development JAR builds.
- 13 asset provenance tests pass; 79 records and notices match the actual JAR;
  canonical source generation has no stale outputs.
- The exact scope, native XML and reproduction selector are in
  [the validation record](verification/sans-authority-god/README.md).

The full unfiltered native suite did not complete locally; hosted full-pack
acceptance remains required. There is no claim of a complete human progression
playthrough, natural God quest completion, or rendered cinematic acceptance.

## Review

Review the fragment source and earned quest thresholds as the initial balance
baseline, the native requirement checks, journal migration/recovery, continuous
trial rules and the qualification fixture boundaries. The player-facing route
and commands are in [SANS_AUTHORITY_RUNTIME.md](SANS_AUTHORITY_RUNTIME.md).

The user has explicitly approved publication of this branch and draft PR.
Review and hosted CI status belong to the published PR.
