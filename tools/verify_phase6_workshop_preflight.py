"""Diagnostic-only exact-source workshop verification; never release acceptance."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
TEST_ROOT = Path("addon/src/gameTest/java/com/huntersandgates/test")
REQUIRED = {
    "SocietyWireGameTests": (
        "nativeWorkshopActivationHonorsDefaultsAndOptOut",
    ),
    "NativeManaAnvilGameTests": (
        "nativeTwoSlotAnvilProducesSwordAndInfusedArmor",
        "nativeWorkshopIsolationRejectsSharedPylonNetwork",
        "nativeAnvilManufacturesVoidsteelSaber",
        "nativeAnvilManufacturesPrimordiumGreatblade",
        "nativeAnvilManufacturesRegenerationRing",
        "nativeAnvilManufacturesUniqueAegisPrecursor",
        "nativeDonorAnvilAssemblesCrystalAlloySword",
        "nativeDonorAnvilAssemblesPackedCrystalAlloyBow",
    ),
    "NativeForgePowerGameTests": ("nativePylonPowersRealTimedForgeAlloying",),
    "GateDepositGameTests": (
        "depositReceiptsSurviveCompressedSaveAndDenyDuplicateClaims",
        "exactConfirmedOreCellsPersistWithoutGrantingLegacyOrReplay",
    ),
    "NativeSocietyCommerceGameTests": (
        "cachedNativeWorkshopHandlersObeySavedStockReservation",
        "nativeWorkshopCheckpointCollectsAndReopensRealStation",
        "nativeWorkshopConsumesOneOwnedCrystalAndRecoversFuelWitness",
        "npcRecoveryArtifactsDebitRealOwnedLotAndShareSavedFamilyDeadline",
        "npcSoulAnchorPaysForOneNativeFatalHitWard",
        "npcNavigationJumpUsesOriginalAccessoryAndNativeVelocity",
        "npcNightVisionPaysOnlyForActualDarkApproachingNativeThreat",
        "autonomousRefiningLocksActualMaterialAndFuelUntilCompletedNativeWork",
        "autonomousRefiningConsumesOneUnitFromMultistackOwnedLots",
    ),
    "NativeSocietyWorkshopCityGameTests": (
        "assignedPublicCityWorkshopFurnishesRealNativePairOnlyOnce",
    ),
    "NativeSocietyWorkshopSchedulerGameTests": (
        "autonomousCityWorkshopCompletesPaidStockThroughRealNativeTicks",
    ),
    "NativeSocietyGatePreparationGameTests": (
        "nativePreparedGateEntrySurvivesActualOverworldBiomePoll",
        "invalidatedNativeEntryTokenCannotRetainPreparedDungeonState",
    ),
    "NativeLevelCapGameTests": (
        "newNativeWorldRulesDefaultToUnlimitedPlayerLevels",
        "explicitNativeLevelCapsSurviveCompressedSaveAndReload",
    ),
    "NativeSocietyExpandedWeaponGameTests": (
        "nativeFighterUsesPaidWornBattleaxeWithoutReplacingItsCustody",
        "nativeFighterUsesPaidWornXGradeBattleaxeWithoutRankGrant",
        "nativeTankerUsesPaidWornBattleaxeWithoutReplacingItsCustody",
        "nativeTankerUsesPaidWornXGradeBattleaxeWithoutRankGrant",
        "paidExpandedMeleeOwnershipPreservesUnsupportedNativeLoadouts",
    ),
    "NativeSocietyExpandedMeleeGameTests": (
        "nativeFighterUsesPaidWornPolearmThroughNativeMelee",
        "nativeFighterUsesPaidWornHighPolearmWithoutRankGrant",
        "nativeTankerUsesPaidWornPolearmThroughNativeMelee",
        "nativeTankerUsesPaidWornHighPolearmWithoutRankGrant",
        "nativeFighterUsesPaidWornKatanaThroughNativeMelee",
        "nativeFighterUsesPaidWornHighKatanaWithoutRankGrant",
        "nativeTankerUsesPaidWornKatanaThroughNativeMelee",
        "nativeTankerUsesPaidWornHighKatanaWithoutRankGrant",
        "nativeFighterUsesPaidWornMaceThroughNativeMelee",
        "nativeFighterUsesPaidWornWarhammerWithoutRankGrant",
        "nativeTankerUsesPaidWornMaceThroughNativeMelee",
        "nativeTankerUsesPaidWornWarhammerWithoutRankGrant",
    ),
    "TournamentExpandedWeaponGameTests": (
        "expandedBattleaxesKeepNativeDivisionCapsAndResources",
        "expandedPolearmsKeepNativeDivisionCapsAndResources",
        "expandedKatanasKeepNativeDivisionCapsAndResources",
        "expandedBluntWeaponsKeepNativeDivisionCapsAndResources",
        "paidExpandedMeleeReinforcementRetainsCapsAndExactCosts",
        "expandedMeleeRejectsUnreviewedEnhancementsAndSpecialFamilies",
    ),
    "NativeSocietyExceptionalObjectiveGameTests": (
        "exceptionalIndividualPursuesObservedThreatThroughRealNativeCombatAndReload",
    ),
    "NativeSocietyMaterialResearchGameTests": (
        "paidMaterialAssayConsumesOriginalsAndArchivesOnceAfterNativeWork",
        "unfundedCancelledAndInvalidRecipeAssaysPreserveOriginalCustody",
        "privateResearchArchiveMigratesClearsAndQuarantinesDuplicateOrForeignReceipts",
    ),
    "UniqueAegisGameTests": ("worldUniqueAegisHasOneIdentityAndGuardedPaidTokenTransitions",),
}


def methods(root: Path) -> list[str]:
    """Fail before launch if a mandatory source method has disappeared."""
    expected = []
    for suite, names in REQUIRED.items():
        source = (root / TEST_ROOT / (suite + ".java")).read_text(encoding="utf-8")
        declared = re.findall(r"@GameTest\s*\([^)]*\)\s*public\s+static\s+void\s+(\w+)\(", source)
        for name in names:
            if declared.count(name) != 1:
                raise ValueError("Missing or duplicate required native test: " + name)
            expected.append(name.lower())
    if len(expected) != len(set(expected)):
        raise ValueError("Duplicate required native method")
    return sorted(expected)


MAX_FILTER_LENGTH = 4096


def diagnostic_filter(expected: list[str]) -> str:
    if not expected or len(expected) != len(set(expected)):
        raise ValueError("Missing or duplicate diagnostic method")
    expression = "(?:^|[.:])(?:" + "|".join(map(re.escape, expected)) + ")$"
    if len(expression) > MAX_FILTER_LENGTH:
        raise ValueError("Required native diagnostic selection exceeds test-mod filter limit")
    return expression


def verify_report(path: Path, expected: list[str]) -> dict:
    if path.stat().st_size > 16 * 1024 * 1024:
        raise ValueError("Oversized native diagnostic report")
    document = ET.parse(path).getroot()
    cases: dict[str, list[bool]] = {}
    for case in document.iter("testcase"):
        name = case.get("name", "")
        passed = (case.get("classname", "").startswith("huntersgates:")
                  and case.get("status", "run") in {"run", "pass", "passed"}
                  and all(case.find(tag) is None for tag in ("failure", "error", "skipped")))
        cases.setdefault(name, []).append(passed)
    missing = sorted(set(expected) - set(cases))
    unexpected = sorted(set(cases) - set(expected))
    failed = sorted(name for name in expected if name in cases and cases[name] != [True])
    return {"scope": "diagnostic_workshop_only", "release_acceptance": False,
            "status": "pass" if not (missing or unexpected or failed) else "fail",
            "expected": len(expected), "passed": sum(cases.get(name) == [True] for name in expected),
            "missing": missing, "unexpected": unexpected, "failed_or_duplicate": failed}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--filter", action="store_true")
    parser.add_argument("--report", type=Path)
    parser.add_argument("--source")
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    expected = methods(ROOT)
    if args.filter:
        print(diagnostic_filter(expected))
        return
    if not args.report or not args.source or not args.output:
        parser.error("Report, exact source commit and output are required")
    actual = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    if actual != args.source:
        raise ValueError("Workshop diagnostic checkout is not the requested source")
    result = verify_report(args.report, expected)
    result["source_commit"] = actual
    result["methods"] = expected
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))
    if result["status"] != "pass":
        raise SystemExit(1)


if __name__ == "__main__":
    main()
