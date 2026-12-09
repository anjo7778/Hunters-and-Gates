# Integrated ordinary verification at 519d94a6

The complete original ordinary build passed on clean source `519d94a66655aab29e683e1ab9d0841e3ba2b618`: **1,667 JUnit tests across 337 classes, with zero failures, errors or skips**. The exact source and working tree remained unchanged throughout the 50.720-second invocation. Every original XML result and the full Gradle log are retained.

The invocation compiled production Java, the complete GameTest source set, the actual CityWorld provider, the storefront/workshop/population profiles, and the regional Food profile, then ran the full original `test` task:

```text
compileJava compileGameTestJava compileCityProviderJava
compileCityStorefrontTestJava compileCityRegionalFoodTestJava test
```

This includes all earlier roadside response and receiver/recovery lifecycle changes, the actual-destruction guard, original native checkpoint marker and cold join wiring, final cancellation retry and stale-trip snapshot preservation, nine pure native-NBT controls, and fifteen original-owner authorization controls. The owner controls cover the separately decoded Food, CityLife and Transport owners at each materialized/cancelled interruption cut, native trip consistency, conflicts, malformed/foreign bodies, incident/receipt mismatches, orphan-marker cleanup and read-only ownership.

## Preserved integration failure and correction

The preceding original full-suite invocation at `ac3b5831e0a74b0efe96431eeacf69fe1961abf4` compiled successfully but failed all fifteen new owner controls: loading the native adapter also linked the optional Automobile class, which is absent from the unchanged ordinary test runtime. The full failure log, original command/counts and failing-class XML are retained in `prior-linkage-failure`. That invocation is not a pass.

The correction extracts the same read-only predicates and shared receipt/ticket/attachment readers into the package-private `RegionalRecoveryCheckpoint`. Both native public entry points delegate to that production helper, and the ordinary tests call it directly. Exact original NBT keys and checks remain unchanged. No optional runtime jar was added to the ordinary test task; Gradle configuration, dependencies, test gates and acceptance deadlines were unchanged. The full rerun above establishes ordinary-runtime compatibility instead of relying on the earlier focused native-classpath invocation.

## Reproduction and scope

`command.json` records the exact original pinned JDK 21, Gradle 9.2.1, NeoForge 21.1.259 and ModDev CI-binary invocation with full-pack, city, transport and provider flags. The orchestration heap was 512 MiB with two workers. The source manifest identifies every original source/resource hash and all 28 independently rehashed runtime artifacts.

This is full ordinary regression coverage and native API compilation. It does not establish a driven regional route, actual generated population commute, native collision, police attendance, funded tow or cold-process cargo delivery. Actual native body, producer and workshop invocations retain their own source-specific evidence.
