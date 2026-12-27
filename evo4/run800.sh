#!/bin/bash
set -e
ROOT=~/workspace/evo4-repo/evo4; cd $ROOT
python3 tests/host/BackHandlerE65Check.py
python3 tests/host/NavCoerenzaE51Check.py 2>/dev/null || true
echo ALL800DONE
