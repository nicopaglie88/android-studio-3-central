#!/bin/bash
set -e
ROOT=~/workspace/evo4-repo/evo4
cd $ROOT
python3 - <<'PY'
import xml.etree.ElementTree as ET
ids=[e.text or "" for e in ET.parse('config/detekt/detekt-baseline.xml').getroot().iter('ID')]
assert len(ids)==277, len(ids)
bd=[i for i in ids if 'HomeDashboardLogic.kt$' in i]
assert len(bd)==2 and all('daySessions' in i for i in bd), bd
print("run849 baseline: 277 ID, 2 voci buildDashboard ancorate alla firma 847")
PY
python3 tests/host/DetektBaselineMovesE30Check.py
python3 tests/host/StaticAnalysisE28Check.py
echo ALL849DONE
