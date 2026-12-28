#!/bin/bash
set -e
ROOT=~/workspace/evo4-repo/evo4
cd $ROOT
python3 tests/host/SedutaTrimpCaller858Check.py
bash run860.sh
echo ALL861DONE
