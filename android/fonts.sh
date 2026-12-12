#!/usr/bin/env bash
# Downloads Unbounded and Manrope and cuts fixed-weight files from the variable fonts.
set -euo pipefail
mkdir -p app/src/main/res/font /tmp/vf
curl -fsSL -o /tmp/vf/unbounded.ttf "https://github.com/google/fonts/raw/main/ofl/unbounded/Unbounded%5Bwght%5D.ttf"
curl -fsSL -o /tmp/vf/manrope.ttf "https://github.com/google/fonts/raw/main/ofl/manrope/Manrope%5Bwght%5D.ttf"
pip install --quiet fonttools
python3 - <<'PY'
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
for name, weights in (("unbounded", (500, 700)), ("manrope", (400, 500, 600, 700, 800))):
    for w in weights:
        inst = instantiateVariableFont(TTFont(f"/tmp/vf/{name}.ttf"), {"wght": w})
        inst.save(f"app/src/main/res/font/{name}_{w}.ttf")
        print("font", name, w)
PY
