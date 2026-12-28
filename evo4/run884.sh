#!/bin/bash
set -e
python3 ~/workspace/evo4-repo/evo4/tests/host/CorrezioniK884Check.py
bash ~/workspace/evo4-repo/evo4/run883.sh
echo ALL884DONE
