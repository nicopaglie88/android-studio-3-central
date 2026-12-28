#!/bin/bash
set -e
python3 $HOME/workspace/evo4-repo/evo4/tests/host/AltroCompattoV410Check.py
python3 $HOME/workspace/evo4-repo/evo4/tests/host/AltroCompattoE55Check.py
echo ALL809DONE
