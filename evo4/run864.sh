#!/bin/bash
set -e
ROOT=~/workspace/evo4-repo/evo4
cd $ROOT
python3 tests/host/DiarioGoalPlain864Check.py
bash run863.sh
echo ALL864DONE
