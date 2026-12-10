# Isolated HunterLife MCA ownership policy

These are explicit isolated candidates, not managed-pack overrides. Preserve the
original failed HunterLife trial, its ten failed cases and all historical policy
evidence. Preparation and archive presence do not establish gameplay acceptance.

Current qualification source `8e30328b2ccbe29530409148aaac80bf4f4e8ab0` passes
the complete native baseline and HunterLife targeted-policy gates: each has
1,029 root cases and the original five-case Wukong companion gate. Combined
native and all rendered qualification remain pending. The
[current status matrix](SLR_GAMEPLAY_COMPATIBILITY_STATUS.md) separates those
results from historical false/false policy receipts.

## Current targeted population candidate

`preserve-owned-population` keeps MCA's ordinary villager conversion enabled.
The optional exact-archive `McaPopulationBridge` exempts canonical HG city
civilians/employees and food-business bodies already owned by their saved
systems. City admission checks the live biography as well as its marker and
body UUID. Food admission checks the existing healthy ledger, citizen UUID,
dimension, business and role; employee and employer records must agree, and
native Hunter identities are excluded. Loading an existing food ledger does not
create a missing one, and disabling its runtime does not erase saved ownership.
An arbitrary or stale tag does not reserve a villager. Explicit MCA conversion
commands and ordinary villagers remain under native MCA behavior.

| Explicit policy | `launchIntoDestiny` | `overwriteOriginalVillagers` | Isolated directory suffix |
| --- | --- | --- | --- |
| Historical `preserve-hg-owners` | `false` | `false` | `-mca-policy` |
| Targeted `preserve-owned-population` | `false` | `true` | `-mca-owned-population` |

The historical policy, snapshots, verifier and server-only launch restriction
retain their original meaning. They cannot qualify the targeted policy. The
new policy additionally requires the exact population adapter's installation
witness and emits `owned_population_exemption=true` in its native policy record.
Configuration or a readiness flag alone cannot establish correct population
behavior; the native ownership and ordinary-conversion tests remain required.

Use `-PhunterLifeMcaPolicy=preserve-owned-population` with the exact `hunterlife`
or `both` provider graph. These profiles support only the disposable native and
full rendered launchers. Both launchers refuse an existing policy directory;
retain or archive its previous evidence before a new invocation. The policy
proof reads actual native configuration at `native-server`, or in the ordered
rendered sequence `client-title`, `client-reconnected`, `client-completed`.
Every stage must retain villager conversion and the installed adapter. All
original full-suite requirements still apply.

`tools/verify_hunterlife_native.py --profile hunterlife|both --mca-policy
preserve-owned-population` checks the entire loaded graph and the exact original
native case multiset against the same-source baseline.
The targeted policy also requires its two population cases by name; a loaded
HunterLife or combined profile requires all eight native lifecycle cases before
crediting the bounded gameplay fixture. Historical policy receipts keep their
original regression-only meaning. The lifecycle fixture does not establish an
earned friendship playthrough or a saved server-process restart.
`tools/verify_hunterlife_rendered.py --profile hunterlife|both` requires the
original full rendered verifier, every provider at all three lifecycle stages,
and the actual prepared/resolved policy. Both profiles also require original
native handset lock and contacts frames before and after the full plan's actual
saved-world rejoin. This establishes handset navigation only when that rendered
gate passes; broader relationship UI acceptance remains unclaimed. An empty
native book is valid, so it does not establish earned friendship or persistence
of a nonempty book across a saved server-process restart. The combined profile
additionally requires the original native Auras key/visibility observations.
Custom Monarch palette support remains unclaimed.

The sections below describe the retained historical two-field configuration
workaround and its original evidence contract.

## Exact native behavior

The reviewed `mca-neoforge-7.7.36-beta.3+1.21.1.jar` (CurseForge file 8658484,
12,141,510 bytes, SHA-256
`de4763d34a41cb84ffa392b87cdb23191beddda2323b56552a1a2fcd7c436fc3`)
reads `./config/mca.json` through Gson. `Config.loadOrCreate()` requires the integer
`version: 2`; another version resets the configuration to native defaults. It
subsequently saves and autocompletes the config, so a prepared-file hash alone
cannot establish the final resolved runtime values.

Inspection of the exact archive with `javap -c -p` confirms two relevant defaults:

- `ServerInteractionManager.onPlayerJoin()` launches MCA character customization
  when `launchIntoDestiny=true` and customization data is absent. It also applies
  vanilla invisibility and health boost for 3,600 ticks. The existing tournament
  check correctly refuses those active effects.
- `SpawnQueue.addVillager()` queues ordinary vanilla villagers for replacement
  when `overwriteOriginalVillagers=true`. `MixinServerWorld.onAddEntity()` returns
  false for queued entities. The later replacement does not preserve the city's
  canonical UUID or persistent ownership data. This conflicts with city workers
  and civilians whose existing saved biography owns their physical body.

