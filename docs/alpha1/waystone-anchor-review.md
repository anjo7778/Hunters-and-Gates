# Native Waystone anchor review

The actual rendered run `67c9cd6a-9425-4d1d-a936-47cfc646f592`, at source
`9fe79642d6ea0cbe0c9ffab85befdbfe75df7933`, failed at its first native hub
assertion. Its fresh normal seed 9 world had reached the unmodified Association
spawn and the actual generated counter and evaluator passed the readiness check.
This remains a failed rendered run; its single creation screenshot and two world
attestations do not establish gameplay or rendered acceptance.

Read-only decoding of the original saved owners established the failure:

| Original observation | Value |
| --- | --- |
| Plan fingerprint | `825a0347ec9067b676e832818e1fa51c22c733c9f13bb5636d727dfc5f8d9d12` |
| Facility | `f/0/0/association/0` |
| Admitted lower block | `(-193, 72, 92)` |
| Actual upper block | `(-193, 73, 92)` |
| Native registry anchor | `(-193, 73, 92)` |
| Bound native UUID, both block entity UUIDs | `e4f91834-6482-403b-9032-3a65a815b8c1` |
| Native owner, matching plan and facility | `304c0353-139a-3409-84a0-1dc5ed7970e5` |
| Native type and dimension | `waystones:waystone`, `minecraft:overworld` |
| Physical block states | `waystones:waystone`, `half=lower` / `half=upper`, both dry |
| Native visibility | `ACTIVATION` |

The pinned Waystones 21.1.48 `WaystoneBlockEntityBase.onLoad()` assigns its own
position to the shared native record. Both real halves can therefore leave that
record anchored at the upper block. The production adapter already resolves the
actual lower block from the native half property and checks both block entity
identities; it does not rewrite the native record. The rendered fixture still
required the recorded position to equal only the lower block.

The correction applies only to the fixture. It requires the original saved UUID,
both native block entity UUIDs, exact lower and upper blocks and properties,
ordinary valid native type, Overworld, and the deterministic reserved facility
owner on all three native views. Only then may the native recorded anchor equal
either member of that exact admitted pair. An adjacent, foreign, missing,
replaced, or mismatched stone still fails. Each hub records these facts in
`observations.native_hub_<facility>` for independent receipt verification.

Original retained save files were not modified. Their SHA-256 values are:

| Original file | SHA-256 |
| --- | --- |
| `data/waystones.dat` | `31fd42758c628d63a3c55d0dffaf56e492e9765654a9c044672f6fe41b842de8` |
| `data/huntersgates_infrastructure.dat` | `7ad6f1d5b7bbc4fa43272e473f7a108bb32d978d8737ccf322d4499dccf2b97d` |
| `region/r.-1.0.mca` | `424567fbc8e47bf1a8be9ffdc441a152d18c0e8769866db0f8e7de5124591dfc` |

The region record was decoded at chunk `(-13, 5)`, status `minecraft:full`.
The original failed receipt and raw failure framebuffer remain under that run's
`alpha1-client-evidence` directory. A fresh exact-source rendered run is required
after the correction.
