# Original native workshop: fresh process and cold reopen

Both phases passed on exact source `510f23ece1e9b097ce5727df2c02ea2722e3b659`.
The source manifest binds the original sources, compiled main/provider/probe
classes, and pinned runtime artifacts. No original dependency, acceptance gate,
timeout, generator setting, or native station check was relaxed.

## Executed scene and observations

The dedicated server generated the declared 49-chunk neighborhood with the
original pinned CityWorld provider, seed 9. The fixture placed a crafting
table, furnace and anvil into three existing empty, supported ground-floor
cells in an actual `StoreBuildingLot`; production registration made no block
writes. The detailed placement and observed physical fingerprints are in the
fresh report.

The fresh process (`133`, session
`8e0e992c-b305-444f-a73a-997e516451f0`) passed 15 checks. These cover loaded-only
observation, permission checks, read-only inspection, real workstation
qualification, the original `WORKSHOP`/`ENGINEER` business account, conserved
money, exact registration replay, and denial of an attempt to reclassify an
existing shop. The original schema-1 shop row remained byte-for-byte intact
when the qualified workshop appended a schema-2 entry to the same physical
registry. Removing the anvil or blocking all of its walking approaches held
readiness; exact physical restoration restored readiness without replacing
the original owner. Furnace `LIT` changes did not change station identity.

The second normal dedicated process (`134`, session
`f8260a42-c462-48c6-ac06-d11117613ba5`) passed six cold-reopen checks. It restored
the original CityLife state before fixture chunk loading, re-observed the
same stations and mixed classifications after loading, and preserved original
stock, cash, physical blocks, receipts and the base infrastructure primary
file on command replay. Both stopped-process reports passed. The whole
Society save may advance unrelated original services; the compared CityLife
projection is retained verbatim in each stopped report.

This proof establishes workshop commissioning, physical operational holds and
owner persistence. It does not establish automatic population provisioning,
regional delivery, industrial throughput, native police response or an actual
vehicle recovery. Those use separate native scenes.

## Invocation

From `addon/`, both phases used the original pinned JDK 21.0.13, Gradle 9.2.1,
ModDevGradle binary CI mode, verified asset task, original pack overrides,
full-pack/city/transport/provider flags, and two workers. The local launcher
also supplied the environment's proxy and trust store. The only resource
override was the Gradle orchestration heap, reduced to 512 MiB; the declared
native server heap remained 3 GiB.

```text
GITHUB_SHA=510f23ece1e9b097ce5727df2c02ea2722e3b659
--no-daemon --console=plain --max-workers=2
-PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true
-PcityProviderPreview=true -Dorg.gradle.jvmargs=-Xmx512m
-PcityPreviewRun=workshop-02
runCityWorkshopNative
runCityWorkshopNativeReopen
```

The two tasks ran in separate invocations. Fresh completed in 2m38s and reopen
in 1m51s. The generated world and complete original Society saves remain in
the isolated run directory `addon/build/city-workshop-native-workshop-02`.
The source manifest, four result reports, full compressed logs and exact
small original physical owner files are retained here with `sha256.json`.

The first disposable launch (`workshop-01`) compiled successfully and reached
initial native world preparation, then its Gradle daemon disappeared before
the probe started. It produced no passing report. Its full log is retained as
`initial-startup-failure.log.gz`; daemon disappearance alone did not establish
an out-of-memory diagnosis. The failed world was preserved and a distinct
fresh directory was used for the successful run.
