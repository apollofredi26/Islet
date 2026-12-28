"""Makes the fixed font files in app/src/main/res/font out of the variable Google Sans Flex.

Some phones, for example a Galaxy S24+, draw the variable file with missing and broken letters. In a fixed file
every outline is already worked out, so the phone has nothing left to calculate.

    pip install fonttools
    python3 tools/fonts/make_cuts.py
"""
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

HERE = Path(__file__).resolve().parent
OUT = HERE.parent.parent / "app/src/main/res/font"

# name: (width, roundness, optical size, weights) – the same names and weights as in ui/theme/Fonts.kt
FAMILIES = {
    "text": (100, 0, 18, range(400, 1000, 100)),
    "rounded": (100, 100, 18, range(500, 1000, 100)),
    "display": (125, 100, 40, range(600, 1000, 100)),
    "island": (104, 45, 18, range(400, 1000, 100)),
    "numbers": (110, 100, 18, range(500, 1000, 100)),
    "stretched": (130, 100, 48, range(400, 1000, 100)),
}


def cut(job):
    name, width, round_, size, weight = job
    font = TTFont(HERE / "google_sans_flex.ttf")
    font = instancer.instantiateVariableFont(font, {"wght": weight, "wdth": width, "ROND": round_, "opsz": size, "slnt": 0})
    assert "fvar" not in font and "gvar" not in font and font["OS/2"].usWeightClass == weight
    path = OUT / f"{name}_{weight}.ttf"
    font.save(path)
    return path.name, path.stat().st_size


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    jobs = [(n, wd, r, s, w) for n, (wd, r, s, weights) in FAMILIES.items() for w in weights]
    with ProcessPoolExecutor() as pool:
        for name, size in pool.map(cut, jobs):
            print(f"{name:22} {size // 1024} KB")
