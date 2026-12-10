from pathlib import Path
import json,sys,xml.etree.ElementTree as E
sys.path.insert(0,str(Path("tools").resolve()))
from verify_monarch_npc_authority import verify_receipt,verify_save,verify_brood_damage
from verify_monarch_authority_expedition import verify_manifest
from verify_monarch_npc_complete import TEST,MANIFEST
stage=Path("work")/sys.argv[1];directory=stage/"native";repository=Path.cwd()
launch=json.loads((stage/"launch.json").read_text());source=launch["source"]
marker=(directory/"fresh-world.marker").read_text().strip()
row=json.loads((directory/"monarch-npc-plague-first-partial-evidence.json").read_text())
verify_receipt(row,marker,source,expected_test=TEST)
verify_save(row,(directory/"npc-plague-after-partial-world-policy.dat").read_bytes(),row["ordered_prefix"]["ordered_paid_outcomes"])
damage=verify_brood_damage(directory,row["ordered_prefix"]["ordered_paid_outcomes"][1])
manifest=verify_manifest(directory,marker,repository,manifest_name=MANIFEST,additional_sources=("addon/src/main/java/com/huntersandgates/equipment/NativeDungeonFootprint.java",),additional_test_classes=("NativeSocietyMonarchNpcTrialPrefixGameTests$PlagueAuthorityFixture.class","NativeSocietyMonarchNpcTrialPrefixGameTests$PlagueCompleteFixture.class"))
result=dict(status="pass",scope="saved_first_partial_inside_failed_combined_journey",source_commit=source,fresh_world_run=marker,partial_earned=True,complete_earned=False,combined_native_case_passed=False,attempt=row["attempt"],actual_brood_damage=damage,native_boss_hits=row["native_boss_hits"],native_boss_damage=row["native_boss_damage"],source_manifest=manifest)
(stage/"independent-first-partial-audit.json").write_text(json.dumps(result,indent=2)+"\n",encoding="utf-8")
print(json.dumps(result,indent=2))
