# Hunters & Gates

The **0.5.0-alpha.1 release** implements the expanded **Phase 3.1–3.15 Hunter society** around the native Hunter Society population: careers and academies, relationships and families, licensing and investigations, guild succession and regional offices, markets and specialist services, public news and recorded achievements. It retains all **74 requested power families** (149 starters and 74 player-only Authorities). See the [society guide](docs/SOCIETY_GUIDE.md), [acceptance matrix](docs/PHASE3_ACCEPTANCE.md), [verification record](docs/PHASE3_VERIFICATION.md), [family table](docs/FAMILY_STATUS.md), and [native combat contract](docs/NPC_COMBAT_INTEGRATION.md).

The repository's [manifest](manifest.json) and [lock](pack.lock.json) select **0.5.0-alpha.4** for managed installation, retaining the society systems and redesigned Countries, Hunter Society and Hunter Tablet interfaces, with the Sans facing fix. See the historical [alpha.3 civic redesign and release evidence](docs/CIVIC_UI_REDESIGN.md), [settings redesign](docs/SETTINGS_UI_REDESIGN.md) and [Phase 3 verification](docs/PHASE3_VERIFICATION.md). Studio installs the selected version after **Get latest build** synchronizes the current pin.

## Phase 5 tournament source

The **0.5.0-alpha.5 source** implements physical tournaments, temporary rank
suppression, protected arenas and recovery, recorded standings, and finite funded
prizes and sponsorship eligibility. The [Phase 5 guide](docs/PHASE5_TOURNAMENTS.md)
describes entry rules, commands, native integration and the acceptance matrix.
It retains reviewed native Fighter sword/shield passives under the division's
limits while refusing unreviewed precast buffs.

Current source also integrates **Phase 4.1–4.3** city generation, gate access and
connected road planning. Tournament venues still require explicit construction
and registration; city generation does not automatically place an arena.
**Final source-specific native, rendered-client, city-regression and release
acceptance is pending.** The managed pack remains **0.5.0-alpha.4** until the alpha.5 release is verified,
published and activated through a separate pack update.

## Managed hunter powers alpha

The currently managed gameplay addon is the verified **0.5.0-alpha.4 release** for
the exact Minecraft / NeoForge / SLR versions below; development source lives in
[`addon/`](addon/). It adds 74 saved awakening families and
223 contributed skills through SLR's existing skill, mana and cooldown APIs.
It includes an optional Epic Fight guard adapter and keeps native weapon movesets.

The [power platform](docs/POWER_PLATFORM.md) moves the existing skills into a
bounded JSON engine with 26 effect operators, 74 enabled family kits,
and room for 256 families. The [licensed asset library](asset-library/) adds
standalone animated FxUndertale Sans visuals, Quaternius Spirit Arsenal meshes,
Kenney effects and licensed Wings art.
[Research decisions](docs/ASSET_RESEARCH.md) record licenses and rejected sources.
Native profile growth, mixed-squad power integration, registered-rank presentation
and abstract country policies are retained. The expanded society now adds functional
careers, relationships, bounded family continuity, organizations and finite services.
Existing native Society identities, AI, wallets and progression keep their original
owners. Broader family move sets remain in the separate Phase 2.5 work.

See [the alpha guide](docs/POWERS_ALPHA.md) for abilities, building, controls and
the current testing boundary, [native integration notes](docs/SLR_INTEGRATION.md)
for the exact upstream APIs, and [the project roadmap](docs/ROADMAP.md) for the
accepted systems that are still planned. The [powers workflow](.github/workflows/powers.yml)
builds the addon, runs real Minecraft GameTests, and requires rendered
singleplayer and city-regression jobs before publication. The city gates cover
the optional native city runtime, real generation/save/rejoin, two independent
generation-order seeds and a city-disabled diagnostic control. The standard
development/rendered fixture has nine pack mods, including WoM; city tests also
load the pinned Lost Cities runtime. The active eight-mod pack excludes WoM and
Lost Cities and passes its own compatibility check with the exact published addon.

This pack definition adds **Epic Fight 21.17.3.1 and the hunter powers addon** to
the six-mod baseline. It requires **Minecraft Test Studio 0.5.1 or newer**. The
addon is pinned to a permanent GitHub prerelease, including its size and SHA-256;
Studio also verifies the JAR's mod identity and version before installation.

Use Studio's **Hunters & Gates → Get latest build**, then **Launch test instance**.
The details should show **Pack 0.5.0-alpha.4** and **Powers 0.5.0-alpha.4**.
The [published addon](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.5.0-alpha.4)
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
