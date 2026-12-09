# Original livestock retirement across two native processes

**Passed at exact source `005fb13544fb863a969135554950bb41fa6add3c` on
9 December 2026.** The actual first native process reached the completed Food
retirement barrier and exited with code 73. A second normal dedicated process
reopened the untouched original world, canceled the retired cow's real disk
join, loaded all 23 original survivors, denied one actual retry of the paid
job, and completed normal save/shutdown with exit code 0. The independent
checker passed on the original output and again on the compact retained copy.

This is one prospective livestock custody component boundary:
`retired_food_before_entity_save`, under scope
`optional_food_absent_custody_component`. It is not a completed regional
economy, a generated freight journey, a birth or legacy-migration process cut,
an interrupted-file-write test, or a hardware power-loss guarantee. The exact
profile is:

```text
pack-cities-transport-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz
```

## Original observed result

| Observation | Retained result |
| --- | --- |
| Host | Passed; exact committed source and canonical prepared launch inputs. |
| First process | PID 49; intended exit 73; no timeout; 36.865 seconds. |
| Second process | PID 129; normal exit 0; no timeout; 41.487 seconds. |
| Native XML | Exactly one required resume test; no failure, error or skip. |
| Scene | Original operator commission and complete 19-site plan at `(4096, 192, 4096)`; same 56 distinct explicit chunk tickets in both processes. |
| Original grant | Eight land animals and sixteen fish; no replacement founding on resume. |
| Retired cow | `497e7e40-3b02-48ee-a3fd-112a8f0fd95f`. |
| Saved old section / live move | Old chunk `(259, 256)`; same live body moved to `(258, 256)` within its original premises before retirement. |
| Actual stale disk join | One event at native tick 214; `loaded_from_disk=true`, `canceled=true`; body absent from native registration. |
| Original surviving joins | 23 distinct original disk-loaded UUIDs: two cows, three chickens, two pigs, eight cod and eight salmon. |
| Original job retry | One actual native attempt; zero successes; original herd-harvest reservation remains pending. |
| Output and money | Zero beef and leather; original total money remains 67,560 and producer balance remains 2,992. |
| Original clocks | Full checkpoint native time 124; cut time 125; second process boots at saved time 124 and normally stops at 265. Domain time follows `4100 → 4200 → 4300`. |
| Cleanup | Fixture tickets released; actual runner forced-chunk cleanup observed; stopped owner healthy with unchanged roster and pending job. |

The original receipts are available directly as
[host-result.json](host-result.json),
[livestock-fault-result.json](livestock-fault-result.json),
[livestock-resume-result.json](livestock-resume-result.json),
[livestock-resume-stopped.json](livestock-resume-stopped.json), and
[gametest-results.xml](gametest-results.xml). The first process deliberately
records `passed=false`: a reached interruption boundary alone does not pass
the pair. [qualification.json](qualification.json) is the original host's
derived full-checker output, retained without modification.

The cut saves the original Food roster retirement before output credit while
the older native entity section still contains that cow. Neither process nor
the host restores a copied owner or body. The second process's native join
hook rejects the actual old body using the original cold-loaded roster.
The unresolved job cannot consume the remaining two breeding cows or credit
output. This preserves conservative loss semantics: the animal remains spent
and no compensating meat, refund or replacement grant appears.

## Independent checks performed during retention

The full `tools/verify_food_livestock_restart.py` checker returned
`qualified=true` for the original host output. The actual frozen prepared
checkout was then rechecked, including all **3,463 source files, 5,826 compiled
or resource files, and 15 native runtime jars**. Its manifest hash is
`3a5054949b81ac12e0321b6503238f0742690381a814d9257c39361b5abf939d`.
The actual frozen checkout was clean at the executed source. These are live
byte checks performed during this review; compiled classes and runtime jars
are represented by their complete original manifest and are not duplicated
in this evidence bundle.

The three original stock entries were additionally decoded directly from the
retained native `.mca` files. Before restart they contain exactly the 24
original founder identities, including the retired cow. The final normal-stop
files contain exactly the 23 original survivors and no retired cow. Both sets
retain their original site assignments and species. The actual stopped world
files still matched the final receipt's hashes during this independent check.

