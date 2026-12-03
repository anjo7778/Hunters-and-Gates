# Optional TaCZ compatibility trial

**Not part of the active Hunters & Gates pack or a released dependency.**

Selected candidate: [TaCZ 1.2.0-hotfix for Minecraft 1.21.1 NeoForge](https://modrinth.com/mod/timeless-and-classics-zero/version/tJiZL0He), Modrinth version `tJiZL0He`, upstream source tag [1.2.0-hotfix-neoforge-mc1.21.1](https://github.com/MCModderAnchor/TACZ/tree/1.2.0-hotfix-neoforge-mc1.21.1).
The exact download filename is `tacz-neoforge-1.21.1-1.2.0-hotfix.jar`.
The isolated trial for commit `415f54400cd199d7183365325bace29c5eea8c66` verified the actual
68,558,038-byte candidate and recorded SHA-256
`f07dc9cab8c3baa27bbbb740e38c30512cae38972d5d4792a3c0d21bc82ad601`.
All 506 required tests passed, including the optional pre-hit fixture. See
[run 46990443723](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46990443723).
The trial now requires the same SHA-256, publisher SHA-512, SHA-1 and size.
The newer NPC use implementation needs separate verification; the candidate is not yet a released pack dependency.

## Isolated development verification

Acquire the chosen artifact from the publisher, verify it against the publisher's
version metadata, and establish the artifact SHA-256 independently. Supply the local
path and expected digest explicitly. The Gradle trial requires both and checks the
filename/digest before starting the disposable GameTest world.

```sh
python tools/fetch_addon_dependencies.py --full-pack
cd addon
./gradlew --no-daemon -PfullPackRuntime=true \
  -PtaczRuntimeJar=/path/to/tacz-neoforge-1.21.1-1.2.0-hotfix.jar \
  -PtaczRuntimeSha256=REPLACE_WITH_VERIFIED_SHA256 runGameTestServer
```

The Windows Gradle wrapper is `gradlew.bat`. Use the actual candidate path and a
real 64-hex-character SHA-256. Normal runtime/pack and client-smoke profiles
remain unchanged. This candidate is GameTest-runtime-only; the run uses
`addon/build/gametest-tacz` (or `gametest-tacz-without-society` for the optional
Society-absent trial). No launch-profile directory is changed.

## Contract tested by the new fixture

- With no TaCZ present, no optional listener registration or direct class link.
- With an explicit candidate, the mod must actually load, the listener must
  register, and the actual projectile and four native damage types must exist.
- Posts real TaCZ Pre events constructed from the pinned ABI, checking server
  logical side, classified magical beasts, ordinary targets and awakened /
  unawakened / absent attacker. Verifies native health rejection for the four
  external damage types and conventional projectile attribution through a
  magic-shaped damage source. This does not launch a weapon or claim to test
  native projectile flight, ignition, block interactions or physical combat AI.
- The ordinary attack/mana boundary and classification of additional magical
  monsters remain independent required audits. A generic vanilla monster is not
  considered magical solely because it is hostile.

The upstream `EntityKineticBullet.onHitEntity` publishes its cancellable
`EntityHurtByGunEvent.Pre` before direct-hit effects. The hook is registered at
LOWEST priority and checks logical server side as well as target level.
The existing tagged damage and projectile fallback remains active.

## Remaining acceptance

1. Run the isolated full build and native fixture with the actual candidate;
   preserve reports and exact binary hash.
2. Verify the real in-game damage path and side effects in a disposable world.
   Do not treat a synthetic pre-event as physical gameplay acceptance.
3. Inspect the compatible civilian/NPC owner and actual weapon/animation API
   before connecting police and soldiers to it. Do not overwrite native Hunter
   gear, create infinite ammunition, or claim that cosmetic radios/field packs
   are functional weapons.
4. Obtain the approved immutable dependency pin, run all baseline compatibility
   and rendered checks, then follow the normal release and activation workflow.

## Combined-branch CI trial

`integration/manhwa-city-completion` now runs a dedicated read-only dependency trial on push. `tools/prepare_tacz_trial.py` checks the selected publisher version metadata, exact CDN file and publisher hashes before calculating the explicit trial SHA-256. The receipt and GameTest XML, not the donor JAR, are retained as evidence. This is a verification candidate, not the released dependency lock. A failed or absent runtime trial cannot authorize active-pack inclusion.

## Finalization candidate

The finalization branch `feature/manhwa-native-preflight` now runs the identical isolated native trial with the actual hash-verified optional dependency, and records the source commit/tree. The warehouse view is marked with its original lot UUID only while materialized; capture strips the marker and verifies the native definition as well as the Minecraft registry item. An unrelated replacement is never saved into the original lot or removed just because an old body marker remains. Marked views cannot be listed as separate auction items. Exact-copy legacy development views retain guarded cleanup; unrecognized legacy hands are preserved instead of blindly erased. Added a native registry/identity and NBT round-trip fixture that selects two distinct loaded definitions sharing one item registry type, without initiating combat. This tests the item identity boundary, not physical use, native reloading, finite supplies, or a complete gameplay cycle. Earlier combined 516-test run had three required failures; corrected source remains unverified. No donor JAR, installed pack pin or release change.

## Finite NPC supply integration candidate

The same exact-item market now accepts registered optional native supply stacks and flags them separately from duty equipment. Existing licensed on-duty civilian and awakened professions can fund one compatible supply lot for their already-owned equipment. Purchases use the original NPC wallet and original player-listed stack; an empty market provides no supplies. A loaded NPC with an unused native inventory slot may expose one marked paid stack to the actual NeoForge item-handler capability. The optional game engine retains control of replenishment; no artificial count refills, donor recipes or alternative combat systems are added. Reconcile the remaining exact count to the existing warehouse, clear only matching temporary views on retirement/rejoin, and defer when the registry, inventory, duty authority or compatible stock is unavailable. No native inventory capability is replaced. The new optional GameTest uses actual registered in-game supply items and disposable native Villager/Hunter inventories to check simulation, exact extraction, component preservation and exhaustion. It is an inventory test, not a completed live duty, reload-animation, or end-to-end procurement test. Actual native replenishment and save/reopen need verification on this candidate. The prior exact-source compatibility and pack delivery results do not establish these new behaviors. The optional dependency remains development-only; no main, release or installed pack changes.
