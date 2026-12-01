#!/usr/bin/env python3
import sys
from spatial_capture import run_capture

if len(sys.argv) != 2:
    sys.exit('Usage: python3 scripts/smoke_collection.py PICO_SERIAL')
run_capture(sys.argv[1], 'com.spatialmath.hanoi.CollectionRuntimeTest', {
    'collection-medals.png': '三环小能手',
    'collection-records.png': '我的成绩榜',
})
