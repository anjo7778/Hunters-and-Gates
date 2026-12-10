"""Synthetic four-process reader controls; these are not native gameplay."""
import copy,sys,unittest,gzip,hashlib,struct,tempfile
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import verify_native_population_daily as daily

PERSON='00000000-0000-4000-8000-000000000001'
WITNESS='00000000-0000-4000-8000-000000000002'
def fixture(phase='home'):
    home=dict(id='home',chunk=[2,0],door=[32,70,0],entrance=[32,70,0])
    employer=dict(id='work',chunk=[0,0],door=[0,70,0],entrance=[0,70,0])
    first,last=(0,32) if phase=='home' else (32,0)
    previous=dict(id=PERSON,job='POLICE',workplace='work',home='home',position=dict(x=first,y=70,z=0),lastPaidCycle=0)
    person=copy.deepcopy(previous);person['position']['x']=last;person['lastPaidCycle']=0 if phase=='home' else 1
    target='home' if phase=='home' else 'work';origin='work' if phase=='home' else 'home';frames=[]
    for i in range(33):
        end=i==32;paid=int(end and phase=='nextwork');x=i if phase=='home' else 32-i
        frames.append(dict(tick=i+1,day_time=(18000 if phase=='home' else 24000)+i+1,position=[x+.5,70,.5],
            location=target if end else origin,destination='' if end else target,routine=('HOME' if phase=='home' else 'WORKING' if end else 'COMMUTING'),
            paid_cycle=paid,employer_total_wages=40+40*paid,loaded_bodies=1,entity=PERSON))
    payments=[]
    if phase=='nextwork':payments=[dict(tick=33,day_time=24033,old_paid_cycle=0,paid_cycle=1,source_cycle=1,wage=40,
        employer_total_wages=80,employer_cash=920,person_gold=80,position=frames[-1]['position'])]
    leg=dict(person=PERSON,job='POLICE',workplace='work',initial_paid_cycle=0,final_paid_cycle=person['lastPaidCycle'],
             departed=True,arrived=True,frames=frames,payments=payments)
    cell=[first,70,0]
    walk=dict(body_witness=WITNESS,publication_count=1,workplace='work',job='POLICE',pending_observed=True,actual_distance=32.,maximum_step=1.,
        first_position=frames[0]['position'],last_position=frames[-1]['position'],
        publications=[dict(saved_cell=cell,spawn_cell=cell,person=PERSON,entity=PERSON,loaded_bodies=1,position=frames[0]['position'])],
        checkpoint_cut=dict(entity=PERSON,loaded_bodies=1,saved_cell=[last,70,0],position=frames[-1]['position']))
    return dict(phase=phase,daily=leg,person=person,previous=previous,walk=walk,employer=employer,home=home,before_wages=40,after_wages=40 if phase=='home' else 80)
