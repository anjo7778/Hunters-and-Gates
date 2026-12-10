"""Verify original native daily schedule processes, owners, bodies and wages."""
from pathlib import Path
import argparse,json,math
import verify_native_population as base

ROOT=Path(__file__).resolve().parents[1]
ORDER=('fresh','reopen','home','nextwork')
DAILY_FIXTURE='original_native_population_daily_schedule_no_fixture_time_writes'
COMMON={'original_daily_people_and_employment_unchanged','daily_same_bodies_navigated_without_teleport_or_ticket',
        'native_daylight_advanced_without_fixture_time_writes','daily_wages_require_actual_attendance_and_one_new_source_cycle',
        'original_observed_cells_match_native_stop_cut'}
def require(value,message):base.require(value,message)
def clock(directory,phase,report,stopped):
    require(stopped.get('normal_stop_completed') is True and base.checksum(stopped.get('level_dat_sha256')),
            'Daily stage lacks a completed original native shutdown and saved clock')
    path=directory/'population-original-owners'/phase/'level.dat'
    require(base.digest(path)==stopped['level_dat_sha256'],'Original stopped native clock bytes changed')
    root=base.tag(base.read_nbt(path),'Data',10)
    game=base.tag(root,'Time',4);day=base.tag(root,'DayTime',4);rules=base.tag(root,'GameRules',10)
    require(base.tag(rules,'doDaylightCycle',8)=='true','Original saved world did not enable natural daylight')
    daily=report.get('daily_schedule')
    require(type(daily) is dict and daily.get('mode')=='native_natural_daylight' and daily.get('daylight_cycle') is True
            and type(daily.get('game_time')) is int and daily['game_time']==game
            and type(daily.get('day_time')) is int and daily['day_time']==day,'Reported native daily clock differs from original level.dat')
    return game,day
def phase_reports(directory,source,final_phase):
    phases=base.reports(directory,source);fresh=phases['fresh'][0]
    for phase in ORDER[2:ORDER.index(final_phase)+1]:
        report=base.read(directory/f'population-{phase}.json');stopped=base.read(directory/f'population-{phase}-stopped.json')
        require(type(report.get('schema')) is int and report['schema']==1 and report.get('status')=='passed'
                and report.get('source')==source and report.get('phase')==phase and report.get('fixture')==DAILY_FIXTURE
                and base.integer(report.get('process_id'),1) and base.identity(report.get('session')) and 'failure' not in report,
                'Failed or substituted original daily process: '+phase)
        require(all(report.get(k)==fresh[k] for k in ('infrastructure','infrastructure_primary_sha256','registry_primary_sha256',
                'home_id','police_id','workshop_id','chunks')),'Daily stage replaced original physical scene or owners')
        base.fields(stopped,{'schema','status','source','session','process_id','city_json','owners_sha256','report_sha256',
                             'normal_stop_completed','level_dat_sha256'})
        require(type(stopped['schema']) is int and stopped['schema']==1 and stopped['status']=='passed' and stopped['source']==source
                and stopped['process_id']==report['process_id'] and type(stopped['process_id']) is int
                and stopped['session']==report['session'] and stopped['normal_stop_completed'] is True
                and stopped['report_sha256']==base.digest(directory/f'population-{phase}.json')
                and set(stopped['owners_sha256'])==base.OWNERS,'Daily report lacks its exact completed original primary stop')
        checks=report.get('checks');extra='original_workers_returned_to_ready_home_in_native_evening' if phase=='home' else 'original_workers_commuted_next_native_workday_and_received_next_cycle_wages'
        require(type(checks) is list and len(set(checks))==len(checks) and COMMON|{extra}<=set(checks),'Daily native observations are incomplete')
        parent=ORDER[ORDER.index(phase)-1];prior=phases[parent][0]
        require(report['daily_schedule'].get('parent_report_sha256')==base.digest(directory/f'population-{parent}.json')
                and base.timestamp_micros(report['observed_utc'])>base.timestamp_micros(prior['observed_utc']),
                'Daily phase skipped or replaced its original parent')
        phases[phase]=report,stopped
    require(len({row['process_id'] for row,_ in phases.values()})==len(phases)
            and len({row['session'] for row,_ in phases.values()})==len(phases),'Daily stages are not distinct normal processes')
    return phases
