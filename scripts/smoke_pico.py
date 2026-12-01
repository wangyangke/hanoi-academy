#!/usr/bin/env python3
"""Launch on an explicit PICO serial and catch scene load errors and launch ANRs."""
import subprocess
import sys
import time
import re

if len(sys.argv) not in (2, 3) or (len(sys.argv) == 3 and sys.argv[2] != "--cold"):
    sys.exit("Usage: python3 scripts/smoke_pico.py DEVICE_SERIAL [--cold]")
serial = sys.argv[1]
timeout = 30 if len(sys.argv) == 3 else 10
def adb(*arguments):
    return subprocess.run(["adb", "-s", serial, *arguments], check=True, text=True, capture_output=True).stdout

adb("shell", "am", "force-stop", "com.spatialmath.hanoi")
log = subprocess.Popen(["adb", "-s", serial, "logcat", "-v", "brief", "-T", "1", "-s", "SpatialMath", "AndroidRuntime", "ActivityManager"], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
try:
    adb("shell", "am", "start", "-n", "com.spatialmath.hanoi/.platform.LaunchActivity")
    time.sleep(timeout)
finally:
    log.terminate()
output, _ = log.communicate(timeout=5)
bad = [line for line in output.splitlines() if
       "ANR in com.spatialmath.hanoi" in line or
       "Unable to initialize board" in line or
       "Spatial audio unavailable" in line or
       "FATAL EXCEPTION" in line]
windows = adb("shell", "dumpsys", "window", "windows")
if re.search(r"Window\{[^}]*Application Not Responding:.*com\.spatialmath\.hanoi", windows):
    bad.append("Application not responding dialog remains visible")
for line in output.splitlines():
    if "SpatialMath" in line and not line.lstrip().startswith("W/"):
        print(line)
if bad:
    print("FAIL: " + "\n".join(bad))
    sys.exit(1)
if "Board ready" not in output:
    sys.exit(f"FAIL: scene did not finish initializing within {timeout} seconds")
if "com.spatialmath.hanoi/com.pico.spatial.ui.platform.stub.SpatialStubActivity" not in windows:
    sys.exit("FAIL: independent steps window did not open")
for window in ("steps", "tasks", "guide", "replay"):
    if f"Workspace window ready: {window}" not in output:
        sys.exit(f"FAIL: independent {window} window did not finish composing")
print("PASS: scene and four independent support windows ready, no launch ANR or scene/audio load failure")
