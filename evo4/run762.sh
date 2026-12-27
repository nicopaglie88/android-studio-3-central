#!/bin/bash
set -e
cd ~/workspace/evo4-repo/evo4
python3 tests/host/PersonalRecordsWiringE30Check.py
python3 tests/host/SystemToolsWiringE30Check.py
python3 tests/host/BackupExportWiringE30Check.py
python3 tests/host/DetektBaselineMovesE30Check.py
python3 tests/host/SecondaryScreensE30Check.py
echo ALL762DONE
