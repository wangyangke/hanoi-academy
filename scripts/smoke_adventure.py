#!/usr/bin/env python3
import sys
from spatial_capture import run_capture

if len(sys.argv) != 2:
    sys.exit('Usage: python3 scripts/smoke_adventure.py PICO_SERIAL')
run_capture(sys.argv[1], 'com.spatialmath.hanoi.AdventureRuntimeTest', {'adventure-map.png': '小岛冒险地图'})