def validate_navigation_diagnostics(rows,person):
    require(type(rows) is list and len(rows)<=128,'Expanded daily diagnostic observation bound')
    last=-1
    for row in rows:
        require(type(row) is dict and row.get('scope')=='READ_ONLY_NATIVE_NAVIGATION_DIAGNOSIS_NO_ACCEPTANCE'
                and row.get('entity')==person and base.integer(row.get('tick')) and row['tick']>last
                and row['tick']%100==0,'Substituted or reversed original daily diagnostic')
        base.point(row.get('position'));base.point(row.get('goal'),True)
        for key in ('on_ground','no_ai','passenger','in_water','horizontal_collision','vertical_collision','navigation_done','brain_path_is_navigation_path'):
            require(type(row.get(key)) is bool,'Missing original native diagnostic state')
        path=row.get('path');require(type(path) is dict,'Missing original path diagnostic')
        if path:
            require(base.integer(path.get('node_count'),0,100000) and base.integer(path.get('next_index'),0,path['node_count'])
                    and type(path.get('can_reach')) is bool and type(path.get('done')) is bool,'Invalid native diagnostic path state')
            base.point(path.get('target'),True);nodes=path.get('nodes')
            require(type(nodes) is list and len(nodes)<=8,'Expanded native diagnostic path observations')
            for node in nodes:base.point(node,True)
        column=row.get('body_column');require(type(column) is list and len(column)==4,'Expanded native diagnostic body column')
        for cell in column:
            require(type(cell) is dict and type(cell.get('loaded')) is bool and type(cell.get('block')) is str
                    and len(cell['block'])<=1024,'Invalid native diagnostic block')
            base.point(cell.get('position'),True)
        last=row['tick']