class NativePopulationDailyReaderControls(unittest.TestCase):
    def test_navigation_diagnosis_cannot_replace_real_arrival_or_frames(self):
        value=fixture();value['daily']['navigation_diagnostics']=[]
        self.assertEqual(daily.validate_leg(**value)['distance'],32)
        value['daily']['arrived']=False
        with self.assertRaises(ValueError):daily.validate_leg(**value)
        value=fixture();value['daily']['navigation_diagnostics']=[];value['daily']['frames']=[]
        with self.assertRaises(ValueError):daily.validate_leg(**value)
    def test_diagnostic_cannot_expand_observations_or_substitute_an_identity(self):
        value=fixture();value['daily']['navigation_diagnostics']=[{}]*129
        with self.assertRaises(ValueError):daily.validate_leg(**value)
        value['daily']['navigation_diagnostics']=[dict(scope='READ_ONLY_NATIVE_NAVIGATION_DIAGNOSIS_NO_ACCEPTANCE',entity=WITNESS,tick=100)]
        with self.assertRaises(ValueError):daily.validate_leg(**value)

    def test_synthetic_return_home_retains_pay_and_requires_actual_navigation(self):
        result=daily.validate_leg(**fixture());self.assertEqual(32,result['distance']);self.assertEqual(0,result['payments'])
    def test_synthetic_next_workday_requires_new_source_cycle_and_funded_attendance(self):
        result=daily.validate_leg(**fixture('nextwork'));self.assertEqual(32,result['distance']);self.assertEqual(1,result['payments'])
    def test_duplicate_same_cycle_pay_cannot_hide_in_the_employer_counter(self):
        value=fixture();value['daily']['frames'][10]['employer_total_wages']+=40
        with self.assertRaises(ValueError):daily.validate_leg(**value)
    def test_a_wage_while_commuting_or_in_another_cycle_is_rejected(self):
        for defect in ('commuting','source_cycle','employer','position'):
            value=fixture('nextwork');leg=value['daily']
            if defect=='commuting':leg['frames'][-1]['routine']='COMMUTING'
            if defect=='source_cycle':leg['payments'][0]['source_cycle']=2
            if defect=='employer':leg['frames'][-1]['employer_total_wages']=40
            if defect=='position':leg['payments'][0]['position']=[32.5,70,.5]
            with self.assertRaises(ValueError):daily.validate_leg(**value)
    def test_teleport_missing_or_duplicate_native_body_is_rejected(self):
        for defect in ('jump','missing','duplicate','identity'):
            value=fixture();frame=value['daily']['frames'][10]
            if defect=='jump':frame['position'][0]+=10
            if defect=='missing':frame['loaded_bodies']=0
            if defect=='duplicate':frame['loaded_bodies']=2
            if defect=='identity':frame['entity']=WITNESS
            with self.assertRaises(ValueError):daily.validate_leg(**value)
    def test_changed_primary_saved_cell_or_substituted_publication_is_rejected(self):
        for defect in ('saved','spawn','cut','employer'):
            value=fixture()
            if defect=='saved':value['walk']['publications'][0]['saved_cell']=[99,70,0]
            if defect=='spawn':value['walk']['publications'][0]['spawn_cell']=[99,70,0]
            if defect=='cut':value['walk']['checkpoint_cut']['saved_cell']=[99,70,0]
            if defect=='employer':value['person']['workplace']='other'
            with self.assertRaises(ValueError):daily.validate_leg(**value)
    def test_reversed_day_and_missing_evening_arrival_are_rejected(self):
        value=fixture();value['daily']['frames'][-1]['day_time']=1000
        with self.assertRaises(ValueError):daily.validate_leg(**value)
        value=fixture();value['daily']['arrived']=False
        with self.assertRaises(ValueError):daily.validate_leg(**value)
    def test_next_workday_cannot_reuse_the_previous_wage_receipt(self):
        value=fixture('nextwork');value['daily']['payments'].clear()
        with self.assertRaises(ValueError):daily.validate_leg(**value)
    def test_frozen_reversed_or_same_day_nextwork_clocks_fail(self):
        good=dict(start_game_time=100,start_day_time=20000,game_time=200,day_time=25000,reference_day=0)
        daily.validate_clock_progress('nextwork',good,90,19000)
        for key,value in [('game_time',100),('day_time',20000),('day_time',23000),('start_game_time',89),
                          ('start_day_time',18000),('reference_day',1),('start_game_time',True)]:
            changed=dict(good);changed[key]=value
            with self.assertRaises(ValueError):daily.validate_clock_progress('nextwork',changed,90,19000)
    def test_original_native_clock_bytes_policy_and_report_must_agree(self):
        def string(value):
            raw=value.encode();return struct.pack('>H',len(raw))+raw
        def level(daylight):
            rules=b'\x08'+string('doDaylightCycle')+string(daylight)+b'\0'
            data=b'\x04'+string('Time')+struct.pack('>q',100)+b'\x04'+string('DayTime')+struct.pack('>q',20000)
            data+=b'\x0a'+string('GameRules')+rules+b'\0'
            return gzip.compress(b'\x0a\0\0\x0a'+string('Data')+data+b'\0',mtime=0)
        with tempfile.TemporaryDirectory() as temporary:
            root=Path(temporary);path=root/'population-original-owners/home/level.dat';path.parent.mkdir(parents=True)
            raw=level('true');path.write_bytes(raw)
            report={'daily_schedule':dict(mode='native_natural_daylight',daylight_cycle=True,game_time=100,day_time=20000)}
            stopped=dict(normal_stop_completed=True,level_dat_sha256=hashlib.sha256(raw).hexdigest())
            self.assertEqual((100,20000),daily.clock(root,'home',report,stopped))
            changed=copy.deepcopy(report);changed['daily_schedule']['day_time']=20001
            with self.assertRaises(ValueError):daily.clock(root,'home',changed,stopped)
            stopped['normal_stop_completed']=False
            with self.assertRaises(ValueError):daily.clock(root,'home',report,stopped)
            stopped['normal_stop_completed']=True;path.write_bytes(level('false'))
            stopped['level_dat_sha256']=hashlib.sha256(path.read_bytes()).hexdigest()
            with self.assertRaises(ValueError):daily.clock(root,'home',report,stopped)

