#!/bin/bash
set -e
ROOT=~/workspace/evo4-repo/evo4; cd $ROOT
python3 - <<'PY'
import xml.dom.minidom as md
md.parse('config/detekt/detekt-baseline.xml')
txt=open('config/detekt/detekt-baseline.xml').read()
assert txt.count('<ID>')==277, txt.count('<ID>')
diario=[l for l in txt.splitlines() if 'DiarioScreen.kt$' in l]
assert len(diario)==2, len(diario)
for stale in ('// Lotto 655','// Lotto 657','// Lotto 748','// Lotto 810 (E71)'):
    assert all(stale not in l for l in diario), stale
assert txt.count('onFoodChatAnalyzePhotoBarcode: (List&lt;String&gt;, String?) -&gt; Unit = { b, _ -&gt; onFoodChatAnalyzePhoto(b) }, onFoodChatAnalyzePhotoBarcodeFixed')==2
print('BASELINE828-OK (XML valido, 277 ID, DiarioScreen ri-ancorata post-826)')
PY
python3 tests/host/StaticAnalysisE28Check.py
python3 tests/host/DiarioSolaLetturaE76Check.py
echo ALL828DONE
