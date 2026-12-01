# Hunters & Gates

The `0.5.0-alpha.1` source branch is expanding the verified starter milestone into
complete family systems. It reconciles the native society/policy and appearance
branches and begins independent family mastery storage. Full movesets,
Transcendence, selective Authority, fragments and formations remain in progress.
See the [accepted expansion](docs/COMPLETE_FAMILY_EXPANSION.md) and
[shared contracts](docs/POWER_EXPANSION_CONTRACTS.md). The active pack pin below
remains the verified 0.4 release until the new source passes all promotion gates.

The **0.4.0-alpha.1 starter-kit alpha** implements starter kits for all **74 requested families** (223 native skills, including 74 progression-gated Authorities). See the [per-family implementation/evidence table](docs/FAMILY_STATUS.md) and [engine contract](docs/POWER_PLATFORM.md). The installed pack follows its verified release pin; the pack is activated only after distributable-package verification. Natural awakenings temporarily retain the original four; all 74 kits support explicit assignment pending shared world-policy settings.
The combined source candidate contains starter kits for all **74 requested families** (149 starters and 74 player-only Authorities), persistent world power settings, and the original Hunter Society integration baseline. See the [family table](docs/FAMILY_STATUS.md), [native combat contract](docs/NPC_COMBAT_INTEGRATION.md), and [baseline acceptance matrix](docs/PHASE3_ACCEPTANCE.md). The newly expanded **Phase 3.1â€“3.15 society roadmap remains planned**; completing the earlier baseline does not complete those additions.

The repository's [manifest](manifest.json) and [lock](pack.lock.json) now pin the verified **0.4.0-alpha.1 starter-kit release** for managed installation. The Phase 3 society/settings/country integration in this draft candidate is additional development and requires its own exact-source tests and a later release promotion.

## Managed hunter powers alpha

The gameplay addon source is in [`addon/`](addon/), on the combined **0.4 development** line for the exact
Minecraft / NeoForge / SLR versions below. It adds 74 saved awakening families and
223 contributed skills through SLR's existing skill, mana and cooldown APIs.
It includes an optional Epic Fight guard adapter and keeps native weapon movesets.

The [power platform](docs/POWER_PLATFORM.md) moves the existing skills into a
bounded JSON engine with 26 effect operators, 74 enabled family kits,
and room for 256 families. The [licensed asset library](asset-library/) adds
standalone animated FxUndertale Sans visuals, Quaternius Spirit Arsenal meshes,
Kenney effects and licensed Wings art.
[Research decisions](docs/ASSET_RESEARCH.md) record licenses and rejected sources.
Native profile growth, mixed-squad power integration, registered-rank presentation
and abstract country policies are implemented in the baseline candidate. The
expanded careers, relationships, organizations and services in the later roadmap,
plus broader family move sets, remain planned. Existing native Society behavior
keeps its original owners.

See [the alpha guide](docs/POWERS_ALPHA.md) for abilities, building, controls and
the current testing boundary, [native integration notes](docs/SLR_INTEGRATION.md)
for the exact upstream APIs, and [the project roadmap](docs/ROADMAP.md) for the
accepted systems that are still planned. The [powers workflow](.github/workflows/powers.yml)
builds the addon, runs real Minecraft GameTests, and requires a separate rendered
singleplayer client job with the pinned pack before publication. This branch's
additional source changes are distinct from the currently published artifact.

This pack definition adds **Epic Fight 21.17.3.1 and the hunter powers addon** to
the six-mod baseline. It requires **Minecraft Test Studio 0.5.1 or newer**. The
addon is pinned to a permanent GitHub prerelease, including its size and SHA-256;
Studio also verifies the JAR's mod identity and version before installation.

Use Studio's **Hunters & Gates â†’ Get latest build**, then **Launch test instance**.
The details should show **Pack 0.4.0-alpha.1** and **Powers 0.4.0-alpha.1**.
The [published addon](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.4.0-alpha.1)
passed hosted build, native GameTests and rendered-client gates before activation.
Studio installs the addon and its dependencies together in `MTS-Hunters-and-Gates`
under the approved shared test Prism instances folder; updates and rollback cover
the same managed files. Open test Prism shows the same instance list as SAO.
The original isolated profile is moved only on explicit synchronization after
closing Minecraft and Prism. Direct Prism launches use the last synchronized build. See [the release procedure](docs/RELEASING.md)
for release activation and recovery details.

## Core pack and Test Studio

Minecraft **1.21.1**, NeoForge **21.1.259**, Java **21**. This repository contains the pack manifest, seven pinned third-party mod references, one first-party addon release pin, and configuration overrides. Mod JARs, launcher accounts, world saves, usernames and personal tutorial progress are excluded.

Select **Hunters & Gates** in Minecraft Test Studio 0.5.1 or newer and choose **Get latest build** for the complete managed pack. Studio downloads third-party mods from the official CurseForge CDN and our addon from its pinned GitHub release, then verifies every size and SHA-256 hash. Third-party code is downloaded only to runtime caches / the dedicated test profile. It is never committed here. A CurseForge import of `manifest.json` and `overrides/` contains only the third-party selection; the manifest cannot encode our GitHub addon release.

`pack.lock.json` records the exact downloads, sizes, hashes and CurseForge project/file IDs, plus the separate `first_party` addon pin. All eight installed mods are included in the dedicated-server compatibility run, including the actual published addon JAR. A side field represents the tested install target, not a claim that a mod is compatible. Do not exclude a failing mod silently; report compatibility failures and deliberately review any pack change.

The [compatibility workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/workflows/compatibility.yml) runs on pushes, pull requests, manual dispatch and weekly using a standard GitHub-hosted Ubuntu runner. It installs Java 21 and the pinned NeoForge loader, downloads the locked mods, creates a fresh disposable world, waits for startup, ticks for 15 seconds, saves and shuts down. It has a 20 minute job limit and a four minute server timeout. No paid runner is configured. GitHub provides standard hosted compute free for public repositories; artifact retention is limited to seven days.

Each run collects JSON and JUnit results, installer/server logs and crash reports, including failure cases. The artifact allowlist excludes generated worlds and all JARs. Logs are scrubbed for common credentials, local user paths, emails, IPs and UUIDs. This is a server compatibility smoke test: client rendering, holographic UI, awakening, dungeon gates, guild progression, save/reload and mod gameplay require testing in the separate client profile. A passing server startup does not verify these features.

Run `python -m unittest discover -s tests -v` for definition/transaction tests. For a local disposable server test, use `python tools/compatibility.py --output <separate-results-folder> --accept-eula` after installing Java 21 and accepting the [Minecraft EULA](https://www.minecraft.net/eula). The script creates its server under the operating system's temporary folder. Never point testing at an existing Minecraft installation.

To change the pack, edit the manifest, lock and overrides together, regenerate their SHA-256 values, and inspect the workflow result. Studio follows `main` by full commit SHA and syncs an initialized profile every 15 minutes while open and before launch. It detects edited managed files and unmanaged mod conflicts, retains backups, and supports rollback. After rollback automatic sync is paused until re-enabled. The source checkout and runtime directories remain separate.

ChatGPT can read this repository and the companion Minecraft Test Studio
repository through the connected GitHub app. No GitHub token belongs in either
repository.
