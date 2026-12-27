#!/bin/bash
set -e
cd ~/workspace/evo4-repo/evo4
python3 tests/host/FoodToolsWiringE30Check.py
python3 tests/host/DetektBaselineMovesE30Check.py
python3 tests/host/AnalysisHealthWiringE30Check.py
python3 tests/host/FoodChatWiringLengthE30Check.py
echo ALL792DONE