The matching public source is tag `7.7.36-beta.3+1.21.1`, commit
`80bfe7d0edc06d6e6cb7363321aace316752ad65`:
[Config](https://github.com/Luke100000/minecraft-comes-alive/blob/80bfe7d0edc06d6e6cb7363321aace316752ad65/common/src/main/java/net/conczin/mca/Config.java),
[join behavior](https://github.com/Luke100000/minecraft-comes-alive/blob/80bfe7d0edc06d6e6cb7363321aace316752ad65/common/src/main/java/net/conczin/mca/server/ServerInteractionManager.java),
and [replacement queue](https://github.com/Luke100000/minecraft-comes-alive/blob/80bfe7d0edc06d6e6cb7363321aace316752ad65/common/src/main/java/net/conczin/mca/server/SpawnQueue.java).

## Prepared policy

`tools/prepare_hunterlife_mca_policy.py` requires the explicit policy
`preserve-hg-owners` and the exact reviewed MCA archive. It creates a **new**
runtime directory containing `config/mca.json`, a preparation receipt, and the
unchanged prepared snapshot `hunterlife-mca-policy.config.json`. Copy mode also
retains `hunterlife-mca-policy.source.json` so the two-field transformation can
be independently replayed against the original input. The
only overridden native settings are:

```json
{
  "version": 2,
  "launchIntoDestiny": false,
  "overwriteOriginalVillagers": false
}
```

`version` is the required native schema marker, not an additional gameplay policy.
With no source config, all other fields use the exact archive's native defaults.
With `--source-config <original-runtime>/config/mca.json`, both root boolean fields
must already be present and `version` must be the exact supported integer. The
tool changes only those boolean tokens and preserves every other input byte,
including nested values, numeric precision, key order, and whitespace. Duplicate
keys, malformed JSON, wrong types, unsupported versions, and oversized inputs
are rejected before the destination is created. Existing directories and
symlinked destinations are refused, including earlier failed fixture worlds.

Example from repository root, using a newly chosen disposable directory:

```sh
python tools/prepare_hunterlife_mca_policy.py \
  --policy preserve-hg-owners \
  --directory "$RUNNER_TEMP/slr-addon-hunterlife-mca-policy" \
  --source-commit "$GITHUB_SHA" \
  --mca-jar "$RUNNER_TEMP/hunterlife-trial/mca-neoforge-7.7.36-beta.3+1.21.1.jar"
```

The runtime integration must select that directory explicitly and retain a
different world identity from the original raw HunterLife and provider trials.
Preparation does not launch any task or change existing Gradle profiles. No
player data, UUID, rank, rewards, tournament rules, addon mixins, other MCA
settings, managed pins, or original runtime directories are changed by this tool.

## Read-only native startup observation

The launcher requires the exact loaded MCA archive witness already used by
the isolated dependency trial. After all selected archives have passed that
witness, `HunterLifeMcaPolicyProof` calls the public
`net.conczin.mca.Config.getInstance()` and reads its public fields `version`,
`launchIntoDestiny`, and `overwriteOriginalVillagers`. It uses reflection to
avoid a compile-time optional dependency, and requires integer 2 and two false
booleans. It never calls `loadOrCreate()` or `save()`, sets fields, alters player
data, or removes effects. The property
`huntersgates.hunterLifeMcaPolicy=preserve-hg-owners` is explicit and defaults to
`off`; unknown policies, other lifecycle stages, and duplicate startup
observations fail. The source must be the exact lower-case `GITHUB_SHA`.

The observer emits one exact-source, archive-bound `HG_HUNTERLIFE_MCA_POLICY`
record at the `native-server` startup stage. This does not observe save/reopen.
`tools/verify_hunterlife_native.py --mca-policy preserve-hg-owners` selects the
existing profile's hash-keyed directory with a separate `-mca-policy` suffix.
It requires the exact preparation receipt, snapshot hash and transformation,
actual rewritten native config values, and exactly one matching startup record.
All original baseline/native coverage, family evidence, and loaded-archive gates
still apply. The default verifier continues to select the original raw trial.

Retain the snapshots, actual rewritten `config/mca.json`, preparation receipt,
original/trial XML, family evidence, runtime witness, and logs on failure as well
as success. The original 1,016 required native cases still run unchanged, with a
same-source baseline and candidate comparison. Actual save/reopen observation,
native MCA entities and HunterLife relationships, death/revive behavior, phone
interactions, rendering, and combined acceptance remain separate work. Tournament
effect rejection is unchanged; this policy does not whitelist beneficial effects.

The preparation receipt always records `nativeConfigObserved=false`,
`nativeGameplayPassed=false`, and `approvedForActivation=false`. Only actual
native evidence can establish later results; the preparation receipt is never
itself an acceptance receipt.
