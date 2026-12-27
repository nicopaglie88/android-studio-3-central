#!/bin/bash
set -e
cd ~/workspace/evo4-repo/evo4
python3 tests/host/GhRawPersistenceE30Check.py
python3 tests/host/SecondaryScreensE30Check.py
python3 tests/host/GhRawSessionWiringE30Check.py
python3 tests/host/NeonSessionWiringE30Check.py
echo ALL757DONE
