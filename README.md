# Hunters & Gates

The managed pack currently selects **0.6.0-alpha.4**. The system-integration
continuation targets the unreleased **0.6.0-alpha.5** candidate. Its
[scope and acceptance record](docs/SYSTEM_INTEGRATION_STABILITY.md) covers the
shared system owners and optional native parking pilot, now reconciled with
the Food/Credits source merged on main. Independent Phase 7 work retains its
separate branch. Final source qualification,
immutable publication and pack activation remain separate gates. The
[Phase 6 completion history](docs/PHASE6_NATIVE_COMPLETION_STATUS.md) retains its
original source and release-candidate identities.

The current source replaces independent superhero-family selection with native
**Fighter, Tank, Mage, Assassin, Ranger and Healer** classes. SLR owns assessment,
class, rank, skills, mana and progression. The addon supplies 19 ordinary class
techniques, 100 craftable technique runes and ten exceptional variants. Rare
native jobs remain later class advancements with their original claims and
qualification gates. Old family/progression data is retained for migration.
See [the hunter class guide](docs/HUNTER_CLASSES.md). This conversion is under
hosted validation; it has not been published or activated as Alpha.5.

The published **0.5.0-alpha.1 society release** implements Phase 3.1–3.15
around the native Hunter Society population: careers and academies, relationships
and families, licensing and investigations, guild succession and regional
offices, markets and specialist services, public news and recorded achievements.
Its [society guide](docs/SOCIETY_GUIDE.md), [acceptance matrix](docs/PHASE3_ACCEPTANCE.md)
and [verification record](docs/PHASE3_VERIFICATION.md) describe the delivered scope.

The **historical 0.6.0-alpha.1 release** integrated that published baseline with the
complete-family expansion. It preserves all 223 historical skills and native
saved names while adding the verified power components and current Arsenal
work, for 322 registered techniques, including 69 Sans cast and stance roots. Independent acquired-family mastery,
14 shared blaster formations, eight bone techniques, coordinated Sans
Transcendence, Fire fields and licensed Ten Shadows summons are retained.
The expanded catalogue reclassifies 58 historical Authorities as Master
signatures and initially keeps 16 families eligible for true Authority.
Full movesets for all 74 families, new fragment/trial Authority and fusions
remain in progress; registration alone is not completion.

See the [accepted expansion](docs/COMPLETE_FAMILY_EXPANSION.md),
[shared contracts](docs/POWER_EXPANSION_CONTRACTS.md),
[family evidence table](docs/FAMILY_STATUS.md),
[design catalogue](docs/POWER_DESIGN_CATALOGUE.md),
[expansion status](docs/EXPANSION_STATUS.md) and
[native combat contract](docs/NPC_COMBAT_INTEGRATION.md).
The [parallel handoff](docs/POWER_PARALLEL_HANDOFF.md) defines the lead's
readiness gate; workers must wait for its verified READY commit.
That historical design used a separate family draw and world availability
policies. The current class source archives that selection instead of granting
another family. Source development does not activate a different managed release.

The repository's [manifest](manifest.json) and [lock](pack.lock.json) select the published **0.6.0-alpha.4** addon for managed installation. Studio installs that selected version after **Get latest build** synchronizes the accepted definition from `main`. Historical records include the [Sans playable guide](docs/SANS_PLAYABLE_GUIDE.md), [Alpha.1 release and activation receipt](docs/verification/sans-0.6.0-alpha.1.json), [civic redesign](docs/CIVIC_UI_REDESIGN.md), [settings redesign](docs/SETTINGS_UI_REDESIGN.md) and [Phase 3 verification](docs/PHASE3_VERIFICATION.md).

## Phase 5 tournaments — historical alpha.5 release