The original Food primary, typed native schema 3 rosters, pending job and
accounts were checked against the receipts. The complete economic snapshots
match the precisely derived original scheduler and citizen routine changes.
The full typed `level.dat` comparison permits only the dedicated loader's
`Data.LastPlayed` update; the original world clock, seed and all other fields
remain exact. The original launch arguments, process identities, sequential
host lifetimes, logs, native XML and normal-stop binding are all included in
the full replay.

[independent-review.json](independent-review.json) is explicitly a derived
review record, not an additional native receipt.
[replay-check.json](replay-check.json) records the successful replay of this
retained archive without starting Minecraft.

Dedicated-profile compilation and preparation at this same source passed in
33.174 seconds. The original receipt is [preparation.json](preparation.json)
and the original log is [preparation.log.gz](preparation.log.gz). The
[checker control log](checker-controls.log.gz) records all 30 focused Python
controls passing at this source. Those controls validate acceptance logic;
they are separate from the actual two-process native pass. The earlier
[ordinary build](../regional-build-e0b17f3/README.md) and
[failed first attempt](../livestock-restart-e0b17f3-failed/README.md) have their
own evidence and are not duplicated here.

## Compact original files

[original-evidence.tar.gz](original-evidence.tar.gz) contains 40 exact original
files, totaling 7,225,550 bytes before compression. Its SHA-256 is
`1784c36beaa0db1c2c88d06c50114d99b40bfa6bfe1eedece1b9e66efa2d958b`.
The archive preserves the original checker layout:

- The complete `prepared-source.json`, `host-result.json`, original
  `qualification.json` and three canonical launch-argument files.
- The case directory's marker, complete fault and resume logs, all three
  native receipts, actual XML, fixture NBT, both Food primaries, and original
  and post-startup level files.
- All eleven declared original interrupted files and all eleven declared
  final files, including Food, world-clock, forced-chunk, physical-region and
  entity-region bytes. These directories are observations, not recovery
  sources.

The archive contains the exact declared native evidence, not a full saved
world. The five incidental empty server configuration/cache JSON files are
omitted because they are not acceptance inputs. The full native process logs
are also available directly as
[fault-console.log.gz](fault-console.log.gz) and
[resume-console.log.gz](resume-console.log.gz).

[original-file-manifest.json](original-file-manifest.json) records each
original archive member's size and SHA-256.
[compressed-log-manifest.json](compressed-log-manifest.json) records original
uncompressed log hashes. [SHA256SUMS](SHA256SUMS) covers the retained bundle.
Compression changes no original member bytes: tar entries are sorted and use
fixed mode `0644`, zero timestamps, zero uid/gid and empty owner names; the
gzip timestamp is zero and its filename is empty.

## Reproduce the evidence check without a JVM

From the repository root, run:

```bash
python docs/verification/livestock-restart-005fb13/verify_retained.py
```

The helper validates the bundle and original member checksums, extracts only
into a temporary directory, checks the exact original checker dependency
hashes, invokes the complete original verifier, and repeats the additional
three-entry native identity check. It does not start Java, modify a world or
turn a stored observation into a production owner.

If the current repository's checker source has subsequently changed, use a
checkout containing the exact checker bytes from the executed source:

```bash
python docs/verification/livestock-restart-005fb13/verify_retained.py \
  --checkout /absolute/path/to/checkout-at-005fb135
```

To keep a newly extracted evidence tree for inspection, provide a path that
does not already exist:

```bash
python docs/verification/livestock-restart-005fb13/verify_retained.py \
  --extract-to /absolute/path/to/new-livestock-evidence

python tools/verify_food_livestock_restart.py \
  /absolute/path/to/new-livestock-evidence/host-result.json \
  --source 005fb13544fb863a969135554950bb41fa6add3c
```

While the original prepared checkout is still available, its source, compiled
outputs and runtime jars can also be rehashed rather than relying only on the
retained manifest and review record:

```bash
python docs/verification/livestock-restart-005fb13/verify_retained.py \
  --prepared-checkout /absolute/path/to/original-prepared-checkout
```

These commands reproduce the evidence review, not the native execution.
[The profile guide](../../native-food-livestock-restart.md) gives the exact
preparation and host commands for a new fresh process pair. A later source or
different runtime requires its own execution evidence; this retained pass
does not qualify it automatically.