def validate_leg(phase,daily,person,previous,walk,employer,home,before_wages,after_wages):
    require(phase in {'home','nextwork'} and daily.get('person')==person['id'] and daily.get('job')==person['job']
            and daily.get('workplace')==person['workplace'] and daily.get('departed') is True and daily.get('arrived') is True
            and daily.get('initial_paid_cycle')==previous['lastPaidCycle'] and daily.get('final_paid_cycle')==person['lastPaidCycle'],
            'Daily leg changed identity, employment, payment cycle or actual departure/arrival')
    if 'navigation_diagnostics' in daily:validate_navigation_diagnostics(daily['navigation_diagnostics'],person['id'])
    frames=daily.get('frames');require(type(frames) is list and 2<=len(frames)<=12000,'Missing bounded original every-move observations')
    last_tick=-1;last_day=-1;last_position=None;distance=0;departed=False;last_paid=previous['lastPaidCycle'];last_wages=before_wages
    payments=daily.get('payments');require(type(payments) is list and len(payments)<=12000,'Invalid original salary observations')
    by_tick={event['tick']:event for event in payments};require(len(by_tick)==len(payments),'Duplicate original salary observation')
    expected_wage=40 if person['job']=='POLICE' else 45
    for frame in frames:
        base.fields(frame,{'tick','day_time','position','location','destination','routine','paid_cycle','employer_total_wages','loaded_bodies','entity'})
        require(base.integer(frame['tick']) and frame['tick']>last_tick and base.integer(frame['day_time']) and frame['day_time']>=last_day
                and type(frame['loaded_bodies']) is int and frame['loaded_bodies']==1 and frame['entity']==person['id'],
                'Daily body disappeared, duplicated, changed identity or reversed native clocks')
        position=base.point(frame['position'])
        if last_position is not None:
            step=math.dist(last_position,position);require(step<3,'Daily worker relocated instead of navigating');distance+=step
        if frame['destination']:departed=True
        require(base.integer(frame['paid_cycle'],-1) and base.integer(frame['employer_total_wages']),'Invalid original daily payroll counters')
        if frame['paid_cycle']!=last_paid:
            event=by_tick.pop(frame['tick'],None)
            require(type(event) is dict,'Missing original daily salary event')
            base.fields(event,{'tick','day_time','old_paid_cycle','paid_cycle','source_cycle','wage','employer_total_wages',
                               'employer_cash','person_gold','position'})
            require(base.integer(event['employer_cash']) and base.integer(event['person_gold'])
                    and event['day_time']==frame['day_time'],'Invalid original salary accounts or native clock')
            require(type(event) is dict and event.get('old_paid_cycle')==last_paid and event.get('paid_cycle')==frame['paid_cycle']
                    and type(event.get('source_cycle')) is int and event['source_cycle']==frame['paid_cycle'] and frame['paid_cycle']>last_paid
                    and event.get('wage')==expected_wage and frame['employer_total_wages']==last_wages+expected_wage
                    and event.get('employer_total_wages')==frame['employer_total_wages'] and event.get('position')==frame['position']
                    and frame['routine']=='WORKING' and frame['location']==person['workplace'] and frame['destination']==''
                    and base.at_premises(position,employer),'Daily wage lacks funded original source cycle and actual workplace attendance')
            last_paid=frame['paid_cycle'];last_wages=frame['employer_total_wages']
        else:require(frame['employer_total_wages']==last_wages,'Original employer replayed a salary within its already-paid cycle')
        last_tick=frame['tick'];last_day=frame['day_time'];last_position=position
    require(not by_tick and last_paid==person['lastPaidCycle'] and last_wages==after_wages and departed and distance>3,
            'Original daily leg omitted payroll changes or actual navigation')
    require(base.identity(walk.get('body_witness')) and walk['body_witness']!=person['id'] and walk.get('publication_count')==1 and len(walk.get('publications',[]))==1
            and walk.get('workplace')==person['workplace'] and walk.get('job')==person['job'] and walk.get('pending_observed') is True
            and abs(base.number(walk.get('actual_distance'))-distance)<1e-5 and base.number(walk.get('maximum_step'),0,3)<3,
            'Daily source-bound body or cumulative native movement changed')
    publication=walk['publications'][0];saved=[previous['position'][key] for key in ('x','y','z')]
    require(publication['saved_cell']==saved and publication['spawn_cell']==saved and publication['person']==person['id']
            and publication['entity']==person['id'] and publication['loaded_bodies']==1
            and publication['position']==[saved[0]+.5,saved[1],saved[2]+.5],'Daily original view was not republished at the actual saved cell')
    require(math.dist(frames[0]['position'],publication['position'])<1.5 and walk['first_position']==frames[0]['position']
            and walk['last_position']==frames[-1]['position'],'Daily body begins or ends outside its original observed movement')
    cut=walk.get('checkpoint_cut',{});cell=[math.floor(n) for n in frames[-1]['position']]
    require(cut.get('entity')==person['id'] and cut.get('loaded_bodies')==1 and cut.get('saved_cell')==cell
            and cut.get('position')==frames[-1]['position'] and cell==[person['position'][key] for key in ('x','y','z')],
            'Final original daily cell does not match its actual primary owner')
    final=frames[-1];target=home if phase=='home' else employer
    require(base.at_premises(final['position'],target) and final['location']==target['id'] and final['destination']==''
            and final['routine']==('HOME' if phase=='home' else 'WORKING'),'Daily goal is not an actual ready home/workplace arrival')
    if phase=='home':require(final['day_time']%24000>=18000,'Return-home proof did not observe native evening')
    else:require(final['day_time']%24000<12000 and last_paid>previous['lastPaidCycle'] and len(payments)>0,'Next workday lacks a new actual funded salary cycle')
    return dict(distance=distance,payments=len(payments),last_day_time=last_day)
