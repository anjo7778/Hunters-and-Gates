"""Explicit offline adoption using the existing full-world backup owner.

Default is read-only world preflight. --apply verifies a complete offline backup
and lets the native NBT helper change only the existing world's adoption metadata.
No production save is selected automatically; no pack is installed or activated.
"""
from pathlib import Path
import argparse
import json
import os
import shutil
import subprocess
import sys

import world_backup

ROOT=Path(__file__).resolve().parents[1]
MARKER='HG_SHARED_PROGRESSION_ADOPTION '

def native(world,backup,apply,java=None,*,gradle_args=()):
    java=java or (Path(os.environ['JAVA_HOME'])/'bin'/('java.exe' if os.name=='nt' else 'java') if os.environ.get('JAVA_HOME') else shutil.which('java'))
    if not java: raise world_backup.BackupError('Java 21 is required for the native offline NBT helper')
    command=[str(java),'-cp','gradle/wrapper/gradle-wrapper.jar','org.gradle.wrapper.GradleWrapperMain',
             '--offline','--console=plain','--max-workers=2',':adoptSharedProgression',
             '-PprogressionWorld='+str(Path(world).resolve())]
    command+=list(gradle_args)
    if backup is not None: command+=['-PprogressionBackup='+str(Path(backup).resolve())]
    if apply: command+=['-PprogressionApply=true']
    result=subprocess.run(command,cwd=ROOT/'addon',capture_output=True,text=True,timeout=900)
    if result.returncode:
        raise world_backup.BackupError('Native migration refused without qualification: '+result.stdout[-6000:]+result.stderr[-2000:])
    rows=[line[len(MARKER):] for line in result.stdout.splitlines() if line.startswith(MARKER)]
    if len(rows)!=1: raise world_backup.BackupError('Expected exactly one native adoption receipt')
    return json.loads(rows[0])

def adopt(world,backup=None,apply=False,*,invoke=native):
    world=Path(world).resolve(strict=True)
    preflight=invoke(world,None,False)
    if not apply or preflight.get('status')=='ALREADY_ADOPTED': return preflight
    if preflight.get('status')!='PREFLIGHT_ONLY': raise world_backup.BackupError('Native preflight did not qualify adoption')
    if backup is None: raise world_backup.BackupError('--apply requires an explicit separate backup directory')
    backup=Path(backup).resolve()
    if backup.exists(): world_backup.verify(backup)
    else: world_backup.create(world,backup)
    # The native helper reacquires the actual Minecraft lock and independently
    # rechecks both complete inventories before touching adoption metadata.
    receipt=invoke(world,backup,True)
    if receipt.get('status') not in {'ADOPTED_FOR_NEXT_START','ALREADY_ADOPTED'}:
        raise world_backup.BackupError('Native helper did not commit a qualified adoption')
    return receipt

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--world',required=True,type=Path)
    parser.add_argument('--backup',type=Path)
    parser.add_argument('--apply',action='store_true')
    args=parser.parse_args()
    try: result=adopt(args.world,args.backup,args.apply)
    except (OSError,ValueError,world_backup.BackupError,subprocess.SubprocessError) as error:
        print('ADOPTION REFUSED: '+str(error),file=sys.stderr); return 1
    print(json.dumps(result,indent=2)); return 0

if __name__=='__main__': raise SystemExit(main())
