# Family authoring sources

These sources retain all 74 existing families, 277 registered native abilities,
370 mastery challenges, visual definitions, design records and imported/first-party
asset provenance from the reviewed merged checkpoint in `baseline.json`.
All five aggregate JSON files were byte-identical after the initial split.
The published Society baseline is 0.5; this is the 0.6 development lane.
The lead publishes READY only after the combined regression gates pass.

Each `families/<id>/` directory owns:

- `family.json`: the existing family definition plus optional module providers.
- `abilities.json`: native ability definitions and their stable IDs/names.
- `mastery.json`: useful-outcome challenges and stable saved milestone IDs.
- `visuals.json`: the existing family theme/visual configuration.
- `design.json`: the authored intended moveset, Transcendence and pending work.
- `assets.json`: family-owned provenance records and shared-library references.
- `research.json`: mandatory mod-first searches, source decisions, comparison evidence and missing components.
- `status.md`: exact component evidence, rendered/tested status and remaining work.

The `definition`, `abilities` and `challenges` values preserve existing runtime
schemas. Shared envelopes, initial hybrid contracts and shared assets live in
`shared/`. The baseline records preserve original global ordering. New ability
IDs append in `(family, id)` order without workers claiming a shared numeric slot.
`lanes.json` assigns all 74 IDs exactly once: Sans stays with the lead and the six
worker lanes own 13/12/12/9/15/12 families.

From an isolated worker checkout, after editing only assigned family files:

```text
python tools/family_content.py generate --family fire --write
python tools/family_content.py generate --family fire --check
python tools/family_content.py owners --lane elemental --staged
```

Generation validates all cross-family references and refreshes shared outputs
locally for runtime tests. Workers stage **only family-owned sources, assets,
implementations and tests**, never the aggregate JSON or generated provider
indexes. CI regenerates these local outputs for `power/*` source-only PRs. The
lead merges source commits, regenerates the union and commits the aggregate
outputs. Lead/integration CI checks derived drift before running tests.

```text
python tools/family_content.py generate --write
python tools/family_content.py generate --check
python tools/family_content.py smoke --report test-results/powers/family-contribution-smoke.json
python -m unittest discover -s tests -p test_family_content.py -q
```

The smoke command creates six disposable Git worktrees, commits a distinct
family-source addition on each assigned branch, merges all six, and checks the
exact ability union and preserved ordering. It uses no network, credentials,
runtime world, original Minecraft instance or dependency JAR. Those temporary
probe abilities are never added to the real repository.

Provider names are optional top-level keys in `family.json`:

| Key | Source set | Interface | Family implementation package |
|---|---|---|---|
| `module_provider` | main | `platform.extensions.FamilyModule` | `com.huntersandgates.families.<id>.*` |
| `client_module_provider` | main/client | `client.extensions.FamilyClientModule` | `com.huntersandgates.families.<id>.client.*` |
| `client_test_provider` | clientTest | `test.client.extensions.FamilyClientProbe` | `com.huntersandgates.families.<id>.clienttest.*` |
| `game_test_provider` | gameTest | `test.extensions.FamilyGameTestProbe` | `com.huntersandgates.families.<id>.gametest.*` |

Provider indexes are generated in the corresponding shared `extensions/`
packages. A server provider cannot reference a client package. Shared interfaces,
schemas, registries, controllers, native owners, global tests and generator code
remain lead-owned; request a reviewed contract change when needed.

New family art belongs below
`addon/src/main/resources/assets/huntersgates/families/<id>/` or
`asset-library/families/<id>/`, with permission/source/hash records in its
`assets.json`. Existing family-specific asset paths are explicitly retained in
`baseline.json`; workers cannot take over a shared asset path. The independent
asset-library verifier remains a required gate.

`migrate --source-sha <reviewed-commit>` is a one-time lead import. It refuses to
overwrite an existing split and, in a Git checkout, checks every input byte
against the stated commit. Historical `tools/build_*` content generators are
import/research history, not the family source of truth: do not run them over
lane-authored work. Update the per-family source and use this generator.

Full-family completion remains separate from registration or a source refactor.
Preserve component evidence, use native SLR/SLHS costs and owners, and leave
unverified moves, Authority/fusion integration, balance and performance pending.
See `docs/POWER_PARALLEL_HANDOFF.md` and `docs/POWER_FAMILY_DEVELOPMENT.md`.
