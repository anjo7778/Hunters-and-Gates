# Unified gameplay candidate: 0.6.0-alpha.5

This directory prepares the ordinary **schema-3** installation for the combined
alpha.5 source. It is inactive. The addon size and SHA-256 remain null until the
immutable public release is available and independently authenticated.

## Complete installation

The candidate preserves every third-party artifact and override hash from the
alpha.4 food/Credits definition: thirteen CurseForge artifacts, twelve reviewed
external runtimes and one first-party addon, for **26 artifacts** in total.
The only planned artifact change is the Hunters & Gates addon version.

The external runtimes retain the original Automobility compatibility patch,
Simple Planes, Lightman's Currency and all nine food content/dependency records.
The existing country, Lost Cities and transport setup remains the selected
world-generation profile. Native staff code, corresponding source and license
remain bundled inside the addon. No separate staff archive is added.

The optional native city-provider pilot has its own schema-4 definition and
delivery requirements. This schema-3 installation does not select that profile
or imply that the independent full city overhaul is finished.

## Existing worlds and currency

The three currency configuration files are copied byte for byte from the
reviewed alpha.4 candidate. Their hashes and the six inherited root override
hashes are unchanged. Automatic coin issuance remains disabled. Configuration
defaults to `preserve`: existing unmarked worlds retain their native public Gold
wallet, marked worlds retain their persisted currency authority, and a genuinely
new world can explicitly select Classic Gold or Credits. Existing balances and
pending payments are not converted.

Alpha.5 includes the monster-society schema-12 migration. The final source must
pass the original combined acceptance gates plus the separate Linux/Windows
legacy-save migration and stopped-world backup checks. Those native checks use
disposable fixture worlds containing the genuine historical schema-10 and
schema-11 payloads; they do not establish compatibility with an unobserved user
world. Follow the verified offline-backup procedure in
[system integration](../../SYSTEM_INTEGRATION_STABILITY.md#offline-backup-before-migration)
before using a candidate on a copy of an existing world. A downgrade is not a
supported recovery operation.

## Publication and activation

Test Studio **0.5.3 or newer** supports this existing schema-3 food/Credits
delivery. The separately published
[Studio 0.5.4](https://github.com/anjo7778/Minecraft-Test-Studio/releases/tag/v0.5.4)
is compatible with that delivery protocol; the optional schema-4 pilot requires
its own later launcher qualification.

Complete the following steps for the final exact source:

1. Obtain complete same-attempt Powers and independent SLR gameplay acceptance
   receipts, plus the matching compatibility receipt. Require all 35 original
   Powers execution leaves and all 11 original SLR leaves, including the added
   native migration checks. Authenticate the three original receipt archives
   against the reviewed base, head, checkout, tree and PR, then run
   `tools/integration_receipts.py` with `--powers`, `--slr` and `--compatibility`.
   Preserve every native, rendered, payment, optional-mod, Windows and restart
   requirement. Require the separate packaged-provider qualification and the
   supplemental ten-case five-Monarch/two-provider Aura matrix; neither replaces
   the original SLR gates.
2. Review live main and release refs, preserve any running publisher's source
   equality guard, and merge only the accepted source. Publish the new immutable
   `huntersgates-v0.6.0-alpha.5` release from that main tree.
3. Download and authenticate the real public JAR, its sole addon identity,
   source/tag, byte size and SHA-256. Fill the two null fields only from those
   public bytes, never from a local development build.
4. Require the installed 26-artifact pack to pass actual server boot, ticking,
   save and reopen, plus Windows installation, update, rollback,
   resynchronization and repair.
5. Promote the accepted manifest, lock and three currency overrides through the
   separate activation PR. Retain the actual source, publication and delivery
   evidence there. A passing activation does not establish synchronization on
   the user's computer.

`activation.json` records the exact inherited definition and lock provenance,
expected artifact counts, unchanged active definition hashes and remaining
steps. This directory supplies preparation, not acceptance or activation.
