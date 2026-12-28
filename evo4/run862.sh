#!/bin/bash
set -e
ROOT=~/workspace/evo4-repo/evo4
cd $ROOT
python3 tests/host/SedutaTrimpCallerType862Check.py
python3 tests/host/SedutaTrimpCaller858Check.py
bash run861.sh
echo ALL862DONE
