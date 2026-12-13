# Offline save preservation rehearsal v1

Roadmap §3.1.5 requires an explicit decision before any conversion. Alpha 2
stays new-world-only. This check observes byte preservation on a disposable
fixture before a rollback copy is opened. It cannot approve a release,
authorize migration or restoration, switch profiles or launch anything.

## Synthetic test

Run from the repository root with Python 3.11+ on a local volume that allows
hard links and native file locking.

```sh
python -B -m unittest discover -s tests -p test_alpha21_save_preflight.py -v
python -B -m unittest discover -s tests -p test_world_backup.py -v
```

The synthetic test exercises the actual backup writer and verifier. It creates
three independent directories in temporary storage. It also retains a damaged
working copy during the test, confirms that the damaged player file blocks
the check, and compares a separately restored copy with the untouched original.
Only selected header fields are represented. Opaque sentinels stand in for
other owners. These fixtures cannot be used as playable worlds.

## Observation contract

Only use explicitly approved, disposable fixture evidence. Keep Minecraft and
all other writers stopped. The checker accepts these positional arguments.

```sh
python -B tools/alpha21_save_preflight.py STOPPED_SOURCE VERIFIED_ARCHIVE UNOPENED_ROLLBACK alpha1-awakening-v1 TRUSTED_MANIFEST_SHA256
```

- The source retains its original session.lock. The checker takes the existing
  nonblocking world_backup lock without creating or writing the lock file.
- VERIFIED_ARCHIVE is the output of world_backup.py create. Preserve its
  manifest.json SHA-256 independently when the reviewed backup is first
  verified. Supply that original lowercase digest. Recomputing a new pin
  from the archive under inspection defeats the provenance check.
- UNOPENED_ROLLBACK is a fresh independent copy of VERIFIED_ARCHIVE/world.
  Never restore over the source or failed trial. A lock in this directory,
  hard links, nested trees, symbolic links and reparse points are refused.
  Verify before any startup writes. External aliases, bind mounts, concurrent
  writers and malicious live directory swaps are outside this offline model.
- The checker rehashes whole trees, including empty directories, unknown files,
  recovery copies, player files, stats, server configuration, dimensions and
  world owners. It excludes only the source's transient root lock. ACLs,
  timestamps, alternate streams, external profile configuration, mod binaries
  and data outside the world need separate custody.
- v1 checks initialized Minecraft 1.21.1 DataVersion 3955, exact schema-1
  Awakening marker, primary power-policy schema 1 before shared progression
  and ranged adoption, and known settings and Authority version headers. If
  present, marker and policy recovery records must also fit this scope.
  A player primary or embedded player is required. An explicit
  `legacy-unmarked` expectation requires both marker files to be absent.
  This records absence only. Establish original legacy provenance separately.
  Missing primaries, future headers, ambiguous records and already-adopted
  policies stop the rehearsal. Leave them intact for native owner review.
- An exit of zero means `preservation_bytes_verified` only. Record schema 1
  always reports migration, profile switch, restore authorization and native
  compatibility as false. Any error, missing receipt or unknown schema blocks
  further qualification. A manifest can establish equality with a pinned
  snapshot even when the original snapshot already contained corruption.

## Separate acceptance still required

Alpha1Profile, Alpha1Policy, SaveCheckpointGuard, PowerPolicySavedData,
AuthorityLedgerCodec and native player persistence remain authoritative.
SharedProgressionAdoption and RangedKitAdoption are separate offline actions.
This tool never invokes them. The ecology migration workflow covers only
its historical aliases.

Before considering any upgrade, authenticate independently sourced Alpha 1
and legacy worlds, exact original packs, providers, profile settings and
external state. Reopen a dedicated rollback copy with its **original** pack
and verify the same identities and native inventory, rank, stats, XP,
class, Monarch, Authority, return/reward receipts, ownership and guilds after
restart. Include integrated and dedicated saves, offline characters,
malformed input, interrupted trials and rejoin. Compare the original and
archive again. Reopen and progression are native tests. The preflight reads
selected version headers and cannot validate inner owner semantics or prevent
reward replay. Any future migration needs its own explicit version route,
native codec checks, independent interruption proof and user authorization.

## Optional native player audit

Append `--player-checkpoints` to the same offline command for a pinned, pre-adoption SLR fixture. This extra check runs inside the same source lock, after independent byte comparison, with a final comparison after inspection. It reads at most 1,024 player files totalling at most 256 MiB compressed and 32 MiB expanded per player. A larger or unfamiliar batch remains unverified.

The reader checks the exact native UUID against each primary and previous filename, the player data version, inventory slot uniqueness, item quantities, finite nonnegative native fields and the presence of the Vessel identity field. A previous checkpoint can contain earlier progression. The integrated owner's current inventory, attachments and persisted player data must agree with the corresponding current player file. A discrepancy, including evidence of a later stage payment in a supposedly earlier profile, stops this rehearsal for investigation. Never copy one side over the other to resolve a mismatch.

On the two stopped pre-adoption Job controls from bfeddd733 and 96d614a12 the original, pinned archive and restored copies each agreed on all 68 files. Each archive had one current and one previous native player file. Both passed the extra audit. Paired integrated coverage here is synthetic only. Exact byte agreement protects opaque content but cannot prove that the next build will interpret it correctly. This command performs no launch, repair, conversion, rollback or migration authorization.
