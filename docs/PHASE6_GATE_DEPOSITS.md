# Finite native gate-deposit integration endpoint

The native owner remains SLR/Dungeon Expansion. The Phase 6 service has no natural worldgen, command, tick scanner, raid reward, player entry or automatic gate hook. A future native fresh-instance generation adapter must supply a verified stable instance UUID, server dimension, native threat and up to 256 reviewed replacement cells inside a 32-block radius per axis. It must call before admitting players, and must not infer identity from a display name, player rank or a proximity search. Vanilla Overworld/Nether/End are rejected for now; physical gates in those dimensions require a separately reviewed native integration.

## Initial balance (physical blocks, not guaranteed ingots)

| Native threat | Additional ore blocks |
|---|---|
| E (1) | None; native resource economy retained |
| D (2) | 6 Argentite |
| C (3) | 4 Argentite, 6 Mithril |
| B (4) | 6 Mithril, 8 Adamantite |
| A (5) | 6 Adamantite, 10 Orichalcum |
| S (6) | 8 Orichalcum, 10 Aetherium |
| SS (7) | 10 Aetherium, 12 Abyssium |
| NATIONAL (8) | 12 Abyssium, 14 Astralite |
| GOD (9) | 12 Astralite, 6 Voidsteel, 2 Primordium |

These provisional budgets do not change the native finite crystal reserve, mining yield, NPC economic simulation, rank labels, XP, gold or boss completion. They do not imply physical SS/NATIONAL/GOD dungeons are already supported. Divine Alloy is never a mining deposit. Ordinary block loot and tool enchantments own physical extraction.

## Placement and persistence

Canonicalize candidate ordering and deduplicate cells, derive a repeatable shuffle from world seed, instance UUID, threat and origin. Require the whole quota before reserving. Check world border/build height, loaded adjacent chunks, approved locations and a narrowly allowed stone substrate. Do not search chunks or replace chests, structures, existing ores or other materials. Record one world-global receipt before block mutation; a partial or repeated invocation must never refill. Preserve unknown/malformed ledger data, reject unreadable files and fail closed at a bounded 65,536-instance capacity. No automatic eviction or reset. This is normal Minecraft SavedData persistence, not a crash-atomic transaction across world chunk files and the ledger. Native generation must retain its own open/close ownership.

Unit tests cover deterministic plans, quotas, duplicate cells and input limits. GameTests exercise compressed NBT receipts, replay/quarantine, denial of overworld placement, actual registered pickaxe tiers and native loot-table results for all nine metal ores including Silk Touch and Fortune. They do not prove that a native gate generates or places the ores; that hook and the non-vanilla dimension placement fixture are pending.

## Native dependency audit

The exact locked Forgeworks 1.0.0 and SLR/Dungeon Expansion binaries were not directly available in the editing environment. The CI audit tool inspects only verified pinned ZIP/JAR metadata, recipe inputs/results and selected public Java signatures. The output is evidence for the next native integration step, not copied donor code or a claim of a working workstation hook. Keep all prototypes creative/command-only until actual gate creation, extraction, save/rejoin, optional-dependency and native crafting acceptance pass.
