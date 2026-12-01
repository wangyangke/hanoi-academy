#!/usr/bin/env python3
"""Verify the actual narration lifecycle and visible completion state."""
import sys
from spatial_capture import run_capture

if len(sys.argv) not in (2, 3) or (len(sys.argv) == 3 and sys.argv[2] != '--quick'):
    sys.exit('Usage: python3 scripts/smoke_tutorial.py PICO_SERIAL [--quick]')
quick = len(sys.argv) == 3
frames = {'tutorial-finished.png': '演示完成'} if quick else {'tutorial-running.png': '', 'tutorial-finished.png': '演示完成'}
run_capture(sys.argv[1], 'com.spatialmath.hanoi.TutorialRuntimeTest', frames, ['-e', 'quickFinish', str(quick).lower()])