**0.5.0-alpha.5 was the published and verified tournament release.**
The [release](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.5.0-alpha.5)
passed all six prerequisite jobs and publication. Its public JAR was downloaded
and independently rehashed against the selected pin. Activation uses
[PR #50 and its required checks](https://github.com/anjo7778/Hunters-and-Gates/pull/50/checks).

The release provides physical training, academy, national and international
tournaments through **Hunter Tablet → Tournaments** and **Hunter Society →
Tournaments**. Real native combat determines bracket results, with nonlethal
knockout, surrender, ring-out, protected spectators and medical recovery. Open
divisions temporarily cap combat power while preserving native rank and
progression; concealment controls public information separately. Recorded
standings, funded prizes and existing sponsorship services use actual results
and existing native wallets. Reviewed Fighter sword/shield passives remain
eligible within the division's limits.

Guild championships use **one representative per guild in individual bouts**.
The owner explicitly builds and registers each arena on a suitable loaded
27 × 27 field. The merged **Phase 4.1–4.3** city, gate-access and road-planning
source does not automatically place tournament arenas.

The integrated candidate, including Monster Society, passed **309 Java tests,
433 native GameTests, 281 GameTests without Hunter Society, 467 city-native
GameTests, 249 Python tests, 76 required method checks and 38 licensed asset
checks** locally. Its [exact-head hosted workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46817863029)
passed all core, rendered and city gates. The complete client8 run and strict
verifier passed with **2,462 checks, 309 original captures and a real save/rejoin**.
Four unaltered [tournament captures and their provenance](docs/PHASE5_VERIFICATION.md#rendered-observations)
are retained in the repository.

The [Phase 5 guide](docs/PHASE5_TOURNAMENTS.md) explains play and implementation
boundaries. The [verification and activation record](docs/PHASE5_VERIFICATION.md)
contains the exact source, published asset identity, durable captures and
activation receipt. [Source PR #46](https://github.com/anjo7778/Hunters-and-Gates/pull/46)
is merged; the release uses its verified tree at
`e5af6e83639a168f9cc7299a0aeb35e7fe5e845d`.
[The handoff](WORK_CONTINUATION.md) records delivery and maintenance guidance.

## Native hunter classes and retained skill engine

The selected gameplay addon is **0.6.0-alpha.4** for the exact Minecraft /
NeoForge / SLR versions below. The current source in [`addon/`](addon/) uses the
native class and earned job to admit skills. Historical catalog identifiers and
saved native names remain for compatibility; registration does not make a
retired technique available to a class.
Contributed skills use SLR's existing skill, mana and cooldown APIs and native
character owners. It includes an optional Epic Fight guard adapter and keeps
native weapon movesets.

Bone Staff includes the reviewed original JinGuBang staff runtime, built from
pinned Wukong source and embedded in the addon as a declared Jar-in-Jar dependency.
Its complete corresponding sources, rebuild files, LGPL license, modification
notice and asset provenance are included in a separate unloaded source archive.
See the [native staff scope and verification boundaries](docs/WUKONG_STAFF_PORT.md).
WoM continues to provide the original Agony and Moonless forms and the reviewed
Staff fallback when the exact native staff provider is unavailable.

The [power platform](docs/POWER_PLATFORM.md) moves the existing skills into a
bounded JSON engine. Its retained family identifiers describe internal effects
and archived data; native classes and actual earned jobs own current access.
The [licensed asset library](asset-library/) adds
standalone animated FxUndertale Sans visuals, Quaternius Spirit Arsenal meshes,
Kenney effects and licensed Wings art.
[Research decisions](docs/ASSET_RESEARCH.md) record licenses and rejected sources.
Native profile growth, mixed-squad power integration, registered-rank presentation
and abstract country policies are retained. The expanded society now adds functional
careers, relationships, bounded family continuity, organizations and finite services.
Existing native Society identities, AI, wallets and progression keep their original
owners. Broader family move sets remain in the separate Phase 2.5 work.

See [the hunter class guide](docs/HUNTER_CLASSES.md) for the current source
contract, [the historical alpha guide](docs/POWERS_ALPHA.md) for the earlier
family design, [native integration notes](docs/SLR_INTEGRATION.md)
for the exact upstream APIs, and [the project roadmap](docs/ROADMAP.md) for the
accepted systems that are still planned. The [powers workflow](.github/workflows/powers.yml)
builds the addon, runs real Minecraft GameTests, and requires rendered
singleplayer and city-regression jobs before publication. The city gates cover
the optional native city runtime, real generation/save/rejoin, two independent
generation-order seeds and a city-disabled diagnostic control. The standard
development/rendered fixture uses the ten external pack mods, including WoM,
ParCool and Epic ParCool; city tests also load the pinned Lost Cities runtime.
The managed definition contains those ten external mods and the first-party
addon, with its declared native staff dependency. Its separate compatibility gate
tests the exact published addon and is required by the activation review.

This pack definition includes **Epic Fight 21.17.3.1, Weapons of Miracles,
ParCool, Epic ParCool and the hunter powers addon** alongside the six-mod baseline. It requires **Minecraft Test Studio 0.5.1 or newer**. The
addon is pinned to a permanent GitHub prerelease, including its size and SHA-256;
Studio also verifies the JAR's mod identity and version before installation.

Close Minecraft and Prism, then use Studio's
**Hunters & Gates → Get latest build**, followed by **Launch test instance**.
The synchronized details should show **Pack 0.6.0-alpha.1** and **Powers 0.6.0-alpha.1**.
The [published addon](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.6.0-alpha.1)
and [exact release receipt](docs/verification/sans-0.6.0-alpha.1.json) identify the
verified build, native GameTests, rendered and city evidence, and activation checks.
Studio installs the addon and its dependencies together in `MTS-Hunters-and-Gates`
under the approved shared test Prism instances folder; updates and rollback cover
the same managed files. Open test Prism shows the same instance list as SAO.
The original isolated profile is moved only on explicit synchronization after
closing Minecraft and Prism. Direct Prism launches use the last synchronized build. See [the release procedure](docs/RELEASING.md)
for release activation and recovery details.

## Core pack and Test Studio

Minecraft **1.21.1**, NeoForge **21.1.259**, Java **21**. This repository contains the pack manifest, ten pinned third-party mod references, one first-party addon release pin, and configuration overrides. Mod JARs, launcher accounts, world saves, usernames and personal tutorial progress are excluded.

Select **Hunters & Gates** in Minecraft Test Studio 0.5.1 or newer and choose **Get latest build** for the complete managed pack. Studio downloads third-party mods from the official CurseForge CDN and our addon from its pinned GitHub release, then verifies every size and SHA-256 hash. External mod binaries are downloaded only to runtime caches / the dedicated test profile and are not committed here. The reviewed native staff port is built from pinned upstream source and included, with corresponding sources and notices, inside the published addon. A CurseForge import of `manifest.json` and `overrides/` contains only the third-party selection; the manifest cannot encode our GitHub addon release.

`pack.lock.json` records the exact downloads, sizes, hashes and CurseForge project/file IDs, plus the separate `first_party` addon pin. All ten external mods and the first-party addon are included in the dedicated-server compatibility run, including the actual published addon JAR and its declared native staff dependency. A side field represents the tested install target, not a claim that a mod is compatible. Do not exclude a failing mod silently; report compatibility failures and deliberately review any pack change.

The [compatibility workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/workflows/compatibility.yml) runs on pushes, pull requests, manual dispatch and weekly using a standard GitHub-hosted Ubuntu runner. It installs Java 21 and the pinned NeoForge loader, downloads the locked mods, creates a fresh disposable world, waits for startup, ticks for 15 seconds, saves and shuts down. It has a 20 minute job limit and a four minute server timeout. No paid runner is configured. GitHub provides standard hosted compute free for public repositories; artifact retention is limited to seven days.

Each run collects JSON and JUnit results, installer/server logs and crash reports, including failure cases. The artifact allowlist excludes generated worlds and all JARs. Logs are scrubbed for common credentials, local user paths, emails, IPs and UUIDs. This is a server compatibility smoke test: client rendering, holographic UI, awakening, dungeon gates, guild progression, save/reload and mod gameplay require testing in the separate client profile. A passing server startup does not verify these features.

Run `python -m unittest discover -s tests -v` for definition/transaction tests. For a local disposable server test, use `python tools/compatibility.py --output <separate-results-folder> --accept-eula` after installing Java 21 and accepting the [Minecraft EULA](https://www.minecraft.net/eula). The script creates its server under the operating system's temporary folder. Never point testing at an existing Minecraft installation.

To change the pack, edit the manifest, lock and overrides together, regenerate their SHA-256 values, and inspect the workflow result. Studio follows `main` by full commit SHA and syncs an initialized profile every 15 minutes while open and before launch. It detects edited managed files and unmanaged mod conflicts, retains backups, and supports rollback. After rollback automatic sync is paused until re-enabled. The source checkout and runtime directories remain separate.

ChatGPT can read this repository and the companion Minecraft Test Studio
repository through the connected GitHub app. No GitHub token belongs in either
repository.
