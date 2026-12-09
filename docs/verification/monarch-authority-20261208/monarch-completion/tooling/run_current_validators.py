from pathlib import Path
import os,subprocess,sys
root=Path(__file__).resolve().parent.parent
output=root/'work/finish-monarch-validators-latest.log'
env=dict(os.environ);env['PYTHONPATH']=str(root/'tools')
with output.open('wb') as stream:
    result=subprocess.run([sys.executable,'-m','unittest','discover','-s','tests','-p','*monarch*.py','-v'],
                          cwd=root,env=env,stdout=stream,stderr=subprocess.STDOUT)
print('\n'.join(output.read_text(errors='replace').splitlines()[-8:]))
sys.exit(result.returncode)
