from pathlib import Path
import subprocess,sys
root=Path(__file__).resolve().parent.parent
stage,index=sys.argv[1:]
if (root/'addon/build/gametest-world/world').exists():
    subprocess.run([sys.executable,str(root/'work/archive-native-solo-world.py'),stage],cwd=root,check=True)
sys.exit(subprocess.run([sys.executable,str(root/'work/run_monarch_checks.py'),stage,index],cwd=root).returncode)
