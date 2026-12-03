# Frozen candidate final Python and asset validation

Source commit: `4e9d4b3b40a5f67e2b2f7b45e29544d65e846b58`  
Source tree: `6389cff839cb30979eb8087c48941223183ee7fc`

Both commands ran from `/tmp/phase7-isolated-integration-a74b51486894`:

```sh
python -m unittest discover -s tests -v
python tools/verify_asset_library.py
```

The complete Python suite passed **546 tests**, with **0 failures and 0 errors**,
in **114.860 seconds** (unittest-reported time; process exit 0). The complete
asset verifier passed **706 licensed asset records** and all packaged notices
(process exit 0).

`receipt.json` records exact command arguments, Python executable/version,
commit/tree, UTC timestamps, exit status, result counts, and log hashes.
`input-source-hashes.json` records SHA-256 and byte length for all 125 selected
Python/JSON test and tool inputs plus root and asset manifests.
`tracked-source-tree.txt` records every tracked path and its Git object identity.
The commit/tree, tracked cleanliness, and all 125 input hashes were unchanged
after both runs.

`intermediate-python-before-fixture-correction.log` preserves the earlier
546-case run with one failure in the added synthetic cross-journey control.
The existing filename check rejected its mismatched fixture filename before the
intended native-rarity check. The final frozen source contains the fixture-only
filename correction and all 546 tests pass. The intermediate is not final
candidate acceptance.

These are local Python and asset checks. Native runtime, complete rendered
journeys, direct image review, and release acceptance remain separate gates.
