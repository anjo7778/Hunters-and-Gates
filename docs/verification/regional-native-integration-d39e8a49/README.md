# Integrated ordinary verification at d39e8a49

The full original ordinary build passed on clean source `d39e8a49eea4a9d5265d1245f40e7f0d1acf7137`: **1,635 JUnit tests across 334 test classes, with zero failures, errors or skips**. The source revision and working tree remained unchanged for the entire 73.372-second invocation.

The invocation compiled all production Java, the complete original GameTest Java set, the actual CityWorld provider, the storefront/workshop/population profiles and the regional Food profile. It then executed the original full ordinary `test` task. The complete 334 XML reports and full Gradle output are retained; these are not selected passing cases.

```text
compileJava compileGameTestJava compileCityProviderJava
compileCityStorefrontTestJava compileCityRegionalFoodTestJava test
```

The exact local command is in `command.json`. The original pinned JDK 21, Gradle 9.2.1, NeoForge 21.1.259 and ModDev's existing `CI=true` binary pipeline were used with full-pack, city, transport and provider flags. Original dependency verification and source isolation checks remained enabled. This build used the repository's ordinary Gradle heap and two workers. The complete source/resource hashes and original prepared runtime hashes are in `source-manifest.json.gz`.

This source includes physical home/police/workshop admission, original household founding, local native commuting and hiring, native producer checkpoint corrections, reserved receiver restoration, the receiver biography primary barrier before cargo reservation, and the separate native profiles. Ordinary success establishes compilation and original domain regression coverage. It is not an execution of those dedicated native profiles.

Later incident/tow checkpoint and roadside-dispatch changes require their own source-scoped verification. The independent native Food producer and workshop process results retain their own exact source manifests; none is relabeled as a run of this commit.
