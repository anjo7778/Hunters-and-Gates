"""Run a local acceptance command with an authenticated software X display."""
from pathlib import Path
import ctypes
import os
import secrets
import subprocess
import sys
import tempfile
import time

root = Path('/workspace/scratch/88cd5a588ced/toolchain/x11')
display = int(os.environ.get('HG_XVFB_DISPLAY', '97'))
if not 90 <= display <= 199:
    raise SystemExit('Use an isolated display number between 90 and 199')
env = os.environ.copy()
env['DISPLAY'] = f'127.0.0.1:{display}'
env['PATH'] = str(root / 'runtime/usr/bin') + ':' + env['PATH']
env['XKB_CONFIG_ROOT'] = str(root / 'runtime/usr/share/X11/xkb')
env['LIBGL_ALWAYS_SOFTWARE'] = '1'
with tempfile.TemporaryDirectory(prefix='hg-display-', dir=root) as temporary:
    env['XAUTHORITY'] = str(Path(temporary) / 'authority')
    Path(env['XAUTHORITY']).touch()
    subprocess.run([str(root / 'runtime/usr/bin/xauth'), '-f', env['XAUTHORITY'], 'add', env['DISPLAY'], 'MIT-MAGIC-COOKIE-1', secrets.token_hex(16)], env=env, check=True)
    server = subprocess.Popen([str(root / 'runtime/usr/bin/Xvfb'), f':{display}', '-screen', '0', '1280x720x24', '-listen', 'tcp', '-nolisten', 'unix', '-nolisten', 'local', '-auth', env['XAUTHORITY']], env=env)
    try:
        # The sandbox permits local TCP while native Unix display sockets are
        # unavailable. Both server and client run in this same command session.
        os.environ['XAUTHORITY'] = env['XAUTHORITY']
        x11 = ctypes.CDLL('libX11.so.6')
        x11.XOpenDisplay.argtypes = [ctypes.c_char_p]
        x11.XOpenDisplay.restype = ctypes.c_void_p
        x11.XCloseDisplay.argtypes = [ctypes.c_void_p]
        ready = False
        for _ in range(50):
            if server.poll() is not None:
                break
            connection = x11.XOpenDisplay(env['DISPLAY'].encode())
            if connection:
                x11.XCloseDisplay(connection)
                ready = True
                break
            time.sleep(0.1)
        if not ready:
            raise SystemExit('Authenticated native X display failed to start')
        if len(sys.argv) < 2:
            raise SystemExit('Pass the acceptance command to run')
        result = subprocess.run(sys.argv[1:], env=env)
        raise SystemExit(result.returncode)
    finally:
        server.terminate()
        try:
            server.wait(timeout=5)
        except subprocess.TimeoutExpired:
            server.kill()
            server.wait(timeout=5)
