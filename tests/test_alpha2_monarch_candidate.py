from pathlib import Path
import sys
import unittest
import uuid
import gzip
import struct
import tempfile

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tools'))
import run_alpha2_monarch_candidate as runner


class Alpha2MonarchCandidateChecks(unittest.TestCase):
    def test_distinct_paid_elite_body_must_match_the_only_disk_victory(self):
        from verify_native_parking_commission import NbtTag as T
        from copy import deepcopy
        def token(text):return T(11,list(struct.unpack('>4i',uuid.UUID(text).bytes)))
        paths=[dict(identity=k,owner=str(uuid.uuid4())) for k in runner.EXPECTED]
        def blank(owner,name):
            return T(10,dict(owner=token(owner),monarch=T(8,name),registration=token(str(uuid.uuid4())),
                              gates=T(10,{}),elites=T(10,{}),apex=T(10,{})))
        rows={p['owner']+'/'+p['identity']:blank(p['owner'],p['identity']) for p in paths}
        owner,key,body=[str(uuid.uuid4()) for _ in range(3)]
        name=owner+'/iron_body'
        rows[name]=blank(owner,'iron_body')
        rows[name].value.update(registration=token(key),elites=T(10,{'0':token(body)}))
        line=f'HG_ALPHA21_ELITE owner={owner} registration={key} target={body} cost=200 hp=100 rejoin=true'
        def check(text,source):return runner.checked_encounters(text,{'independent_monarch_evidence_v1':T(10,source)},paths)
        fresh,combat=check(line,rows)
        self.assertEqual((7,body),(len(fresh),combat['target']))
        for bad in ('',line+'\n'+line,line.replace('cost=200','cost=0'),line.replace(body,key),line.replace('100','99')):
            with self.assertRaises(ValueError):check(bad,rows)
        for k,value in [('elites',T(10,{})),('elites',T(10,{'0':token(body),'1':token(key)})),
                        ('owner',token(paths[0]['owner'])),('registration',token(body)),
                        ('apex',T(10,{'0':token(body)})),('monarch',T(8,'frost'))]:
            bad=deepcopy(rows);bad[name].value[k]=value
            with self.assertRaises(ValueError):check(line,bad)

    def test_registration_cannot_be_copied_reused_or_start_with_victories(self):
        from verify_native_parking_commission import NbtTag as T
        from copy import deepcopy
        def token(text):return T(11,list(struct.unpack('>4i',uuid.UUID(text).bytes)))
        paths=[dict(identity=k,owner=str(uuid.uuid4())) for k in runner.EXPECTED]
        rows={p['owner']+'/'+p['identity']:T(10,dict(owner=token(p['owner']),monarch=T(8,p['identity']),
              registration=token(str(uuid.uuid4())),gates=T(10,{}),elites=T(10,{}),apex=T(10,{}))) for p in paths}
        def observe(source):return runner.independent_world_records({'independent_monarch_evidence_v1':T(10,source)},paths)
        self.assertEqual(len(observe(rows)),7)
        first,second,*_=rows
        for field,replacement in [('monarch',rows[second].value['monarch']),('owner',token(paths[1]['owner'])),
                ('registration',rows[second].value['registration']),('registration',token(paths[0]['owner'])),
                ('registration',token(str(uuid.UUID(int=0)))),('registration',T(11,[1,2,3])),
                ('apex',T(10,{'0':token(str(uuid.uuid4()))})),('gates',T(9,[])),('extra',T(3,1))]:
            bad=deepcopy(rows);bad[first].value[field]=replacement
            with self.assertRaises(ValueError):observe(bad)
        del rows[first]
        with self.assertRaises(ValueError):observe(rows)

    def test_paid_starters_bind_the_actual_rejoined_body_and_effect(self):
        actors=[dict(identity=identity,owner=str(uuid.uuid4())) for identity in runner.EXPECTED]
        rows=[]
        for actor in actors:
            key=actor['identity']
            root,effect=runner.STARTER_ROOTS[key]
            rows.append(f"HG_ALPHA21_STARTER id={key} owner={actor['owner']} root={root} paid=100 cd=80 effect={effect} repeat=false")
        console='\n'.join(rows)
        self.assertEqual(7,len(runner.paid_starters(console,actors)))
        for bad in (console+'\n'+rows[0],console+'\nHG_ALPHA21_STARTER bad',console.replace(rows[0],rows[1]),
                    console.replace(rows[1],''),console.replace(actors[0]['owner'],actors[1]['owner']),
                    console.replace('root=','root=wrong_'),console.replace('paid=100','paid=0'),
                    console.replace('cd=80','cd=0'),console.replace('cd=80','cd=2147483648'),
                    console.replace('effect=','effect=FAKE'),console.replace('repeat=false','repeat=true')):
            with self.assertRaises(ValueError):runner.paid_starters(bad,actors)

    def test_independent_native_record_rejects_invented_credit_wrong_body_and_corrupt_identity(self):
        from verify_native_parking_commission import NbtTag as T
        owner=uuid.UUID('9914b07f-1a40-4e40-b341-777d34401c8d')
        token=T(11,struct.unpack('>4i',owner.bytes))
        for identity,(native,job,claim) in runner.EXPECTED.items():
            stats={k:T(6,v) for k,v in dict(jobadvpoint=0.,jobtimer=0.,Level=100.,Xp=12.,SkillPoints=3.,golds=8.,JOB=float(job)).items()}
            stats.update(Player=T(1,1),vesselType=T(8,'monarch'),vesselIdentity=T(8,native if job==1000 else native.split(':')[1]),
                         finished_quests=T(8,'other,'),Plist=T(8,'.skills'))
            marker={'owner':token,'vessel':T(8,native)}
            data={'UUID':token,'Health':T(5,10.),'playerGameType':T(3,0),
                  'NeoForgeData':T(10,{'PlayerPersisted':T(10,{'huntersgates:independent_vessel_v1':T(10,marker)})}),
                  'neoforge:attachments':T(10,{'sololeveling:player_variables':T(10,stats)})}
            self.assertEqual(job,runner.independent_record(data,str(owner),identity)[0]['JOB'])
            for obj,key,bad in [(marker,'owner',T(11,(0,0,0,1))),(marker,'vessel',T(8,'sololeveling:ashborn')),
                                 (data,'Health',T(5,0.)),(data,'playerGameType',T(3,1)),(stats,'Player',T(1,0)),
                                 (stats,'jobadvpoint',T(6,1.)),(stats,'jobtimer',T(6,50.)),
                                 (stats,'finished_quests',T(8,'other,job_change,')),(stats,'Level',T(6,99.)),
                                 (stats,'vesselIdentity',T(8,'foreign')),(stats,'JOB',T(6,0.)),(stats,'Xp',T(6,float('nan')))]:
                original=obj[key]
                obj[key]=bad
                with self.assertRaises(ValueError):runner.independent_record(data,str(owner),identity)
                obj[key]=original
        with self.assertRaises(ValueError):runner.validate_independent('',None,{},[])

    def test_controlled_thresholds_need_distinct_survival_saves_and_no_progression_credit(self):
        from unittest.mock import patch
        from verify_native_parking_commission import NbtTag as T
        with tempfile.TemporaryDirectory() as folder:
            players=Path(folder).resolve()
            lines=[]; records=[]; owners=[]
            for threshold in (40,61):
                actor=uuid.uuid4()
                owners.append(str(actor))
                lines.append(f'HG_FIRST_JOB_CONTROLLED actor={actor} threshold={threshold} attempt={uuid.uuid4()} xp=0.25 points=10.0 retry=200')
                (players/f'{actor}.dat').write_bytes(b'controlled')
                stats={k:T(6,0.) for k in ('JOB','jobtimer','jobadvpoint','JobChange_timer')}
                stats.update(Player=T(1,1),Level=T(6,float(threshold)),Xp=T(6,.25),SkillPoints=T(6,10.),
                             vesselType=T(8,''),vesselIdentity=T(8,''),unlocked_quests=T(8,'job_change,'),finished_quests=T(8,'""'))
                kept={'slr_job_change_retry_after':T(4,65993),'slr_job_change_failure_notice':T(1,1)}
                native={'PlayerPersisted':T(10,kept),'slr_job_change_dungeon':T(1,0)}
                data={'UUID':T(11,struct.unpack('>iiii',actor.bytes)),'Health':T(5,20.),'playerGameType':T(3,0),
                      'Dimension':T(8,'minecraft:overworld'),'NeoForgeData':T(10,native),
                      'neoforge:attachments':T(10,{'sololeveling:player_variables':T(10,stats)})}
                records.append(data)
            def inspect(rows=lines,used=()):
                with patch.object(runner.closed,'read_nbt',side_effect=records):
                    return runner.first_job_controls('\n'.join(rows),players,used)
            proof=inspect()
            self.assertEqual([40,61],[p['threshold'] for p in proof])
            self.assertFalse(any(p['earned_campaign_qualified'] for p in proof))
            for invalid in (lines[:1],lines[::-1],lines+lines[:1],lines[:1]+[lines[1].replace('retry=200','retry=0')],
                            lines[:1]+[lines[1].replace(owners[1],owners[0])]):
                with self.assertRaises(ValueError):inspect(invalid)
            with self.assertRaises(ValueError):inspect(used=owners[:1])
            for record,key,bad in [(data,'UUID',records[0]['UUID']),(data,'playerGameType',T(3,1)),
                                   (stats,'Xp',T(6,0.)),(stats,'SkillPoints',T(6,13.)),(stats,'Level',T(6,40.)),
                                   (stats,'finished_quests',T(8,'job_change,')),(stats,'JOB',T(6,1000.)),
                                   (stats,'vesselIdentity',T(8,'ashborn')),(native,'slr_job_change_dungeon',T(1,1)),
                                   (kept,'slr_job_change_retry_after',T(4,0)),(kept,'slr_job_change_failure_notice',T(1,0)),
                                   (kept,'huntersgates:monarch_stage_xp_v1',T(10,{}))]:
                with self.subTest(key=key), patch.dict(record,{key:bad}), self.assertRaises(ValueError):inspect()
            (players/(owners[1]+'.dat')).write_bytes(b'')
            with self.assertRaises(ValueError):inspect()

    def observations(self):
        result=[runner.PROFILE_PREFIX+' alpha2=true fresh=true shared=1 ranged=1 mode=LIVING_WORLD']
        for index,(identity,(native,job,key)) in enumerate(runner.EXPECTED.items(),1):
            result.append(f'{runner.SELECTION_PREFIX} id={identity} native={native} job={job} claim={key} owner={uuid.UUID(int=index)} finished=true holders=1')
        return '\n'.join(result)

    def test_fixed_original_components_and_nine_real_profile_cases_are_required(self):
        cases,hashes=runner.inventory()
        self.assertEqual([13,9],[len(cases[phase]) for phase in runner.PHASES])
        self.assertEqual(22,len(set(cases[runner.PHASES[0]]+cases[runner.PHASES[1]])))
        self.assertEqual({
            'addon/src/gameTest/java/com/huntersandgates/test/Alpha2NativeMonarchClaimsGameTests.java',
            'addon/src/gameTest/java/com/huntersandgates/test/MonarchVesselSelectionGameTests.java',
            'addon/src/gameTest/java/com/huntersandgates/test/Alpha2JudgmentAdmissionGameTests.java',
            'addon/src/gameTest/java/com/huntersandgates/test/Alpha2ConfiguredMonarchAdmissionGameTests.java',
            'addon/src/gameTest/java/com/huntersandgates/test/Alpha2ConfiguredMonarchSelectionGameTests.java',
            'profiles/alpha2-age-of-monarchs/overrides/config/huntersgates-release.toml',
            'addon/src/gameTest/java/com/huntersandgates/test/mixin/Alpha2MonarchAdmissionWorldMixin.java',
            'addon/src/gameTest/resources/huntersgates.game_test.diagnostic.mixins.json',
            'addon/src/gameTest/resources/META-INF/neoforge.mods.toml',
            'addon/build.gradle',
        },set(hashes))
        self.assertIn('huntersgates:alpha2_shadow_original_first_job_preserved',cases[runner.PHASES[1]])

    def test_original_observations_require_all_seven_distinct_native_owners(self):
        original=self.observations();result=runner.validate_native_observations(original)
        self.assertEqual(7,len(result['original_native_selections']))
        self.assertFalse(result['earned_campaign_qualified']);self.assertFalse(result['later_authority_or_god_qualified'])
        rows=original.splitlines()
        for invalid in ('\n'.join(rows[:-1]),original+'\n'+rows[-1],original.replace('id=void','id=unknown'),
                        original.replace(str(uuid.UUID(int=2)),str(uuid.UUID(int=1))),original.replace('native=sololeveling:sillad','native=sololeveling:antares'),
                        original.replace('job=1000','job=10'),original.replace('finished=true','finished=false'),
                        original.replace('holders=1','holders=2'),original.replace('claim=monarch:rakan','claim=monarch:sillad')):
            with self.assertRaises(ValueError):runner.validate_native_observations(invalid)

    def test_missing_malformed_duplicate_or_old_profile_cannot_qualify_native_selection(self):
        original=self.observations();header=original.splitlines()[0]
        for invalid in ('\n'.join(original.splitlines()[1:]),original+'\n'+header,original.replace('fresh=true','fresh=false'),
                        original.replace('shared=1','shared=0'),original.replace('ranged=1','ranged=2'),original.replace('mode=LIVING_WORLD','mode=LEGACY'),
                        original+'\n'+runner.SELECTION_PREFIX+' malformed record',original+'\n'+runner.PROFILE_PREFIX+' malformed record'):
            with self.assertRaises(ValueError):runner.validate_native_observations(invalid)

    def test_rejoin_requires_both_original_player_files_and_separate_observed_owners(self):
        selections=runner.validate_native_observations(self.observations())
        with tempfile.TemporaryDirectory() as directory:
            players=Path(directory)
            records=[]
            for index,(identity,(native,job,key)) in enumerate(runner.EXPECTED.items(),20):
                owner=uuid.UUID(int=(1<<127)+index)
                def name(key):
                    return struct.pack('>H',len(key))+key.encode()
                def player_save(xp,skills="."):
                    bank={'Level':100,'Xp':xp,'SkillPoints':12,'golds':70,'JOB':job}
                    return gzip.compress(b'\x0a\0\0\x0b\0\x04UUID\0\0\0\x04'+owner.bytes
                        +b'\x05'+name('Health')+struct.pack('>f',20)
                        +b'\x0a'+name('neoforge:attachments')+b'\x0a'+name('sololeveling:player_variables')
                        +b'\x08'+name('Plist')+name(skills)
                        +b''.join(b'\x06'+name(k)+struct.pack('>d',v) for k,v in bank.items())+b'\0\0\0',mtime=0)
                encoded=player_save(10)
                for suffix in ('.dat_old','.dat'):
                    path=players/(str(owner)+suffix)
                    path.write_bytes(encoded)
                records.append(f'{runner.REJOIN_PREFIX} id={identity} native={native} job={job} claim={key} owner={owner} saved={runner.digest(path)} holders=1 respawned=true')
            log='\n'.join(records)
            self.assertEqual(7,len(runner.validate_rejoins(log,players,selections)))
            for bad in ('\n'.join(records[1:]),log+'\n'+records[0],log.replace('holders=1','holders=10'),
                        log.replace('respawned=true','respawned=false'),log.replace('saved=','saved=0'),log.replace('id=void','id=frost'),log.replace('job=10 ','job=9 '),
                        log.replace(str(owner),str(uuid.UUID(int=1))),log.replace(str(owner),str(uuid.UUID(int=owner.int-1)))):
                with self.assertRaises(ValueError):runner.validate_rejoins(bad,players,selections)
            previous=players/(str(owner)+'.dat_old')
            previous.write_bytes(gzip.compress(gzip.decompress(encoded),mtime=42))
            with self.assertRaises(ValueError):runner.validate_rejoins(log,players,selections)
            previous.write_bytes(encoded)
            for changed in ("", "..", ".Foreign,"):
                path.write_bytes(player_save(10,changed))
                with self.assertRaisesRegex(ValueError,"learned list"):runner.validate_rejoins(log,players,selections)
            path.write_bytes(player_save(11))
            with self.assertRaises(ValueError):runner.validate_rejoins(log,players,selections)
            path.write_bytes(next(file for file in players.glob('*.dat') if file!=path).read_bytes())
            with self.assertRaises(ValueError):runner.validate_rejoins(log,players,selections)
            path.unlink()
            with self.assertRaises(ValueError):runner.validate_rejoins(log,players,selections)

    def test_xml_inventory_cannot_hide_missing_or_failed_configured_selection(self):
        cases=runner.inventory()[0][runner.PHASES[1]]
        def xml(names,failed=False):
            return ('<testsuite>'+''.join('<testcase name="'+name+'">'+('<failure/>' if failed and index==0 else '')+'</testcase>'
                                         for index,name in enumerate(names))+'</testsuite>').encode()
        self.assertEqual(cases,runner.validate_report(xml(cases),cases,0)['actual_cases'])
        for invalid in (cases[:-1],cases+[cases[0]],['substituted']+cases[1:]):
            with self.assertRaises(ValueError):runner.validate_report(xml(invalid),cases,0)
        with self.assertRaises(ValueError):runner.validate_report(xml(cases,True),cases,0)
        with self.assertRaises(ValueError):runner.validate_report(xml(cases),cases,1)


if __name__=='__main__':unittest.main()
