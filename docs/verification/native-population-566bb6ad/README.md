# Original native population search: failed fresh scene

The fresh dedicated process on exact source
`566bb6adee544ca299ce3bc405b7acd26c047c76` **failed before commissioning**.
It found no eligible local HouseLot / civic government building / workshop
cluster within the declared bounded metadata search. No native population
or commuting pass is claimed, and this failure did not qualify a reopen.

The frozen source combines integrated production
`d39e8a49eea4a9d5265d1245f40e7f0d1acf7137` with the read-only population
brain/path diagnostic commit. The complete source manifest binds that exact
source, compiled classes, original pinned runtime artifacts and generator
configuration. The fixture used the unchanged seed 9 provider settings.

## What the original process actually observed

Process `704`, session `8b094cb7-066e-4b18-ab63-d89fc729435c`, completed its
single cold read-only check: observing unavailable HOME/POLICE premises did
not request chunks. It then searched original planned metadata with the
existing `nearestCity` API, radius 4096 and 120-second budget, followed by
`findLots`, radius 1536, maximum 512 matching lots and 90-second budget.

That search returned nine `HouseLot` candidates and 41 retail
`StoreBuildingLot` candidates, with zero government candidates satisfying the
original allowed-interior predicate. The failure report preserves every
returned original lot's chunk, type, nature fraction, street level and
interior label. It preserves the exact exception and the original empty
CityLife projection as well.

No fixture neighborhood was declared or loaded after that selection, no
furniture was placed, no properties or households were registered, and no
worker was employed, published, moved or paid. Both the fresh and stopped
reports explicitly say `failed`. The Gradle launcher exited normally after
the proof recorded its failure; its zero process exit is not a passing
population result.

## Interpretation and follow-up boundary

The original search predicate admitted government lots only when their
reported interior was exactly `City hall` or `Courthouse`. Consequently this
report's zero civic count does not inventory every government lot or prove
that none exists elsewhere.

Read-only inspection of the pinned original CityWorld classes subsequently
confirmed that `GovernmentBuildingLot` reports exactly `City hall`,
`Courthouse` or `School`; the original API forwards that description without
relabeling. Its lot search walks complete 10-by-10 PlatMap rings, respects the
supplied result limit, and may return partial coverage after the time budget.
That API possibility does not explain this particular failure: the original
server's `Done` log is at 20:21:32 and the failed report was written at
20:21:39, so this fixture did not exhaust the 90-second search budget.

The actual vanilla-terrain preset's two districts produce a city-site radius
of 160 blocks. The original vanilla shape selector permits municipal contexts
only for particular 160-block PlatMap centers in an outer urban band, followed
by its original random selection. Some accepted city sites therefore have no
municipal context. A different original accepted city site must be observed
before a viable civic/home edge can be claimed. Follow-up instrumentation
retains unfiltered government metadata while preserving the allowed-interior
selection, physical admission rules and local walking limit.

This attempt provides no evidence about native walking or vanilla villager
brain interference: it stopped before any worker existed. No change to
worker behavior, provider eligibility, native building identity or generation
settings was justified by this result.

## Invocation and retained files

The original pinned JDK 21.0.13, Gradle 9.2.1 and ModDevGradle binary CI path
were used with the normal verified assets and unchanged full-pack overrides.
Only the Gradle orchestration heap was limited to 512 MiB; the declared
native server heap remained 3 GiB. The fresh invocation completed in 2m47s.

```text
GITHUB_SHA=566bb6adee544ca299ce3bc405b7acd26c047c76
--no-daemon --console=plain --max-workers=2
-PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true
-PcityProviderPreview=true -Dorg.gradle.jvmargs=-Xmx512m
-PcityPreviewRun=population-01
runCityPopulationNative
```

The exact three reports, full compressed log, complete compressed source
manifest and original small provider binding are retained here with
`sha256.json`. The untouched failed world and original Society primary remain
in the isolated `addon/build/city-population-native-population-01` run
directory. The source manifest describes the tested source; this evidence
commit does not retroactively change that source identity.
