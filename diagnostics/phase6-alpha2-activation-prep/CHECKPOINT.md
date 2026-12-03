# Activation preparation reconciled to active alpha.1

At this checkpoint main is `c5a29912ba7190cb4eb03986d059df53b72979d3`.
PR #198 changes only the two active definitions to the published alpha.1 pin.
The baseline copies and incomplete draft now retain those exact active bytes;
the ten CF records, six overrides and delivery helper hashes remain unchanged.
The actual alpha.2 release pin is still unavailable. No incomplete definition
has been applied, installed or qualified. The finalizer still refuses stale
baseline bytes and requires the real published alpha.2 JAR/hash/size.

The earlier recovery record below is historical. Its frozen alpha.7 baseline,
README and provenance are preserved in parent `4809ae39`; this new checkpoint
updates them deliberately after the independently read main activation.

## Earlier recovery record

# Incomplete activation preparation recovery checkpoint

This directory preserves an offline preparation snapshot after the local
environment reset. It is not the active pack definition and is not an accepted
or installable alpha.2 candidate. The original alpha.7 first-party pin remains;
the actual published alpha.2 JAR hash and byte size are still required.

The seven prepared text files were recovered exactly from retained session
storage. The two baseline definitions, six override files and two delivery
helpers were fetched again from their immutable source commits and matched to
their previously recorded hashes. See `recovery-checkpoint.json`.

The original `README.md` and `provenance.json` remain byte-identical to that
preparation. Their statements about untouched remote refs describe the initial
local-only preparation. This diagnostic branch now preserves that snapshot;
it does not apply the incomplete patch to the repository-root pack definition.
Do not treat preservation of these files as authorization or evidence to
activate the pack before a real release and its required delivery gates.

The finalizer was not executed. No guessed release bytes, installed profile,
server boot, release, delivery acceptance, or completed Phase 6 claim is made.
