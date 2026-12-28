#!/bin/bash
set -e
ROOT=~/workspace/evo4-repo/evo4; cd $ROOT
python3 tests/host/DetektBaselineMovesE30Check.py
python3 tests/host/StaticAnalysisE28Check.py
echo ALL812DONE
