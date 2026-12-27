#!/bin/bash
set -e
cd ~/workspace/evo4-repo/evo4
python3 tests/host/AccountAuthWiringE30Check.py
python3 tests/host/TechnicalToolsWiringE30Check.py
python3 tests/host/DetektBaselineMovesE30Check.py
echo ALL794DONE
