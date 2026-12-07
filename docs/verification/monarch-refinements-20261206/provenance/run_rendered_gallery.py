from pathlib import Path
import os, re, secrets, socket, subprocess, sys, time
from local_output_paths import ADDON_BUILD

cache = Path(__file__).resolve().parent
selection = (sys.argv[1] if len(sys.argv) == 2 else
             'monarch_frost_domain,monarch_frost_manifestation,monarch_iron_rebuke,monarch_iron_manifestation')
if len(sys.argv) > 2 or not all(re.fullmatch(r'[a-z][a-z0-9_]*', item) for item in selection.split(',')):
    raise SystemExit('Usage: run_rendered_gallery.py [comma-separated-exact-ability-ids]')
xroot = cache / 'xvfb'
xbin = xroot / 'root/usr/bin'
display = 'localhost:199'
auth = xroot / 'display.auth'
auth.touch(mode=0o600, exist_ok=True)
receipt = ADDON_BUILD / 'client-gallery-test-world/hub-progression-transform.json'
receipt.unlink(missing_ok=True)
env = os.environ.copy()
env.update(DISPLAY=display, XAUTHORITY=str(auth), LIBGL_ALWAYS_SOFTWARE='true',
           PATH=str(xbin) + os.pathsep + env['PATH'])
subprocess.run([str(xbin/'xauth'), '-f', str(auth), 'add', display,
                'MIT-MAGIC-COOKIE-1', secrets.token_hex(16)], env=env,
               check=True, stdout=subprocess.DEVNULL)
with (xroot/'gallery-server.log').open('w') as display_log:
    server = subprocess.Popen([str(xbin/'Xvfb'), ':199', '-screen', '0', '1280x720x24',
                               '-nolisten', 'local', '-nolisten', 'unix', '-listen', 'tcp',
                               '-auth', str(auth), '-noreset'], env=env,
                              stdout=display_log, stderr=subprocess.STDOUT)
    try:
        ready = False
        for _ in range(50):
            if server.poll() is not None:
                break
            try:
                with socket.create_connection(('127.0.0.1', 6199), timeout=.1):
                    ready = True
                break
            except OSError:
                time.sleep(.1)
        if not ready:
            raise RuntimeError('Authenticated local X display could not start')
        raise SystemExit(subprocess.call([sys.executable, str(cache/'run_gradle.py'),
                         '-PfullPackRuntime=true',
                         '-PclientSmokeGallery='+selection,
                         ':runClientSmoke'], env=env))
    finally:
        if server.poll() is None:
            server.terminate()
        server.wait(timeout=10)
