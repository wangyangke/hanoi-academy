"""Actual-device instrumentation plus spatial compositor/OCR assertions (macOS)."""
import os
import platform
import select
import subprocess
import time
import uuid
from pathlib import Path


def run_capture(serial, test_class, expected, extra_args=()):
    if platform.system() != 'Darwin':
        raise SystemExit('Visual OCR assertions require macOS Vision; run instrumentation and inspect frames on other hosts.')
    adb = ['adb', '-s', serial]
    subprocess.run(adb + ['shell', 'am', 'force-stop', 'com.spatialmath.hanoi'], check=True)
    log = subprocess.Popen(adb + ['logcat', '-v', 'brief', '-T', '1', '-s', 'SpatialMath'], stdout=subprocess.PIPE, bufsize=0)
    token = str(uuid.uuid4())
    test = subprocess.Popen(adb + ['shell', 'am', 'instrument', '-w', '-e', 'captureToken', token, *extra_args, '-e', 'class', test_class,
                                  'com.spatialmath.hanoi.test/androidx.test.runner.AndroidJUnitRunner'], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    buffer = b''
    captures = set()
    started = time.monotonic()
    try:
        while test.poll() is None:
            if time.monotonic() - started > 120:
                test.terminate()
                raise SystemExit('FAIL: spatial runtime test timed out')
            ready, _, _ = select.select([log.stdout], [], [], .2)
            if ready:
                buffer += os.read(log.stdout.fileno(), 65536)
                while b'\n' in buffer:
                    line, buffer = buffer.split(b'\n', 1)
                    for name in expected:
                        if ('Spatial capture ' + token + '|' + name).encode() in line and name not in captures:
                            path = Path('docs/screenshots') / name
                            for _ in range(2):
                                with path.open('wb') as target:
                                    subprocess.run(adb + ['exec-out', 'screencap', '-p'], stdout=target, check=True)
                            subprocess.run(adb + ['shell', 'run-as', 'com.spatialmath.hanoi', 'touch', f'files/capture-{token}-{name}.done'], check=True)
                            captures.add(name)
                            print(f'Captured {path} at {time.monotonic() - started:.1f}s', flush=True)
        output, _ = test.communicate(timeout=5)
        print(output)
        if 'OK (1 test)' not in output or captures != set(expected):
            raise SystemExit('FAIL: runtime test or compositor capture failed')
        for name, phrase in expected.items():
            if phrase:
                subprocess.run(['swift', 'scripts/check_tutorial_frame.swift', str(Path('docs/screenshots') / name), phrase], check=True)
    finally:
        if test.poll() is None:
            test.terminate()
        log.terminate()
        log.wait(timeout=5)
