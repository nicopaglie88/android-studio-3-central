#!/bin/bash
set -e
ROOT=~/workspace/evo4-repo/evo4
cd $ROOT
python3 tests/host/TestiChiari866Check.py
bash run865.sh
echo ALL866DONE
