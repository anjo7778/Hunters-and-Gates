# Native funds collector: focused local tooling qualification

This bundle records **9/9 focused Python checks of the exact embedded funds
collector** in `.github/workflows/modern-world.yml`, Git blob
`f495fd783966d49ecf7370ae989bd74f3d716033`. It qualifies the recorded local
collector behavior. It is not a hosted CI result, a Minecraft test, a new native
funds pass, or acceptance of a complete source tree.

`check_exact_body.py` extracted and executed the complete existing Python body,
including its two-profile loop and retention receipt. The harness required the
exact workflow blob before execution. `exact-embedded-body.py` preserves those
extracted bytes (SHA-256
`b29d256914659fbaa3a4ab14de578bdde4fba7e9eff3695152bdde38b8d1f1ac`).
`review-receipt.json` is the derived result of that local execution; it records
the source identity, limits, per-case observations and retained-byte hashes.
The cases used disposable input directories with the layout recorded in the
receipt.

The first case used the original native command log from the separately
qualified `36cd0064` replay. The collector retained all **21 original observation
lines, 64,412 bytes**, byte-for-byte, with SHA-256
`6f2a26b7b0c8d46e173bc6467bb99590aeebb44c2fe810257e1ffc8a996def7e`.
The original native report, source binding, 846-case result and wallet/escrow
observations remain in the [existing native funds evidence](../phase6-native-weapon-funds-36cd006/README.md).
Those native results are separate from this tooling check. The preceding
combined native funds failure remains unresolved.

## Executed cases

| Input or boundary | Observed behavior |
| --- | --- |
| Original native command log | All 21 original observation lines retained exactly, with no drops |
| Missing source | Explicit absence and zero scanned/retained bytes |
| Explicit unavailable observation | Original `HG_NATIVE_WEAPON_FUNDS_UNAVAILABLE` line retained unchanged |
| Exactly 32,768-byte line | Retained without an oversized-line drop |
| 32,769-byte line followed by a valid line | Oversized line drained and reported; following line retained exactly |
| 65 matching lines | 64 retained; one capacity drop reported |
| 33 matching 8,192-byte lines | 256 KiB retained; one capacity drop reported |
| Complete final line without LF | Original bytes retained without inventing a newline |
| Early original observations followed by a sparse suffix beyond 128 MiB | Original observations retained; scanning stopped at 128 MiB with explicit scan-limit and partial-line flags |

Every case also exercised the absent second-profile source and required an
explicit absence report. The bounds remain 128 MiB scanned, 32 KiB per retained
line, 256 KiB retained and 64 retained lines per profile. The collector remains
observability only; native test, custody, ownership, claim and exact-gold
assertions determine native outcomes.

This new 9-case result is distinct from the earlier 18-case acquisition/tail
collector diagnostic and the 584-test tooling checkpoint. It adds no cases to
either historical count, changes no acceptance rule and launches no JVM.
