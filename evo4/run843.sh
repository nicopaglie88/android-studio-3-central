#!/bin/bash
set -e
ROOT=~/workspace/evo4-repo/evo4; cd $ROOT
python3 tests/host/MealDelegateCompile844Check.py
python3 tests/host/MealDelegate839Check.py
python3 tests/host/EvoluzioneVmTooManyFunctions842Check.py
python3 tests/host/DetektBaselineVm840Check.py
echo ALL843DONE
