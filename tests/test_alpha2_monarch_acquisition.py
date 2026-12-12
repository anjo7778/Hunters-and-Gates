import json
from pathlib import Path
import sys
import unittest

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tools'))
import run_alpha2_monarch_acquisition as runner
from verify_native_parking_commission import NbtTag


class Alpha2MonarchAcquisitionChecks(unittest.TestCase):
    def policy(self,adopted):
        fields={'schema':NbtTag(3,2 if adopted else 1),'policy_json':NbtTag(8,json.dumps(
            {'monarchs':{'mode':'LIVING_WORLD'}} if adopted else {}))}
        if adopted:
            fields['shared_progression_version']=NbtTag(3,1)
            fields['sans_ranged_version']=NbtTag(3,1)
        return fields

    def test_exact_declared_native_inventory_covers_all_seven_routes_and_both_profiles(self):
        cases,hashes=runner.inventory()
        self.assertEqual([13,4],[len(cases[phase]) for phase in runner.PHASES])
        self.assertEqual(17,len(set(cases[runner.PHASES[0]]+cases[runner.PHASES[1]])))
        self.assertEqual({
            'addon/src/gameTest/java/com/huntersandgates/test/Alpha2NativeMonarchClaimsGameTests.java',
            'addon/src/gameTest/java/com/huntersandgates/test/MonarchVesselSelectionGameTests.java',
            'addon/src/gameTest/java/com/huntersandgates/test/Alpha2JudgmentAdmissionGameTests.java',
            'addon/src/gameTest/java/com/huntersandgates/test/Alpha2ConfiguredMonarchAdmissionGameTests.java',
            'profiles/alpha2-age-of-monarchs/overrides/config/huntersgates-release.toml',
            'addon/src/gameTest/java/com/huntersandgates/test/mixin/Alpha2MonarchAdmissionWorldMixin.java',
            'addon/src/gameTest/resources/huntersgates.game_test.diagnostic.mixins.json',
            'addon/src/gameTest/resources/META-INF/neoforge.mods.toml',
            'addon/build.gradle',
        },set(hashes))
        for label in ('ironbody','plague','creation','void'):
            self.assertTrue(any(name.startswith(label+'selection') for name in cases[runner.PHASES[0]]))

    def test_saved_native_versions_and_mode_must_match_the_actual_phase(self):
        self.assertEqual('LEGACY',runner.validate_policy(self.policy(False),runner.PHASES[0])['monarch_mode'])
        self.assertEqual('LIVING_WORLD',runner.validate_policy(self.policy(True),runner.PHASES[1])['monarch_mode'])
        for phase,opposite in ((runner.PHASES[0],True),(runner.PHASES[1],False)):
            with self.assertRaises(ValueError):runner.validate_policy(self.policy(opposite),phase)
        for field in ('schema','shared_progression_version','sans_ranged_version'):
            for value in (NbtTag(8,'1'),NbtTag(3,999)):
                invalid=self.policy(True);invalid[field]=value
                with self.assertRaises(ValueError):runner.validate_policy(invalid,runner.PHASES[1])
        invalid=self.policy(True);invalid['policy_json']=NbtTag(8,json.dumps({'monarchs':{'mode':'LEGACY'}}))
        with self.assertRaises(ValueError):runner.validate_policy(invalid,runner.PHASES[1])

    def test_profile_claim_requires_one_exact_original_native_observation(self):
        line='HG_ALPHA2_MONARCH_ADMISSION_PROFILE alpha2=true fresh=true shared=1 ranged=1 mode=LIVING_WORLD'
        self.assertFalse(runner.validate_profile(line)['new_acquisition_qualified'])
        for invalid in ('',line+'\n'+line,line.replace('fresh=true','fresh=false'),line.replace('ranged=1','ranged=0'),
                        line.replace('alpha2=true','alpha2=false'),line.replace('LIVING_WORLD','LEGACY')):
            with self.assertRaises(ValueError):runner.validate_profile(invalid)

    def test_native_report_cannot_substitute_legacy_cases_for_configured_profile_checks(self):
        required=runner.inventory()[0][runner.PHASES[1]]
        def report(names):return ('<testsuite>'+''.join('<testcase name="'+name+'"/>' for name in names)+'</testsuite>').encode()
        self.assertEqual(required,runner.validate_report(report(required),required,0)['actual_cases'])
        for actual in (required[:-1],required+[required[0]],['another_case']+required[1:]):
            with self.assertRaises(ValueError):runner.validate_report(report(actual),required,0)
        with self.assertRaises(ValueError):runner.validate_report(report(required),required,1)

    def test_native_comment_rewrite_requires_exact_original_backup_and_unchanged_profile(self):
        source=b'# reviewed source\nprofile = "alpha2-age-of-monarchs-v1"\n'
        active=b'# native comments normalized\nprofile = "alpha2-age-of-monarchs-v1"\n'
        self.assertFalse(runner.validate_release_configuration(source,source,None)['native_comment_normalization_observed'])
        self.assertTrue(runner.validate_release_configuration(active,source,source)['native_comment_normalization_observed'])
        for current,backup in ((active,None),(active,b'different original bytes'),
                               (active.replace(b'alpha2-age-of-monarchs-v1',b'legacy'),source),
                               (active+b'allow_everything = true\n',source),(b'profile = [',source)):
            with self.assertRaises(ValueError):runner.validate_release_configuration(current,source,backup)


if __name__=='__main__':unittest.main()
