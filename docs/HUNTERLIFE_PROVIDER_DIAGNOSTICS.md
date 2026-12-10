# HunterLife provider-conflict isolation

The isolated native trial on 5c9c03468a5cb4f2272f8430f98f9b124cd8ef93 (run 47696913407)
proved all ten reviewed archives loaded. The same-source baseline passed 1,016 required
tests; ten required tests failed with the full candidate graph. MCA Crime reports
PlayerRevive 2.1.3 as unsupported (ClassNotFoundException). The first-party gameplay
tests must not be removed or weakened. The cause of each failure is not yet proven.

The following profiles omit HunterLife itself and use only exact already-reviewed
archives, with required provider closure checked from the staged metadata before
NeoForge independently validates native dependencies and mixins:

- hunterlife-providers: all nine providers.
- hunterlife-revive: PlayerRevive and CreativeCore.
- hunterlife-mca: MCA Reborn.
- hunterlife-crime: MCA Reborn, MCA Crime, PlayerRevive and CreativeCore.

Each runs the unchanged same-source baseline and full native GameTests, then requires
the existing strict native evidence comparison and exact runtime witnesses. Failure
reports are retained even if the full acceptance step fails. Diagnostic success does
not qualify HunterLife for use, and no profile is permitted to launch a normal game or
change delivery pins. If a subset has an unsatisfied declared dependency, reject it
rather than bypassing that dependency. The combined runtime remains blocked.

Affected original tests: releasinglimiterdisqualifieswithoutuncontestedawards,
civilianviewskeeponeindependentidentityacrossproximityandnativereload,
playerknockoutdoesnotbecomeanassaultordeathreward,
actualfiredispatchrequirespresentfundedfirefighterandpreservesprivateproperty,
godassessmentandopenentrypreserverankwhileunassessedrequestsleaverecordsuntouched,
hiddennativesectionskeepcivilianidentitywithoutallocationorchunkcopy,
staffedequipmentcounterusesonereallocalconsignmentandnativesettlement,
sponsoredciviliantreatmentpaysactualclinicandpreservesevacuation,
rescueusesexactnativecivilianjourneyandsafearrival, and
surrenderusestheactiveboutanddoesnotrefillresources.
