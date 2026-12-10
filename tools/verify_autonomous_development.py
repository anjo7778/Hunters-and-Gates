#!/usr/bin/env python3
"""Exact selected XML and source checks for autonomous city development.

The native groups are separate component processes. Passing them does not
certify generated-world journeys, complete city acceptance, or deployment.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as ET


NEW_NATIVE = (
    "freshautonomouscohortspreservereservationsandlocalsupply",
    "multipledevelopmentreceiptssurvivesavewithoutgrantingotherlots",
    "autonomouscohortrejectsmissingorforeignsupplier",
    "independentcivicfeedsneversharecapacityordamageacrosssites",
    "independentcityconstructionkeepslocaladmissionworkersandcarriedstock",
    "twocityhousingsettlesseparateoriginaldeedswithoutnewresidents",
    "secondcityrepaircollectsandreturnsonlyitsoriginalnativestock",
    "twocityengineersmineindependentfiniteinputsduringthesamenativeticks",
)
REGRESSION_NATIVE = (
    "realdemandfundsattendedconstructionandcannotreplayoroverwrite",
    "paidnativehousecommissionsettlestheexistingdeedwithoutspawningoccupants",
    "attendedbedconsumesonerealinputforbothoriginalnativehalves",
    "foreignbedheadretainsoneinputwithoutfeeorreplacementdemand",
    "largeincidentretainslaternativeclaimsacrossreload",
    "overlappingdamageretainsonependingclaimandallowslaterdamage",
)
GROWTH_NATIVE = (
    "constructionyardskeeplegacygeometryandregionalbindings",
    "appendeddistrictspersistwithoutchangingfrozengenerationorgrantingcompletion",
    "districtownershipcollisionandactualblueprintboundsremainstrict",
    "nativeroadproofandoccupiedlandgatetheexactunfundedreservation",
    "closedcatalogverifieseverynativeconstructionrecipewithoutcreatingstock",
    "completefiniterecipepathsrejectmissingmodifiedandblockedinputs",
    "concreteusesfinitecisternpowderandsavedoriginalsuppliercustody",
    "constructionglassusesrealnativefurnacetimeandfinitefuel",
    "originaldoorupperrepairfeedsfinitenativefurnacewithitslowerhalfintact",
    "civilianownerpaysoriginalhomewallandlockerwithactualcarriedmaterials",
    "changeddeedreturnsoriginalunpaidrepaircargowithouttouchingforeignownerblocks",
    "privatebedmutationretainsnativematerialandchargesnolaboracrossstrictsave",
    "fundednativerepairdeathpublishesonlyitsactuallyrolledbackmaterial",
    "originalannexroadrequiresnativeproofactualcargoandsamecountryrepairinvoice",
    "actualrecipeshortagebuysonlyitsfiniteinputandrejectsstalequotes",
    "existingpublicfreightcarriesoneexactrawinputparcelandcannotunloadearly",
    "commissionedgrowthlotrequiresitssavedroadandrealoriginalresidentarrival",
    "nativeroaddismountretainstheoriginalbodybeforeitssavedgrowthwalkingleg",
    "nativehunterroadtransferkeepsitsoriginalprofilejourneybodyandcarrieditems",
    "fundedconstructionminesoriginalstonewithnativeattendanceandcustody",
    "constructionstonepreservesrecoveryreserveandrejectschangedorforeigndemand",
    "constructiontimberretainshardwarereserveandrejectsstaledemand",
    "constructioncaneharvestusesrealstockandretainsseedreserve",
    "constructionorekeepsfinitecellstoolsandhardwarereserves",
    "simultaneousdistrictdamageretainsbothoriginalcustodiesandpaysonlyactualrepair",
    "paidshoplightingusesoriginalworkermaterialandunchangeddeed",
    "paidshopstorageremainsemptyandpreservesinstallationreceipt",
    "commissioneddamageadmitsregionalsupplyandinvalidatesstalework",
)
GROWTH_JOURNEY = (
    "originalengineerautomaticallyreservesbuildsandopensanadditionalshopfromnewsales",
)
NATIVE_GROUPS = {
    "new_native": NEW_NATIVE,
    "growth_native": GROWTH_NATIVE,
    "regression_native": REGRESSION_NATIVE,
    "optional_absence": NEW_NATIVE[:3] + GROWTH_NATIVE[:3],
    "combined_native": NEW_NATIVE + GROWTH_NATIVE + REGRESSION_NATIVE,
    "growth_journey": GROWTH_JOURNEY,
}
JVM_REQUIRED = {
    "com.huntersandgates.city.ui.CityTerminalDevelopmentRowsTest": (
        "developmentStatusRespectsRowBudgetAndRetainsEveryObservation",
        "networkRowBudgetRemainsStrict",
    ),
    "CityBuildingUpgradeStateTest": (
        "plannedLightingKeepsRetailOpenAndSettlesExistingInvoiceOnlyOnce",
        "paidUpgradeReceiptsSurviveJobCleanupWithoutInventingExternalCredit",
        "changedDeedAndMalformedOrDuplicateUpgradeNeverAuthorizeNewSpend",
    ),
    "MunicipalConstructionOrePolicyTest": (
        "constructionOreCannotExportHardwareInputs",
        "remainingToolUsesProtectExistingRecoveryWithoutGrantingOre",
    ),
    "MunicipalConstructionCanePolicyTest": (
        "repeatedShortagesRetainNineHardwareInputsAndOneSeed",
        "actualSlotStockAndDemandBoundEveryCaneOffer",
    ),
    "MunicipalConstructionTimberPolicyTest": (
        "ongoingDemandCanHarvestAgainAfterEachActualShipment",
        "demandAndRealStockBoundEveryOffer",
    ),
    "MunicipalFreightDispatchOrderTest": (
        "continuouslyEligibleDestinationsRotateAcrossSaveReload",
        "blockedDestinationsAreSkippedAndOnlyOneBookingCanSucceed",
        "absentCursorPreservesLegacySaveAndInvalidValuesAreRejected",
    ),
    "CityDevelopmentSitesStateTest": (
        "independentCitiesRetainBothEscrowsWorkersAndOriginalResidentsAcrossReload",
        "oneHeldOriginDoesNotPreventAnotherCitySettlingAndOccupyingItsOwnDeed",
        "anotherCitysCommissionedShopCannotReserveThisHouseholdsSavings",
        "duplicateProjectsHouseholdsCrossSiteSuppliersAndUnboundedCursorAreRejected",
        "eachCityRetainsItsOwnFiveUtilityObservationsAndRejectsDuplicateLocalKinds",
        "finiteOreReceiptsRemainIndependentAndNeverGrantASecondSupplierAtTheSameSite",
        "absentExtensionsRetainExactLegacyEncoding",
    ),
    "CityDevelopmentStateTest": (
        "constructionEscrowIsExistingMoneyAndSurvivesCodecWithoutCreatingBusiness",
        "mutatedBudgetPrematureCommissioningAndUnsupportedCargoAreRejected",
        "workforceCannotOwnConstructionAndRepairAtTheSameTime",
        "interruptedConstructionRepairsKeepTheirPaidCursorAndCannotMintEscrow",
        "externallyRestoredFinalRepairRetainsAnExactPendingReturnReceipt",
        "refillWorkHasExactPersistenceAndLegacyDefaultsRemainReconstruction",
        "registrationAdmissionRejectsExistingLotsAndFullRegistriesBeforeNewEscrow",
        "pendingProjectsReserveRegistrySlotsWithoutBlockingTheirOwnCommissioning",
    ),
    "CityHousingStateTest": (
        "actualHouseholdSavingsReserveOneHomeWithoutMintingResidentsOrDroppingShop",
        "unfundedOwnedOrChangedHouseholdsCannotCreateDemand",
        "deedSettlementAndActualArrivalWitnessAreSeparateIdentityPreservingCommits",
        "changedPropertyHoldsExistingEscrowAndCannotOverwritePermissions",
        "malformedHouseholdEscrowIdentityAndPrematureCommissioningAreRejected",
        "residentialUtilityObservationRequiresTheNewCommissionedReceipt",
    ),
    "CityGrowthStateTest": (
        "canonicalOrdinalsPreserveTheOriginalPopulatedHouseAndRejectForeignSources",
        "growthProofsBindProjectAndDeedWhileLegacyEncodingStaysOptional",
        "eightCombinedShopAndHouseExtensionsAreOnePerSiteBudgetAcrossReload",
        "twoTenantMovesRebaseOnlyTheKnownGuestDepartureAcrossSave",
        "anExternalOriginVersionChangeStillHoldsTheRemainingOriginalFamily",
    ),
    "CityConstructionWorkStateTest": (
        "eachInterruptedMaterialStageSurvivesWithTheSameOwnerAndNoAccountChange",
        "receiptCannotChangeProjectSupplierBatchCursorOrIdentity",
        "idleWaterOwnershipRetainsNoPhantomProductAndLegacySavesHaveNoExtension",
        "originalRepairReceiptCannotTurnIntoAnotherRecordedBlockOrAnotherJob",
        "everyPaidBlueprintMaterialHasBoundedIntakeAndFreightWithoutOpenCatalogFallback",
    ),
    "CityPropertyRepairFundingTest": (
        "actualOwnerInvoiceIsHeldAcrossCallbackSaveAndPaidToOriginalSupplierOnlyOnce",
        "deedChangeRefundsOriginalPayerAndRestoresTheSameActualCargo",
        "interruptedWriteConsumesOneRealMaterialWithoutInventingLaborOrRefundingAnItem",
        "playerOwnershipDeathRentalAndMissingFundsNeverDebitAConvenientTreasury",
        "callbackOverflowRetainsReservedMoneyAndActualRollbackCargoUntilOriginalRefundFits",
        "malformedInvoiceDuplicateCustodyAndWrongSupplierAreRejectedByTheOriginalCodec",
        "roadInvoiceUsesItsOriginalCountryAndCannotBecomePrivateMoney",
    ),
    "com.huntersandgates.transport.service.GrowthWalkingStateTest": (
        "elapsedTimeAndAFullObservedEstimateCannotFinishAnExpansionWalk",
        "emergencyCopiesKeepNativeArrivalAndClosuresKeepTheOriginalTicket",
        "expansionLinkCannotMasqueradeAsFreightVehicleOrPaidService",
    ),
}
SOURCE_PATHS = (
    "addon/src", "addon/build.gradle", "addon/settings.gradle", "addon/gradle.properties",
    "addon/dependencies.lock.json", "tools", "tests/test_growth_journey_evidence.py",
    "tests/test_development_restart_evidence.py", "tests/test_growth_restart_evidence.py",
    "tests/test_confirmed_cargo_restart_evidence.py",
    ".github/workflows/autonomous-development-completion.yml",
)


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def digest(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def git(repository: Path, *arguments: str) -> str:
    return subprocess.check_output(["git", "-C", str(repository), *arguments], text=True).strip()


def source_manifest(repository: Path, expected_commit: str | None = None) -> dict:
    head = git(repository, "rev-parse", "HEAD")
    require(re.fullmatch(r"[a-f0-9]{40}", head) is not None, "Missing exact source commit")
    dirty = git(repository, "status", "--porcelain=v1", "--untracked-files=no")
    untracked = set(git(repository, "ls-files", "--others", "--exclude-standard", "-z", "--", *SOURCE_PATHS).split("\0")) - {""}
    if expected_commit is not None:
        require(head == expected_commit, "Checkout does not match the expected commit")
        require(not dirty and not untracked, "Source worktree differs from the expected commit")
    paths = set(git(repository, "ls-files", "-z", "--", *SOURCE_PATHS).split("\0")) - {""}
    paths.update(untracked)
    # Include this reader and workflow during local pre-publication verification too.
    paths.update(("tools/verify_autonomous_development.py", SOURCE_PATHS[-1]))
    return {
        "schema": 1, "commit": head, "tree": git(repository, "rev-parse", "HEAD^{tree}"),
        "worktree_clean": not bool(dirty or untracked), "tracked_changes": dirty.splitlines(), "untracked_inputs": sorted(untracked),
        "sha256": {path: digest(repository / path) for path in sorted(paths)},
    }


def passing_cases(path: Path) -> list[ET.Element]:
    root = ET.parse(path).getroot()
    cases = list(root.iter("testcase"))
    require(bool(cases), f"No executed cases in {path}")
    for suite in root.iter("testsuite"):
        if "tests" in suite.attrib:
            require(int(suite.get("tests")) == len(list(suite.iter("testcase"))), f"Incorrect suite case count in {path}")
        for attribute in ("failures", "errors", "skipped", "disabled"):
            require(int(suite.get(attribute, "0")) == 0, f"Nonpassing suite in {path}: {attribute}")
    for case in cases:
        require(bool(case.get("name")), f"Unnamed testcase in {path}")
        require(not any(case.find(tag) is not None for tag in ("failure", "error", "skipped")),
                f"Nonpassing testcase in {path}: {case.get('name')}")
    return cases


def verify(group: str, results: Path) -> dict:
    if group == "jvm":
        paths = sorted(results.glob("TEST-*.xml"))
        require(bool(paths), f"No JVM XML files in {results}")
        cases = [case for path in paths for case in passing_cases(path)]
        identities = [(case.get("classname"), case.get("name")) for case in cases]
        require(len(identities) == len(set(identities)), "Duplicate JVM testcase identities")
        for suite, expected in JVM_REQUIRED.items():
            qualified = suite if "." in suite else "com.huntersandgates.citylife." + suite
            selected = [case.get("name", "").removesuffix("()") for case in cases if case.get("classname") == qualified]
            require(len(selected) == len(expected) and set(selected) == set(expected),
                    f"Missing or unexpected cases in {suite}: {selected}")
    else:
        paths = [results]
        cases = passing_cases(results)
        names = [case.get("name", "").casefold().removeprefix("huntersgates:") for case in cases]
        expected = NATIVE_GROUPS[group]
        require(len(names) == len(expected) and set(names) == set(expected),
                f"Native cases differ: missing={sorted(set(expected)-set(names))}, extra={sorted(set(names)-set(expected))}, count={len(names)}")
    return {"schema": 1, "status": "passed", "group": group, "cases": len(cases),
            "xml_sha256": {str(path): digest(path) for path in paths}}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    selector = commands.add_parser("filter")
    selector.add_argument("group", choices=NATIVE_GROUPS)
    manifest = commands.add_parser("manifest")
    manifest.add_argument("--repository", type=Path, default=Path("."))
    manifest.add_argument("--expected-commit")
    manifest.add_argument("--output", type=Path, required=True)
    check = commands.add_parser("verify")
    check.add_argument("group", choices=("jvm", *NATIVE_GROUPS))
    check.add_argument("--repository", type=Path, default=Path("."))
    check.add_argument("--results", type=Path)
    check.add_argument("--manifest", type=Path)
    check.add_argument("--output", type=Path)
    args = parser.parse_args()
    try:
        if args.command == "filter":
            print(r"^(?:huntersgates:)?(?:" + "|".join(map(re.escape, NATIVE_GROUPS[args.group])) + r")$")
            return
        if args.command == "manifest":
            value = source_manifest(args.repository, args.expected_commit)
        else:
            root = args.repository / "addon/build"
            results = args.results or (root / "test-results/test" if args.group == "jvm" else
                       root / ("gametest-without-society" if args.group == "optional_absence" else "gametest-world") / "gametest-results.xml")
            value = verify(args.group, results)
            if args.manifest:
                before = json.loads(args.manifest.read_text(encoding="utf-8"))
                after = source_manifest(args.repository, before["commit"] if before["worktree_clean"] else None)
                require(before == after, "Source changed between recorded preparation and verification")
                value.update(commit=before["commit"], worktree_clean=before["worktree_clean"], manifest_sha256=digest(args.manifest))
        if args.output:
            args.output.parent.mkdir(parents=True, exist_ok=True)
            args.output.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")
        print(json.dumps({key: value[key] for key in ("status", "group", "cases", "commit", "worktree_clean") if key in value}))
    except (ValueError, OSError, KeyError, ET.ParseError, subprocess.CalledProcessError) as error:
        raise SystemExit(str(error)) from error


if __name__ == "__main__":
    main()
