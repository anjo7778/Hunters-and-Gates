#!/usr/bin/env python3
"""Require the isolated expansion's exact native cases; never infer success from an exit code."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as ET

REQUIRED_NATIVE = frozenset(name.lower() for name in (
    "nativeEvolutionReceivesActualNativeTrainingWithoutCounterFabrication",
    "nativeEvolutionContinuesEarnedXpAndPreservesDisabledState",
    "nativeEvolutionChangesPhysicalDamageBeyondNativeAttributeClamps",
    "nativeEvolutionMalformedContinuationIsPreservedWithoutReroll",
    "evolutionSettingsPersistExactFlagsAndPreserveUnknownRecords",
    "evolutionCommandsRequireAuthorityAndDoNotChangeOtherWorldSettings",
    "independentOptInAndExistingCrimePolicyAreBothRequired",
    "scheduledMotiveAwareTheftPreservesNativeFundsEvidenceAndRivalryAfterSave",
    "realGuildLeaderCoordinatesOnlyWillingCurrentMembersWithoutConvictingTheGuild",
    "exactPhysicalPairRetainsNativeProtectionAndCancelledHitsHaveNoEvidence",
    "existingCriminalGuildLeaderCanKillARealRivalThroughNativeAiAndDeath",
    "clockCheckpointRetainsFractionEpochAndEcologyAcrossNativeDiskReopen",
    "futureClockPayloadIsPreservedThroughNativeDiskStorage",
    "ownerCommandsDriveRealSlowNativeTicksAndRestoreThePriorProvider",
    "evolvingExceptionalIndividualEarnsOnlyCommittedNativeVictoryAndRetainsIt",
    "boundedCommerceCardTypesRoundTrip",
    "nativeAuthorityRequiresOwnedFragmentAndLaterRealOutcomes",
    "nativeAuthorityPolicyChangesRevokeOnlyConditionalSteps",
    "authorityArchiveRoundTripsAndQuarantinesMalformedGrants",
    "optionalPressureRequiresPaymentAwarenessAndStrengthAndReleasesOnlyItsStatuses",
    "lastReserveUsesRealEnemyInjuryThenPaidBoostAndCostlyNativeRecovery",
    "paidOpposingProjectilesClashAndRealOpposingDomainsContestOnlyTheirOverlap",
    "originalManagedDecisionProvesFatigueAndCannotReuseAPaymentAfterSessionCleanup",
    "twentyActualNativeSprintTicksKeepNormalRateAndFinishTheirOwnController",
    "nativeReplacementRevokesTheOldLeaseEvenForAnIdenticalBurstSize",
    "nativeWaitRejectsANonOwnerWithoutCreatingProgressOrStartingSprint",
    "continuedLessonsKeepNativePaymentProgressAndTheEarnedAdvancedCertificate",
    "continuedMentorshipStillRequiresPolicyResourcesAndExactCanonicalSuperiority",
    "automaticContinuedStudyFindsANewMentorAfterGenuinePaidProgress",
    "adulthoodHistoryOccursOnceAcrossNativeSaveReloadWithoutInventingACareer",
    "countryOffsetsAnnualNoticesAndOpeningWindowsSurviveNativeDiskReopen",
    "unknownCalendarPreferencesRemainVerbatimThroughNativeStorage",
    "actualPhoneCalendarPreservesClockRejectsStaleEditsAndUsesOriginalOwnerCommands",
    "closedCalendarCounterPreservesNativeWalletStockAndWagesBeforeOriginalPurchase",
    "actualLocalDateWaitsForNativeEntrantsAndOriginalEscrowSurvivesDiskReopen",
    "originalReloadAndChangedEpochExcludeHistoricalAnnualDates",
    "nativeMedicalWorkAwardsExactXpAndPersistsItsOwnReplayCheckpoint",
    "disabledAndNeverAdoptedAppointmentsCannotBankSupportXp",
    "onlyUncancelledAttributedRecoveryCanEarnMedicalSupportXp",
    "originalRaidFactsDriveReadOnlyPortalAndPhoneMomentumAcrossNativeDiskReopen",
    "publicTrendReadsPreserveAbsentQuarantinedAndGapHistory",
    "completePhoneProjectionRoundTripsWithNoOptionalLinkage",
    "oversizedRisingComparisonStatusFailsBeforeRecordAllocation",
    "originalDeepSleepKeepsTheLivingTimeProviderAndRealElapsedTicks",
    "ordinaryNativeSprintCannotBeSilencedWithFabricatedMatchingLeaseCounters",
    "nativeProjectileWoundsTeachActualNavigationAndOriginalDiskReprojection",
    "cancelledAbsorbedHiddenFriendlyCreativeAndForgedDamageCannotTeach",
    "nativeObstacleDetoursAndChangedHomeRestrictionBoundEveryLearnedPathNode",
    "prospectiveClinicalQuestPaysCanonicalXpAndSurvivesNativeReloadOnce",
    "disabledAndUnadoptedObjectivesUseTheirOriginalOwnersWithoutBanking",
    "acquiredSystemStoresAndUsesFundedOriginalLotsWithSafeDisableAndEstateRelease",
    "originalPaidLessonsImproveOnlySubsequentLearningAndSurviveNativeDiskReplacement",
    "originalFundsFatigueCompatibilityAndUnknownRawGrowthStillControlTalentAdmission",
    "changingOnlyAnAbsentPlayersNativeLevelCannotChangeTheSameActualPaidLesson",
    "actualUsefulNativeTreatmentsImproveHealingProspectivelyWithoutDuplicateXpOrPresenceRerolls",
    "actualOwnerAdoptsIndependentComponentsAndReopensTheExactNativePolicy",
    "concealmentRequiresEarnedMasteryIndependentPolicyAndOneRealNativePayment",
    "realDamageAndPaidExpressionsEndConcealmentWhileCanceledHitsCannot",
    "actualSprintingAndNativeOwnerTicksRetireTheOriginalConcealmentLease",
    "originalPaidSensingUsesMasteryAndCloseContactCountersThenVeilExpiresOnNativeTicks",
    "paidConcealmentChangesOnlyConsentedPhysicalReadingsAndPreservesPublicRegistration",
    "originalManagedAiPaysFatigueForAnObservedThreatAndCannotBorrowItsOldConcealment",
    "actualOwnerClockCarePauseAndNativeReopenPreserveOriginalAges",
    "adoptedLegacyAdultUsesOriginalNativeVacancyAndKeepsStrictProofThroughDiskReopen",
    "ownerInspectionReadsOnlyAdoptedTalentRatesAndPreservesPublicRegistration",
    "ownerDisciplineInspectionRoundTripsBoundedTypedRates",
    "actualWorkshopHoursDeferNewWorkButPreserveAcceptedNativeCustodyThroughClosing",
    "retiredInstructorPaidLessonKeepsNativeCostsTalentAndRetirementThroughDisk",
    "retiredInstructorAdmissionRejectsNativeCommitmentsAndPolicyChangesImmediately",
    "retiredInstructionOwnerPhoneUsesCurrentRevisionAndIndependentDefault",
    "retiredManagerEarnsActualProceedsAndReopenedOriginalContractRefundsWithoutReplay",
    "retiredManagementAdmissionKeepsNativeCommitmentsOwnersAndOtherServicesSeparate",
    "retiredManagementOwnerPhoneBindsIndependentChoiceToTheCurrentPolicyRevision",
))
REQUIRED_UNIT = frozenset((
    "EvolutionPolicyTest", "EvolutionProgressTest", "NativeEvolutionStateTest",
    "EvolutionCombatMathTest", "EvolutionPresentationTest", "MonsterEvolutionTest",
    "FactionDecisionRulesTest", "CalendarPositionTest", "LivingTimeStateTest",
    "LivingTimeSavedDataTest", "EcologyDayAnchorTest", "TimeSkipGuardTest",
    "AuthorityLedgerTest", "NpcAuthorityTrialsTest", "SupernaturalCombatRulesTest",
    "ManualWaitSavedDataTest", "ManualWaitStateTest", "NativeSprintLeaseTest",
    "NativeRestSavedDataTest", "NativeRestStateTest",
    "SavedPlayerTimeProtectionTest", "StoryTimeProtectionTest",
    "CivilCalendarTest", "OfflineCalendarAdmissionTest", "OfflineCalendarJournalTest",
    "OfflineCalendarAuditStoreTest", "OfflineCalendarBatchTest", "OfflineCalendarBatchProcessTest",
    "OfflineCalendarPlayerProtectionTest", "OfflineCalendarMonsterPlannerTest",
    "OfflineCalendarMonsterBatchOwnerTest", "OfflineCalendarGameplayStoreTest",
    "OfflineCalendarNativeMonsterOwnerTest", "OfflineCalendarTimeOwnersTest", "OfflineCalendarWorldProtectionTest",
    "FactionNativeCompatibilityPluginTest",
    "AcademyQualificationsTest", "LifeStateTest", "LifeStateRetiredTeachingTest", "LifeStateRetiredManagementTest", "FamilyStateTest",
    "CalendarPhoneFormTest", "CalendarInputsTest", "CalendarLocalTimeTest", "CalendarOpeningTest",
    "CalendarPreferencesSavedDataTest", "CalendarPreferencesTest",
    "AnnualTournamentScheduleTest", "TournamentStateTest",
    "NativeMedicalSupportReceiptTest", "NativeMedicalSupportCodecTest",
    "RisingHunterTrendsTest", "PhonePublicTest",
    "MonsterAdaptationTest",
    "NpcSystemPolicyTest", "NativeNpcSystemStateTest", "NativeNpcSystemCodecTest",
    "NpcSystemInventoryRulesTest",
    "NpcTalentsPolicyTest", "NativeDisciplineTalentsTest", "NativeDisciplineCodecTest",
    "CombatFeedbackTimelineTest", "CombatFeedbackSettingsTest",
    "MonsterDifficultyPolicyTest", "ManaConcealmentRulesTest",
    "MonsterCataclysmicCalibrationTest", "CivilAgingStateTest", "CivilAgingLifeTest",
    "EvolutionInspectionLinesTest",
))


def cases(path: Path) -> list[ET.Element]:
    if not path.is_file() or path.stat().st_size > 16_000_000:
        raise ValueError(f"Missing or oversized test report: {path}")
    raw=path.read_bytes()
    if b"<!DOCTYPE" in raw.upper() or b"<!ENTITY" in raw.upper():
        raise ValueError(f"Unexpected XML declarations in {path}")
    root = ET.fromstring(raw)
    result = list(root.iter("testcase"))
    if not result:
        raise ValueError(f"No executed cases in {path}")
    for case in result:
        if case.get("status", "run") not in {"run", "pass", "passed"} or any(case.find(kind) is not None for kind in ("failure", "error", "skipped")):
            raise ValueError(f"Unsuccessful test: {case.get('name')} in {path}")
    for suite in root.iter("testsuite"):
        if any(suite.get(field, "0") != "0" for field in ("failures", "errors", "skipped", "disabled")):
            raise ValueError(f"Unsuccessful suite in {path}")
    return result


def verify_native(path: Path, required: frozenset[str] = REQUIRED_NATIVE) -> int:
    found: dict[str, int] = {}
    executed = cases(path)
    for case in executed:
        name = re.split(r"[.:]", case.get("name", "").lower())[-1]
        found[name] = found.get(name, 0) + 1
    missing = sorted(required - found.keys())
    duplicate = sorted(name for name in required if found.get(name, 0) > 1)
    if missing or duplicate:
        raise ValueError(f"Native gate incomplete: missing={missing}, duplicated={duplicate}")
    return len(executed)


def verify_unit(directory: Path) -> int:
    found: set[str] = set()
    count = 0
    for report in sorted(directory.glob("TEST-*.xml")):
        executed = cases(report)
        count += len(executed)
        found.update(case.get("classname", "").split(".")[-1] for case in executed)
    missing = sorted(REQUIRED_UNIT - found)
    if missing:
        raise ValueError(f"Required unit suites did not execute: {missing}")
    return count


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--native", type=Path, default=Path("addon/build/gametest-world/gametest-results.xml"))
    parser.add_argument("--unit", type=Path, default=Path("addon/build/test-results/test"))
    parser.add_argument("--output", type=Path, default=Path("test-results/infinite-evolution/receipt.json"))
    args = parser.parse_args()
    if not re.fullmatch(r"[0-9a-f]{40}", args.source):
        raise ValueError("An exact source commit is required")
    actual = subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
    if actual != args.source:
        raise ValueError("Verification checkout differs from the requested source")
    source_paths=("addon", "powers", "tools", "tests", ".github/workflows", "asset-library", "pack.lock.json", "manifest.json", "overrides")
    subprocess.run(["git", "diff", "--exit-code", "HEAD", "--", *source_paths], check=True)
    if subprocess.check_output(["git", "ls-files", "--others", "--exclude-standard", "--", *source_paths],text=True).strip():
        raise ValueError("Verification checkout contains untracked source or acceptance inputs")
    native_count = verify_native(args.native)
    unit_count = verify_unit(args.unit)
    receipt = {
        "schema": 1, "source_commit": actual, "result": "passed",
        "scope": "isolated expansion checkpoint; no release, installation, merge, or rendered acceptance",
        "native_cases": native_count, "unit_cases": unit_count,
        "required_native": sorted(REQUIRED_NATIVE), "required_unit_suites": sorted(REQUIRED_UNIT),
        "native_report_sha256": hashlib.sha256(args.native.read_bytes()).hexdigest(),
    }
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(receipt, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(receipt, indent=2))


if __name__ == "__main__":
    main()
