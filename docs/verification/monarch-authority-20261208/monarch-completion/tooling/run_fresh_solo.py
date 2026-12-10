from pathlib import Path
import subprocess,sys
r=Path(__file__).resolve().parent.parent
stage,pattern,*extra=sys.argv[1:]
if (r/'addon/build/gametest-world/world').exists():
    subprocess.run([sys.executable,str(r/'work/archive-native-solo-world.py'),stage],cwd=r,check=True)
subprocess.run([sys.executable,str(r/'work/run_stage.py'),stage,':runGameTestServer','-PgameTestFilter='+pattern,*extra],cwd=r,check=True)
