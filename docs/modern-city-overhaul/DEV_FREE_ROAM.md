# Development free-roam previews

The user requested separate, occasional free-roam copies as working city features become available. Existing copies and their saves/runtime snapshots are preserved. All local output remains on E:. Automated rendered runs use CI; no desktop or mouse takeover is needed.

`City dev free-roam export (preview only)` is a separate component workflow. A push changing `dev-previews/request.json` requests a new export. It executes the same native Creative-world generation, actual furniture observations, three real framebuffer captures and actual disk save/fresh-server rejoin as the standard city visual job. The existing independent verifier must pass before an archive can be created. The standard full-overhaul/native/combined-terrain workflows remain unchanged and still gate integration.

The exporter selects the exact native saved world named in that result. It requires its actual level/provider checkpoint, excludes only the stale session lock, bounds archive size/file count, rejects links and unsafe paths, and records every file plus the archive hash. It neither decorates nor changes the source world. The archive contains generated world data, not third-party mod JARs or artwork.

A Windows free-roam copy must use an immutable snapshot of the matching first-party runtime and original hash-pinned dependencies. Replace the automated preview entrypoint with an inert registry-resource marker; no capture/controller/timer may enter a player copy. Keep launcher/cache/preferences/temp under the new E: directory. Verify source and archive/file hashes before creating the new save; never overwrite an existing user preview.

Dev 003 is intended as the CityWorld/Roads component preview. This does not certify the full Tellus terrain bridge, worldwide regional architecture, airport/port/metro service integration, growth, balance or completed civilization. UrbanForma remains a separately audited, uninstalled candidate. A development preview is distinct from a main merge or release.


The first Roads framebuffer audition passed its technical checks but manual review found a roof-close overview and a foreground lamp obscuring the residential street. The follow-up samples actual generated asphalt height/clearance, uses actual block collision rays to reject unrelated foreground obstruction, chooses a more open native room view and records real player/camera poses. Capture waits for the client to observe the requested pose. The final native save is parked on a clear street after the same furniture/provider rejoin checks. No blocks, lighting or furnishings are added by the fixture. New visuals still require actual CI observation; the earlier poor frames remain retained separately.
