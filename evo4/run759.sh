#!/bin/bash
set -e
cd ~/workspace/evo4-repo/evo4
python3 tests/host/DetektBaselineMovesE30Check.py
python3 tests/host/StaticAnalysisE28Check.py
python3 tests/host/SecondaryScreensE30Check.py
echo ALL759DONE
