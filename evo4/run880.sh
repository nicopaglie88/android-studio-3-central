#!/bin/bash
set -e
python3 ~/workspace/evo4-repo/evo4/tests/host/ManualSquares880Check.py
bash ~/workspace/evo4-repo/evo4/run879.sh
echo ALL880DONE
