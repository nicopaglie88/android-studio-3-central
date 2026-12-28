#!/bin/bash
set -e
ROOT=~/workspace/evo4-repo/evo4; cd $ROOT
python3 - <<'PY'
import xml.dom.minidom as md
txt=open('config/detekt/detekt-baseline.xml').read()
md.parse('config/detekt/detekt-baseline.xml')
assert txt.count('<ID>')==277, txt.count('<ID>')
for s in ('onRemovePersonalFood: (String)','onUpdatePersonalFood: (String, Double?, Double?, Double?, Double?)','onFoodChatRemovePersonalFood: (String)','onFoodChatUpdatePersonalFood: (String, Double?, Double?, Double?, Double?)','TooManyFunctions:FoodChatViewModel.kt$FoodChatViewModel'):
    assert txt.count(s)>=1, s
print('BASELINE818-OK (XML valido, 277 ID, voci 816 ancorate)')
PY
python3 tests/host/StaticAnalysisE28Check.py
echo ALL818DONE
