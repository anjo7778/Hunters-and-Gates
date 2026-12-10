"""Full original integration inventory for one explicitly requested development run.

This is a non-publishing exact-commit dispatch receipt. It does not qualify a
synthetic main merge, approve a release or replace original native verifiers.
The original integration PR gate and ordered-parent checks remain unchanged.
"""
import argparse
import json
import os
from pathlib import Path
import subprocess
import sys

from integration_acceptance import SCOPES,SHA,validate_jobs
from integration_preflight import checked,tree_errors

REPOSITORY="anjo7778/Hunters-and-Gates"
BRANCH="refs/heads/development/shared-uncapped-progression-20261209"
REVIEWED_BASE="65fd35aeec8200cf58aff5d9ad180e502e28e757"

def read_json(path,maximum):
    with Path(path).open('rb') as stream:data=stream.read(maximum+1)
    if len(data)>maximum:raise ValueError("Qualification JSON exceeds its bound")
    return json.loads(data.decode('utf-8'))

def checkout_identity(repo,env,event,workflow="Hunter powers addon"):
    if env.get('GITHUB_EVENT_NAME')!='workflow_dispatch':
        raise ValueError('Progression qualification requires explicit workflow dispatch')
    if env.get('GITHUB_WORKFLOW')!=workflow:
        raise ValueError('Unexpected progression qualification workflow')
    if env.get('GITHUB_REPOSITORY')!=REPOSITORY or event.get('repository',{}).get('full_name')!=REPOSITORY:
        raise ValueError('Unexpected progression qualification repository')
    if env.get('GITHUB_REF')!=BRANCH:
        raise ValueError('Progression publication authorization is limited to its development branch')
    requested=event.get('inputs',{}).get('qualify_progression')
    if requested is not True and not (type(requested) is str and requested=='true'):
        raise ValueError('Full progression qualification was not explicitly requested')
    sha=env.get('GITHUB_SHA')
    if type(sha) is not str or not SHA.fullmatch(sha):raise ValueError('Exact workflow source SHA required')
    if checked(repo,'rev-parse','HEAD')!=sha:raise ValueError('Wrong development source checkout')
    if checked(repo,'status','--porcelain','--untracked-files=no'):
        raise ValueError('Tracked checkout changed before qualification')
    checked(repo,'merge-base','--is-ancestor',REVIEWED_BASE,sha)
    return {'checkout':sha,'head':sha,'tree':checked(repo,'rev-parse',sha+'^{tree}'),
        'reviewed_base':REVIEWED_BASE,'branch':BRANCH,'source_mode':'exact_development_dispatch'}

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--scope',choices=['powers','slr'],default='powers')
    parser.add_argument('--jobs',type=Path,required=True)
    parser.add_argument('--output',type=Path,required=True)
    args=parser.parse_args()
    scope='progression-slr' if args.scope=='slr' else 'progression'
    report={'schema':1,'scope':SCOPES[scope][1],'status':'blocked','errors':[]}
    try:
        repo=Path(__file__).resolve().parents[1]
        event=read_json(os.environ['GITHUB_EVENT_PATH'],2*1024*1024)
        report.update(checkout_identity(repo,os.environ,event,SCOPES[scope][0]))
        report['run_id']=int(os.environ['GITHUB_RUN_ID']);report['attempt']=int(os.environ['GITHUB_RUN_ATTEMPT'])
        if report['run_id']<1 or report['attempt']<1:raise ValueError('Actual workflow run and attempt required')
        report['errors']=tree_errors(repo,report['checkout'])+validate_jobs(
            read_json(args.jobs,16*1024*1024),json.loads(os.environ['INTEGRATION_NEEDS']),
            report['head'],report['run_id'],report['attempt'],scope=scope)
        report['required_jobs']=sorted(SCOPES[scope][3])
        if not report['errors']:report['status']='passed'
    except (OSError,ValueError,TypeError,KeyError,AttributeError,subprocess.SubprocessError) as failure:
        report['errors'].append(str(failure))
    args.output.parent.mkdir(parents=True,exist_ok=True)
    args.output.write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8')
    print(json.dumps(report,indent=2))
    return 0 if report['status']=='passed' else 1

if __name__=='__main__':sys.exit(main())
