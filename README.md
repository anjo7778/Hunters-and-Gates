# Hunters & Gates

Minecraft **1.21.1**, NeoForge **21.1.259**, Java **21**. This repository contains the existing Core Test pack's manifest, six pinned mod references, and configuration overrides. Mod JARs, launcher accounts, world saves, usernames and personal tutorial progress are excluded.

Import `manifest.json` and `overrides/` as a CurseForge modpack ZIP, or select **Hunters & Gates** in Minecraft Test Studio and choose **Get latest build**. Studio downloads the exact locked files from the official CurseForge CDN and verifies their SHA-256 hashes. Third-party code is downloaded only to runtime caches / the dedicated test profile. It is never committed here.

`pack.lock.json` records the exact download, size, hash and CurseForge project/file IDs. All six baseline mods are included in the dedicated-server compatibility run. A side field represents the tested install target, not a claim that a mod is compatible. Do not exclude a failing mod silently; report compatibility failures and deliberately review any pack change.

The [compatibility workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/workflows/compatibility.yml) runs on pushes, pull requests, manual dispatch and weekly using a standard GitHub-hosted Ubuntu runner. It installs Java 21 and the pinned NeoForge loader, downloads the locked mods, creates a fresh disposable world, waits for startup, ticks for 15 seconds, saves and shuts down. It has a 20 minute job limit and a four minute server timeout. No paid runner is configured. GitHub provides standard hosted compute free for public repositories; artifact retention is limited to seven days.

Each run collects JSON and JUnit results, installer/server logs and crash reports, including failure cases. The artifact allowlist excludes generated worlds and all JARs. Logs are scrubbed for common credentials, local user paths, emails, IPs and UUIDs. This is a server compatibility smoke test: client rendering, holographic UI, awakening, dungeon gates, guild progression, save/reload and mod gameplay require testing in the separate client profile. A passing server startup does not verify these features.

Run `python -m unittest discover -s tests -v` for definition/transaction tests. For a local disposable server test, use `python tools/compatibility.py --output <separate-results-folder> --accept-eula` after installing Java 21 and accepting the [Minecraft EULA](https://www.minecraft.net/eula). The script creates its server under the operating system's temporary folder. Never point testing at an existing Minecraft installation.

To change the pack, edit the manifest, lock and overrides together, regenerate their SHA-256 values, and inspect the workflow result. Studio follows `main` by full commit SHA and syncs an initialized profile every 15 minutes while open and before launch. It detects edited managed files and unmanaged mod conflicts, retains backups, and supports rollback. After rollback automatic sync is paused until re-enabled. The source checkout and runtime directories remain separate.

ChatGPT can read this repository through the connected GitHub app. The companion private repository requires that same app's repository access. No GitHub token belongs in either repository.
