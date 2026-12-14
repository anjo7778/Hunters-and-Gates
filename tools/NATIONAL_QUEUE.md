# National generation comparison queue

These offline Python 3.12 tools select reviewed tests and coordinate local bookkeeping. No commands, Git actions, network calls, builds, runner events or credential operations are executed. Run the following offline checks from the repository root.

```text
python -B -m unittest discover -s tests -p "test_national*.py" -v
python -B tools/national_selector.py
python -B tools/national_queue.py <private-absolute-path> init
python -B tools/national_queue.py <private-absolute-path> status
```

Use one private, new database file outside the checkout on a local disk with SQLite locking and journaling. The directory must exist. Keep the database, any journal files, snapshots and results out of the repository. The selector reads one bounded UTF-8 JSON document from stdin. Its optional `--manual` mode emits inert command text for separate operator review. Do not execute a JSON response.

## Reviewed source contracts

The pilot at `3c17461109f2cae5f35ec67484b7a94af60ecc83` has tree `c27793dc387d250543d3f6559c67a62db5270c7e`. It is Linux-only. Its startup driver defaults to national and accepts explicit `--plan national` and `--plan control`. The profile compares one country with five planned sites to eight countries with 32 sites using the same patched pilot at Mercator 1:30. The original unchanged eight-country baseline is a separate source. Record admitted sites and physical construction independently. Example selector request for three separate Linux benchmark assignments in sequence follows.

```json
{
  "version": 1,
  "queue": [
    {"project":"3c17461109f2cae5f35ec67484b7a94af60ecc83","profile":"startup","runner":"linux","country_plan":"national"},
    {"project":"3c17461109f2cae5f35ec67484b7a94af60ecc83","profile":"startup","runner":"linux","country_plan":"control"},
    {"project":"f15ede0061a672205d768b631e796af0a00b14b9","profile":"startup","runner":"linux","country_plan":"control"}
  ],
  "windows": null
}
```

The two historical pins in the selector support only the control plan. Linux supports startup and a focused construction component. Use a fresh, separate Ubuntu 24.04 checkout per entry, Python 3.12, Temurin 21 and a clean Sablednah/CityWorld-ReForged at `96353dc12247ed15cefcc4385f59e9b03e29149c` in `work/vendor-research/cityworld`. Keep the 60-minute hosted limit and native gates. The pilot workflow has no plan input. These are component reproductions, not a hosted workflow dispatcher. The unchanged public workflow's branch conditions widen historical runs. A successful fresh component cannot establish warm-cache or reopen performance. Both historical readers lack schema 4 support. The pilot reader supports schema 4 but still requires real native proof.

Private Windows supports only the original f15ede0061 construction control. With `runner` set to `windows`, or `auto` selecting both platforms for that control, supply the Windows preflight object in place of null. Provide exactly `testing_main` = `318a27096985967af9583df4c8b701d6fc3617f6`, `slot` = `idle`, `free_b_bytes` as a measured integer at least 30 GiB, and `fresh_job_path` = true. Check local jobs, remote runs and pending jobs for the shared private group. The private workflow has no inputs and requires a stable trusted main. A precheck alone cannot make a branch-based dispatch atomic. Recheck the resulting revision and source independently. Never pass a private command through public CI. The CI environment check is an extra guard only.

## State transitions

Use the same database path throughout. Only `init` creates a queue. Save the instance and revision separately. `status` replays its validated event history. For each change, call `python -B tools/national_queue.py <private-absolute-path> ACTION` with stdin JSON `{"revision":"<last reviewed revision>","data":{...}}`. Stale writes or denied requests return 2. Inspect status before any further action.

| ACTION | Contents of data |
| --- | --- |
| enqueue | Complete selector request including one to four ordered waves. No manual commands are saved. |
| claim | `{"id":"<entry id>","preflight":"idle"}` for Linux. Use a newly checked Windows preflight object instead of the string for Windows. |
| lost | `{"id":"<claimed entry id>"}` keeps the slot quarantined when its owner is unavailable. |
| finish | `{"id":"<claimed or lost entry id>","stopped":true,"outcome":"failed","evidence_sha256":"<64 lowercase hex>"}` after actual exit and preservation. Allowed outcomes are passed, failed and abandoned. |

Claim reserves one bookkeeping slot for one runner. Work is FIFO per platform. Concurrent Linux and Windows assignments within a wave are independent. Later waves wait for all earlier entries in that batch to be archived. A failed earlier wave is preserved and does not automatically launch anything. Claiming subsequent work still requires an explicit operator decision. Keep receipts for original failures, logs, cache state, timing, source and independent checks. Outcome and archive digest are operator attestations. The queue does not validate qualification or inspect the archive.

The comparison supports at most nine distinct entries and 36 transitions. Entries remain unique by runner, source, profile and plan even after failure, loss or archival. No automatic retry, expiry, erasure or reassignment is available. Use status after process loss. A claim continues to exclude other work after restart. Reconcile actual activity and archival before finish. Missing, corrupted or replaced databases require external reconciliation. Never create a replacement merely to free a slot.

A revision is a stale-write guard and corruption check. It cannot authenticate a database or detect offline rollback to a previous complete copy by itself. Keep the last reviewed receipt separately and use only one trusted local database. The queue cannot observe other databases, machines, live runners or external jobs. Real slot checks and launch authorization remain separate.
