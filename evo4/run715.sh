#!/bin/bash
set -e
python3 tests/host/StaticAnalysisE28Check.py
bash run714.sh 2>&1 | tail -n 8
echo ALL715DONE