def validate_clock_progress(phase,daily,parent_game,parent_day):
    require(phase in {'home','nextwork'} and base.integer(daily.get('start_game_time')) and base.integer(daily.get('start_day_time'))
            and base.integer(daily.get('game_time')) and base.integer(daily.get('day_time'))
            and daily['start_game_time']>=parent_game and daily['start_day_time']>=parent_day
            and daily['game_time']>daily['start_game_time'] and daily['day_time']>daily['start_day_time']
            and type(daily.get('reference_day')) is int and daily['reference_day']==parent_day//24000,
            'Daily native clock did not advance from its actual parent')
    if phase=='nextwork':require(daily['day_time']//24000>daily['reference_day'],'Next workday stayed in the original solar day')
def verify(directory,source,build,built_runtime,final_phase,runtime_directory=None):
    require(final_phase in {'home','nextwork'},'Unknown daily final process')
    manifest=base.read(directory/'population-source.json');require(manifest.get('population_daily_schedule') is True,'Original immutable inputs did not authorize natural daylight mode')
    inputs=base.verify_inputs(directory,ROOT,build,built_runtime,source,runtime_directory)
    phases=phase_reports(directory,source,final_phase)
    clocks={phase:clock(directory,phase,*pair) for phase,pair in phases.items()}
    prior=None
    for game,day in clocks.values():
        if prior:require(game>=prior[0] and day>=prior[1],'Original native clocks reversed between normal processes')
        prior=game,day
    states,endpoints=base.owners(directory,phases,final_phase=final_phase,daily_schedule=True)
    base_phases={key:phases[key] for key in ('fresh','reopen')};base_states={key:states[key] for key in base_phases}
    initial_commutes=base.walks(base_phases,base_states,endpoints)
    legs={}
    seen_witnesses={walk['body_witness'] for row,_ in base_phases.values() for walk in row['walks']}
    for phase in ORDER[2:ORDER.index(final_phase)+1]:
        row,stopped=phases[phase];parent=ORDER[ORDER.index(phase)-1];daily=row['daily_schedule']
        validate_clock_progress(phase,daily,*clocks[parent])
        people=base.indexed(daily.get('people'),'person',2);walks=base.indexed(row.get('walks'),'person',2)
        require(set(people)==set(walks)==set(states[phase][1]['people']),'Daily observations duplicated or substituted original people')
        for walk in walks.values():
            require(walk['body_witness'] not in seen_witnesses,'Daily original body witness duplicated or replayed');seen_witnesses.add(walk['body_witness'])
        legs[phase]={}
        for person_id,person in states[phase][1]['people'].items():
            previous=states[parent][1]['people'][person_id];employer=endpoints['POLICE' if person['job']=='POLICE' else 'WORKSHOP']
            legs[phase][person_id]=validate_leg(phase,people[person_id],person,previous,walks[person_id],employer,endpoints['HOUSE'],
                states[parent][1]['businesses'][person['workplace']]['totalWages'],states[phase][1]['businesses'][person['workplace']]['totalWages'])
    require(base.digest(directory/'world/level.dat')==phases[final_phase][1]['level_dat_sha256'],'Final stopped world lost its original native clock')
    return dict(status='verified',source=source,**inputs,phase=final_phase,original_commutes=len(initial_commutes),daily_legs=legs,
        processes={key:dict(process_id=row['process_id'],session=row['session']) for key,(row,_) in phases.items()},
        total_gold=states[final_phase][1]['total'],scope='Original native household, evening return home and next-workday commute/pay when present; no freight, industrial or recovery acceptance.')
def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--directory',type=Path,required=True)
    parser.add_argument('--expected-source',required=True);parser.add_argument('--build',type=Path,default=ROOT/'addon/build')
    parser.add_argument('--built-runtime',type=Path,default=ROOT/base.BUILT_PROVIDER);parser.add_argument('--runtime-directory',type=Path)
    parser.add_argument('--phase',choices=('home','nextwork'),required=True);args=parser.parse_args()
    try:print(json.dumps(verify(args.directory,args.expected_source,args.build,args.built_runtime,args.phase,args.runtime_directory),sort_keys=True));return 0
    except (ValueError,OSError,KeyError,TypeError) as error:print(json.dumps(dict(status='rejected',reason=str(error)),sort_keys=True));return 1
if __name__=='__main__':raise SystemExit(main())
