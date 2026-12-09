# Native ecology schema 12 migration qualification

The release check opens the genuine historical schema 10 objectives, schema 10
intelligence and schema 11 combined payloads through Minecraft's real
`DimensionDataStorage` and `MonsterSocietySavedData` loader. The original binary
fixtures and their old-source provenance remain under
`addon/src/test/resources/com/huntersandgates/monster/legacy-intelligence`.

These are controlled fixture worlds. The current native test writer wraps the
unchanged old-code binary payloads in actual Minecraft SavedData NBT under
explicit `huntersgates_migration_*` aliases. The surrounding world was not
created by an older Minecraft executable, and these aliases are not a player's
live ecology owner. This gate qualifies the changed ecology codec and native
disk adapter, backup lock behavior and process persistence. Other world owners,
generator migrations and downgrading a migrated save retain their own rules.

## Three original native processes

The separate Linux and Windows workflow uses the original full legacy runtime
and the normal dedicated launcher prepared by `prepareWorkshopRestartRun` and
`prepareWorkshopRestartEnvironment`. It does not invoke or alter the original
six workshop interruption cases. Each JVM retains a 240-second total deadline;
each new matrix job has its own 30-minute bound.

1. The first native process creates a new seed-107 flat fixture world and saves
   the three unchanged historical payloads plus explicit future/corrupt
   controls. It holds the real Minecraft session lock while a separate Python
   process attempts `world_backup.py create`. That attempt must refuse without
   creating its destination before the host permits clean Minecraft shutdown.
2. With Minecraft stopped, the host creates and verifies an offline backup.
   Complete file and directory inventories, excluding only the transient
   session lock as in the original backup tool, must match the stopped world.
   The host creates a byte-identical working copy. A new JVM opens only that
   copy, loads the old owner aliases, verifies historical colony/individual/
   lease/mission identities and both ledgers, and saves schema 12 through the
   native owner. Replay refusal is paired with a valid fresh-report control at
   the original fixture observation sample; it does not claim to reconstruct
   live Living Time from an old ecology day.
3. Another JVM reopens the exact copied world. No fixture writer or seeding step
   runs again. It verifies the persisted schema 12 state, mission departure
   cutoff and replay history. Future/corrupt payloads must retain their complete
   original contents and refuse mutable state across both readers.

The original stopped world and its backup must still match their original
inventories after migration and reopen. The independent verifier reads retained
NBT itself, checks serialized schema 12 and its observed state hash after actual
shutdown, and rehashes the complete retained original, backup and final working
world. It also requires the three original JVM identities, current Java 21 and
native file provider, exact source/compiled/dependency manifest, all original
console logs, and actual Minecraft lock refusal.

## Running the gate

From the clean committed candidate, after fetching its pinned full runtime:

```sh
cd addon
./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true \
  :prepareWorkshopRestartRun :prepareWorkshopRestartEnvironment
cd ..
python -B tools/run_monster_save_migration.py --source FULL_CANDIDATE_SHA \
  --output NEW_EVIDENCE_DIRECTORY
python -B tools/verify_monster_save_migration.py --source FULL_CANDIDATE_SHA \
  --require-os Linux --report NEW_EVIDENCE_DIRECTORY/host-result.json \
  --output NEW_EVIDENCE_DIRECTORY/verified-provider.json
```

Use `--require-os Windows` for the original Windows execution. The evidence
destination must be new. Failure receipts and original worlds are retained;
running checker unit tests does not constitute a native migration pass.

This workflow is additive to all original source, native, rendered, optional
provider, compatibility and delivery checks. It does not publish an addon,
activate a pack, touch a user's save, or establish compatibility of unrelated
world schemas. For actual adoption, close Minecraft, verify an offline backup
with the documented backup tool and exercise the candidate on a disposable copy
of the intended world before opening the original.
