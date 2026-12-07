# Equipment catalog: explicit generic types after hosted compile failure

## Observed failure

[PR #275’s preview seed 9 job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47917725329/job/146972128251) failed in `:compileJava` before Minecraft started. The exact source was synthetic commit `a02ad9f2d08c226729fe9a104ad409bc385e3271`, tree `e2063fb7f05b69accbfc84d0006022ccfe236a56`, from head `f1da3c97f5654db0fe3d074263a22a08d420732b`.

The compiler reported incompatible bounds for `K#1` at `EquipmentMarketValue.java:16`: the map required `String` keys, while `Profile` appeared among inferred lower bounds. There was one compile error, repeated in Gradle’s summary. The independent preview validator was skipped and no native preview evidence was produced. CI configured Java 21 and resolved Eclipse Temurin `21.0.13+2`; the job did not print a direct `javac -version` result.

The 47,637-byte catalog source was unchanged from accepted main `2c716af`, the previous candidate tree `4fe37160`, and this candidate tree. Its original SHA-256 is `9ec386fb4f8dea2d9e1781a948965ee70f0877c1d741ed94d159a0ee87eb842e`. This is an observed type-inference failure; the available evidence does not establish a javac defect.

## Narrow correction

Commit `a5ccfc6fcf2d1273330da62bf3882466ad75b699`, tree `38ff455d1f7ad989dbe00825006f0755abbe8c23`, supplies the already declared map types explicitly:

```java
private static final Map<String,Profile> COMPONENTS=Map.<String,Profile>ofEntries(
```

This is one added and one removed line in one production file. All 393 catalog entry lines remain byte-identical. Removing only `<String,Profile>` recovers the entire original file. Keys, prices, profile values, ordering, immutable factory behavior and duplicate-key rejection are preserved. No native preview condition, deadline or acceptance gate changed. The corrected file SHA-256 is `82321cd59840fb90c47a44f58163190dded8ee7900d0c00f9cdedd3494b96ba3`.

## Exact local validation

Root executed `:compileJava` with the original `-PcityProviderPreview=true -PfullPackRuntime=true -PtransportRuntime=true -PcityPreviewSeed=9` profile on clean `a5ccfc6`. Main incremental compilation and up-to-date reuse were explicitly disabled; the command also disabled the build cache. The real compile task executed and exited 0 between **2026-12-07 21:18:16.042784 and 21:19:10.539578 UTC** (54.496794 seconds), with `BUILD SUCCESSFUL in 54s`. The source remained clean and unchanged afterward.

The local receipt reports `javac 21.0.13.1`, which differs from the CI setup’s resolved Temurin build. This pass demonstrates that the corrected production source compiles in the original preview profile locally. It is not a same-binary reproduction of the original failure and does not qualify native gameplay or a new hosted source.

| Retained evidence | SHA-256 |
|---|---|
| `preview9-explicit-types-reviewed-execution.json` | `73e550f6e3b5f2d07d134e0b2135fe216e5125f7de7eb6ba8e13594223f7f800` |
| `preview9-explicit-types-reviewed.log` (24,442 bytes) | `79513d1a9407e92bdca27a717d77a12dff2b4718063020807996c0b4c29edb4c` |
| `preview9-main-compile-no-incremental.gradle` (178 bytes) | `1494afad12a4ab0ff60a06f1af78f3116f78e81e7a4b6bb89be36ed7410be55d` |

The companion JSON binds the exact job, source, normalized completed CI log, preserved catalog bytes, compile command and local execution receipt. The full acceptance suite, publication and normal schema3 alpha.5 activation remain pending for the final source.
