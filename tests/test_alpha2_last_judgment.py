from pathlib import Path
import json
import shutil
import sys
import tempfile
import unittest

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tools'))
import run_alpha2_last_judgment as runner


class LastJudgmentEvidenceChecks(unittest.TestCase):
    def test_last_judgment_requires_the_original_server_schedule(self):
        profile = runner.PROFILE_PREFIX + ' alpha2=true fresh=true shared=1 ranged=1 mode=LIVING_WORLD seed=9\n'
        clock = 'HG_ALPHA2_SHARED_NATIVE_CLOCK ' + json.dumps({
            'schema': 1, 'scope': 'shared_monarch_entire_native_process',
            'wait_owner': 'net.minecraft.server.MinecraftServer#waitUntilNextTick',
            'tick_rate': 20.0, 'nanoseconds_per_tick': 50000000})
        self.assertEqual('-Palpha2SharedMonarchNativeClock=true', runner.CLOCK_FLAG)
        observed = runner.observe_runtime(profile + clock)
        self.assertEqual(20, observed['original_native_clock']['tick_rate'])
        self.assertFalse(observed['original_profile']['first_job_qualified'])
        for invalid in ('', clock + '\n' + clock, clock.replace('50000000', '1000000'),
                        clock.replace('MinecraftServer', 'GameTestServer'), clock.replace('20.0', '100.0')):
            with self.subTest(invalid=invalid), self.assertRaises(ValueError):
                runner.observe_runtime(profile + invalid)

    def test_every_new_native_component_is_retained_without_replacing_the_original_sans_inventory(self):
        cases,hashes=runner.inventory()
        self.assertEqual(33,len(cases))
        original_cases={
            'actualpaidnativedefeatanddurablereturngrantonlypartialauthority',
            'actualreturnedpartialandpaidnativedungeonachievementsearncompleteauthority',
            'canceledoriginalnativedeathcannotgrantencounterinheritance',
            'copiedchoiceandunfundedbodycannotgrantauthorityeffects',
            'copiedflightshapeandunfundedbodycannotgrantnativeflight',
            'copiedplayercompletionreceiptcannotupgradearealhistoricaljobowner',
            'copiedverdictshapeandunfundedbodycannotspendorkill',
            'dismissedoriginalmanifestationrestorespaidunfiredcharge',
            'earlierpaidchipcannotauthorizeanunpaidplayerfatalhit',
            'originalconfiguredalpha2worldownsthelastjudgmentcomponents',
            'originalhomesurvivesabsentplayerandunloadsafteritsrealreturn',
            'originallowchargeusesactualfasterserverandclientframe',
            'originallowmanifestationpaysdiscountednativedodge',
            'originalpaiddamageaddskarmaonceandsessionretirementremovesit',
            'originalpaidflightusesnativemovementandrenewsbeforerelease',
            'originalpaidjudgechargeactuallydamagesanexposednativebody',
            'originalpaidjudgechargecanbeevadedandretireswithoutarefund',
            'originalpendingreturnreopenssavedunloadedhomeafternativerelogin',
            'postdebitmanifestationdismissalcannotauthorizediscountedmovement',
            'prearenaabandonmentmayretrywithoutresettingtheoriginalsession',
            'protectingnativemanaretiresonlytheoriginalflightpermission',
            'realrenewalprecedesolderpersistentworkusingbonuscapacity',
            'realreserverefusalendsthesourcebeforedependentworkwithoutrefund',
            'retiredoriginalactorsessionreturnswithoutrespawningoraward',
            'unownedlastjudgebodycannotacquireprivateresourceorcastingrights',
        }
        self.assertTrue(original_cases.issubset(set(cases)))
        remaining_originals = {
            'actualnativecompletebeyondanddivinerequirepaidoriginalroomsandreturns',
            'actualreturnedpartialcannotskiptheoriginalcompleteachievements',
            'copiedlatertrialreceiptscannotupgradehistoricalnativejobowner',
            'copiedutilitynamesandunfundedbodycannotcreateaneffect',
            'freemanasenseandeyedismissalpreserveoriginalnativepayment',
            'originalpaideyehasfivefinitevisibleobservationwindows',
            'paidbreakfreereleasesonlyitsoriginalresistedcontrol',
        }
        self.assertEqual(32, len(original_cases | remaining_originals))
        self.assertEqual(original_cases | remaining_originals | {'retiredgasterreportsnopaymentanddoesnotretry'}, set(cases))
        self.assertIn('addon/src/main/java/com/huntersandgates/power/NativeCastCommits.java', hashes)
        self.assertIn('actualpaidnativedefeatanddurablereturngrantonlypartialauthority',cases)
        self.assertIn('earlierpaidchipcannotauthorizeanunpaidplayerfatalhit',cases)
        self.assertIn('realrenewalprecedesolderpersistentworkusingbonuscapacity',cases)
        self.assertIn('addon/src/gameTest/java/com/huntersandgates/test/NativeLastJudgmentFixtures.java',hashes)

    def test_genuine_profile_is_required_without_claiming_a_first_job_or_four_trial_campaign(self):
        original=runner.PROFILE_PREFIX+' alpha2=true fresh=true shared=1 ranged=1 mode=LIVING_WORLD seed=9'
        result=runner.validate_profile(original)
        self.assertTrue(result['historical_job_starting_records'])
        self.assertFalse(result['first_job_qualified']);self.assertFalse(result['four_trial_campaign_qualified'])
        for invalid in ('',original+'\n'+original,original.replace('fresh=true','fresh=false'),
                        original.replace('shared=1','shared=0'),original.replace('ranged=1','ranged=0'),
                        original.replace('mode=LIVING_WORLD','mode=LEGACY'),original.replace('seed=9','seed=0'),
                        original+'\n'+runner.PROFILE_PREFIX+' malformed'):
            with self.subTest(invalid=invalid),self.assertRaises(ValueError):runner.validate_profile(invalid)

    def test_missing_duplicate_failed_or_replaced_xml_case_cannot_be_accepted(self):
        cases=runner.inventory()[0]
        def xml(names,failed=False):
            return ('<testsuite>'+''.join('<testcase name="'+name+'">'+('<failure/>' if failed and i==0 else '')+'</testcase>'
                                         for i,name in enumerate(names))+'</testsuite>').encode()
        self.assertEqual(cases,runner.validate_report(xml(cases),cases,0)['actual_cases'])
        for invalid in (cases[:-1],cases+[cases[0]],['replacement']+cases[1:]):
            with self.assertRaises(ValueError):runner.validate_report(xml(invalid),cases,0)
        with self.assertRaises(ValueError):runner.validate_report(xml(cases,True),cases,0)
        with self.assertRaises(ValueError):runner.validate_report(xml(cases),cases,1)

    def test_deleting_a_holder_or_weakening_the_preserved_sans_inventory_is_rejected(self):
        record=json.loads((ROOT/runner.INVENTORY).read_text())
        with tempfile.TemporaryDirectory() as directory:
            copied=Path(directory)
            paths=set(record['native_holders'])|set(record['supporting_sources'])|{
                str(runner.INVENTORY),record['original_sans_inventory'],runner.original.PROFILE_FILE}
            for path in paths:
                target=copied/path;target.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(ROOT/path,target)
            runner.inventory(copied)
            edited=json.loads(json.dumps(record));removed=next(iter(edited['native_holders']))
            edited['required_case_count']-=len(edited['native_holders'].pop(removed))
            (copied/runner.INVENTORY).write_text(json.dumps(edited))
            with self.assertRaises(ValueError):runner.inventory(copied)
            (copied/runner.INVENTORY).write_text(json.dumps(record))
            (copied/record['original_sans_inventory']).write_text('{}\n')
            with self.assertRaises(ValueError):runner.inventory(copied)


if __name__=='__main__':unittest.main()