class DailyOwnerAccountingControls(unittest.TestCase):
    def fixture(self,phase):
        from test_native_population import synthetic_fixture
        source=synthetic_fixture();city=copy.deepcopy(source['cities']['reopen']);report=copy.deepcopy(source['reports']['reopen'])
        report['phase']=phase;report['fixture']=daily.DAILY_FIXTURE
        for person in city['civilians']:
            person['location']=person['home'] if phase=='home' else person['workplace']
            person['routine']='HOME' if phase=='home' else 'WORKING';person['destination']=''
            if phase=='nextwork':
                wage=daily.base.WAGES[person['job']];person['gold']+=wage;person['lastPaidCycle']+=1
                business=next(b for b in city['businesses'] if b['facility']==person['workplace'])
                business['cash']-=wage;business['totalWages']+=wage
        return city,report,source['endpoints']
    def check(self,phase,city=None):
        import json
        original,report,endpoints=self.fixture(phase)
        return daily.base.city_state(json.dumps(original if city is None else city),report,endpoints,daily_phase=phase)
    def test_full_home_and_nextwork_owners_retain_exact_original_accounting(self):
        for phase in ('home','nextwork'):
            self.assertEqual(1_000_000,self.check(phase)['total'])
    def test_generic_first_two_reader_remains_strict_about_home_or_second_pay(self):
        import json
        for phase in ('home','nextwork'):
            city,report,endpoints=self.fixture(phase)
            with self.assertRaises(ValueError):daily.base.city_state(json.dumps(city),report,endpoints)
    def test_daily_owner_refill_duplicate_pay_or_wrong_arrival_still_fails(self):
        for phase in ('home','nextwork'):
            for defect in ('refill','replayed_pay','routine','location','pending','employer'):
                city,_,_=self.fixture(phase);person=city['civilians'][0]
                if defect=='refill':person['gold']+=1
                if defect=='replayed_pay':person['gold']+=daily.base.WAGES[person['job']]
                if defect=='routine':person['routine']='COMMUTING'
                if defect=='location':person['location']='unobserved'
                if defect=='pending':person['destination']=person['workplace']
                if defect=='employer':city['businesses'][0]['totalWages']+=1
                with self.subTest(phase=phase,defect=defect),self.assertRaises(ValueError):self.check(phase,city)
    def test_daily_owner_mode_cannot_be_selected_by_a_foreign_phase_receipt(self):
        import json
        city,report,endpoints=self.fixture('home');report['phase']='reopen'
        with self.assertRaises(ValueError):daily.base.city_state(json.dumps(city),report,endpoints,daily_phase='home')

if __name__=='__main__':unittest.main()
