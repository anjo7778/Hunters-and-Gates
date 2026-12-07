# Citylife native transport profile isolation

The optional-city existing-world isolation job in run 47919400899 (job 146977998206, source 4bea7cd) executed `./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true :runGameTestServer`. Its linkage step reported `pack-cities-no-transport-society-legacy-city-provider-no-tacz`. The final native process reported 21 required failures. Nineteen are exactly the native Automobility-dependent Citylife cases below, each failing with a missing AutomobileEntity class in that intentionally transport-absent profile.

| Holder | Required full-profile cases |
| --- | ---: |
| NativeSocietyRoadArrivalGameTests | 5 |
| NativeSocietyRoadBoardingGameTests | 9 |
| NativeSocietyRoadFinalApproachGameTests | 3 |
| NativeSocietyRoadRestoredGenerationGameTests | 1 |
| NativeSocietyHousingJourneyGameTests | 1 |

The source-set boundary now explicitly excludes these five holders when and only when transportRuntime is false, following the existing NativeTransport exclusion. The separate withoutSociety exclusion remains unchanged. A new check in the existing verifyGameTestRuntimeIsolation task requires all five holders in Society+transport profiles, and none in the corresponding absent profiles. Walking, housing-policy, construction, repair, water and all other original tests keep their current selection contracts. The 19 original case bodies, deadlines, assertions, and full-provider acceptance inventory are unchanged. This does not excuse a missing Automobility class when transport is enabled.

The two other failures in the cited native run are the unrelated HOME lifecycle case and the native Tanker money-conservation assertion. They are not addressed here and must not be counted as corrected. Other prior failed or incomplete runs retain their original status. No production code or dependency pins change.

Qualification commands, in addon/, using the existing pinned dependencies:
- `./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true :compileGameTestJava :verifyGameTestRuntimeIsolation :runGameTestServer`
- `./gradlew --no-daemon -PfullPackRuntime=true -PcityProviderPreview=true -PtransportRuntime=true :compileGameTestJava :verifyGameTestRuntimeIsolation :runGameTestServer`
- The unchanged optional Society-absent lane must also pass its isolation and native gates.

The cumulative supplier successor stays separate from the active Citylife branch and from queued exact-source supplier qualification. These changes are source-reviewed only until the real Gradle/native profile runs finish.
