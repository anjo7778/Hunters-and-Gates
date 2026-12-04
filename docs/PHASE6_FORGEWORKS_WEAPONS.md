# Expanded native Forgeworks weapon assembly

The Argentite pilot and expanded audit passed CI run 46731216145, including real native matching and assembly, server and rendered-client workflows and packaging. This update extends the mutually exclusive optional Forgeworks recipe format to every registered Phase 6 weapon. Existing material counts and special catalysts remain unchanged; the native route substitutes a ranked Forgeworks handle for the ordinary stick. Six additional recipes use the audited native mana/time scale (C=160, B=320, A=640, S=1280). The previous D pilot costs are retained for now. SS and SSS equipment uses the existing native S handle and tier 6; no unsupported tier 7/8 or duplicate crystal currency.

| Weapon | Handle | Native tier | Mana | Ticks |
|---|---|---:|---:|---:|
| Argentite Sword | D | 2 | 20 | 100 |
| Argentite Dagger | D | 2 | 12 | 70 |
| Mithril Sword | C | 3 | 160 | 160 |
| Adamantite Greatsword | B | 4 | 320 | 320 |
| Orichalcum Runeblade | A | 5 | 640 | 640 |
| Aetherium Blade | S | 6 | 1280 | 1280 |
| Abyssium Reaver | S | 6 | 1280 | 1280 |
| Astralite Edge | S | 6 | 1280 | 1280 |

All assemblies use at most five ingredient entries, consistent with the existing native five-input chestplate recipes. GameTests now exercise all eight routes and every missing-ingredient rejection, rank/time/cost decoding and the actual native assembly result. This is not yet evidence of a timed physical workstation operation or actual mana debit. The six new recipes require independent CI verification. Armor remains on its current prototype crafting route, pending native shaping/lining integration. No changes to gate spawning, NPC equipment selection, releases or pack pins.
