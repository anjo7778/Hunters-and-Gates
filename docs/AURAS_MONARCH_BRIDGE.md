# Native Auras and contributed Monarch identities

This optional presentation adapter connects actual contributed Monarch Vessel
identities to the existing SLR Auras palettes. Native SLR continues to own Vessel
registration, selection, claims, Job Change, System access and progression. Native
Auras continues to own its key, on/off state, packets, tracking synchronization,
particles, flame geometry, eyes and glow. No donor archive is changed.

The implementation and focused harness are present in the continuation source.
Native and rendered acceptance of that source is pending; the published
pre-bridge checkpoint and older runtime receipts do not qualify this adapter.

## Identity and style contract

The stable ids come from the owning Monarch implementation, PR 242 at
`4ae967c2d72f0db68938d8d6cb4f699caed622e5`, specifically `MonarchRoster` and
`MonarchVessels`. These are explicit presentation choices using the donor's
existing presets:

| Actual contributed Vessel id | Native palette | Presentation choice |
| --- | --- | --- |
| `huntersgates:soul_warden` | `BLUE` | Blue soul light |
| `huntersgates:plague` | `BLOOD` | Dark red and black infection |
| `huntersgates:iron_body` | `WHITE` | Pale metallic light |
| `huntersgates:creation` | `YELLOW` | Golden creation light |
| `huntersgates:void` | `PURPLE` | Purple spatial light |

The seven native palettes do not include green or arbitrary RGB registration.
The Plague choice is the existing dark `BLOOD` preset, not a newly registered
green palette. This adapter does not add colors or claim that every Monarch has
a unique new mesh.

`MonarchAuraBridge` reads the actual `VesselRegistry.of(entity)` result and
requires the same registered object, a contributed rather than legacy Vessel,
`MONARCH` kind, and one exact id from the table. Display names, selected families,
authority-labelled abilities, arbitrary tags, unknown ids and unregistered ids
cannot establish that identity. Native Ashborn, Antares, Sillad, Rakan and all
other original identities keep their original palette selection. Switching
ordinary powers does not replace the actual native Monarch identity.

Only Soul Warden is registered in the compatibility source before the separate
Monarch lane is integrated. The other four entries remain dormant unless their
owning code registers and awards those actual Vessels. The adapter does not
import, register, award or simulate them. A complete runtime claim for all five
requires qualification against that final integrated source.

## Exact optional boundary

Both archives must match their reviewed advertised version, filename, size and
SHA-256 before the mixin can apply:

| Provider | Internal version | Archive | Bytes | SHA-256 |
| --- | --- | --- | ---: | --- |
| `slr_aura` | `1.2.3` | `SLR Aura - 1.0.0.jar` | 56,503 | `4cf324ace098537f1f46a3502c580760efe27913a539d75fb88a77c3f313a84e` |
| `sololeveling` | `1.3.3` | `SLR1.3.3.jar` | 42,573,194 | `06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb` |

`SlrAuraPins.supported()` also requires the plugin's actual post-application
witness for the exact palette injection. Changed or absent providers leave the
native paths untouched. The common bridge does not import a physical-client
class or require an optional donor class at linkage time.

The one injection changes the return value of
`SlrVesselLookup.palette(Entity)` only for a verified identity. The automatic
lookup is below the native `forceColor` choice, so a forced native color still
wins. Native `smokeColor` continues to choose either the matched color or its
own forced preset.

## Input, synchronization and cleanup

The real native key calls `resolveOwnPalette`, sends the original
`AuraToggleC2SPayload`, and leaves `AuraTracker` to broadcast its original
palette ordinal to the player and tracking players. There is no new packet,
family projection, persistent aura record or second on/off controller.

A client observer retains one local player/level and its previous effective
color. When a mapped identity's effective color changes while its native aura
is already on, it calls the public native `resyncOwnColor`. It never calls that
method to enable an inactive aura. It also reads the exact native `predictedOn`
boolean: native visibility may briefly retain the previous server-on state
after the user presses the key to turn off, and that pending off request must
not be undone by a color refresh. Both observations remain owned by Auras.

The observer runs after native input, sends nothing for unchanged colors, and
keeps ordinary unmapped changes with the original implementation. Player or
level replacement and logout discard the local observation; a dead/removed
player sends no refresh. Pause suspends refresh without losing the previous
color. Respawn, tracking and logout packets retain their native owners.

Native flames and smoke retain their own bounded particle lifetimes. Existing
particles finish with their original colors as newly emitted particles use the
updated palette. The donor's native key is not an awakening or custom Monarch
entitlement gate; mapping presentation does not add or bypass such a gate.

## Qualification and native limitations

Pure controls cover the exact mapping contract, native/unknown/near-match
rejection, changed same-size archive bytes, archive identity mismatches, and
local refresh decisions. They do not establish gameplay or rendering success.

The prepared focused harness targets the actual registered Soul Warden. It
discloses its synthetic native eligibility and trial certificate, then uses the
real guarded Job Change selection owner. Its intended gate includes the actual
donor lookup and key, original server synchronization, forced RED flames with
WHITE smoke, restored AUTO/MATCH_AURA behavior, a real save/rejoin, and exact
restoration of its prepared native state and claim ledger. It does not claim an
earned unlock or a runtime result for the four absent contributed Monarchs.

The AUTO transition specifically tests the automatic observer: after witnessing
an active RED server state and a released native key, the fixture only changes
the original in-memory config values. NeoForge's `ConfigValue.set` does not
write the file or fire the reload event. The fixture sends no new key input or
explicit resync, and requires the native server tracker to remain active and
become BLUE. This distinguishes the observer's synchronization from a local
palette change. A successful receipt would qualify this effective-config
transition only; actual identity changes, death and respawn refresh remain
separate lifecycle coverage.

Every focused capture requires the claimed player's native flame vertices in
that frame and native smoke after its actual superclass draw. The smoke
observer reads the original inherited particle alpha without changing it and
counts only finite opacity greater than `0.01`; the receipt retains the measured
minimum. Original native palettes, geometry and framebuffer capture remain in
use. These observation hooks exist only in the disposable focused test mod.

Native and rendered execution of these new gates remains pending. The original
complete native and rendered profiles still apply, and historical Auras
receipts do not qualify this adapter or its new focused harness.

The inspected original `HunterMonarchAuraRenderer` uses one client scoreboard
team named `slraura_monarch` for every glowing player and changes that team's
color while iterating players. Different native palettes therefore do not
establish independently colored multiplayer outlines. Individual flames,
smoke and eyes read per-player palettes. This adapter does not change that
original team behavior or claim it is fixed; a dedicated multiplayer outline
change would need its own verification.

Pack activation, release and integration of the separate Monarch implementation
remain separate from this isolated adapter and its qualification.
