#!/usr/bin/env python3
"""Build the LMS CSV files in app/src/main/assets/who/ from WHO's `anthro` R package.

Source: https://github.com/WorldHealthOrganization/anthro (GPL-3.0, copyright
World Health Organization), files data-raw/growthstandards/*.txt. These are the
WHO Child Growth Standards LMS tables that the package itself uses.

Only the standard library is used.

Usage:
    python3 tools/anthro_to_csv.py <dir with weianthro.txt etc.> <output dir>

Input (tab-separated, header "sex age l m s [loh]" or "sex length l m s lorh";
sex 1 = boys, 2 = girls):
    weianthro.txt  weight-for-age, by day 0..1826
    lenanthro.txt  length/height-for-age, by day 0..1826 (length below 731 days)
    hcanthro.txt   head circumference-for-age, by day 0..1826
    wflanthro.txt  weight-for-length, by length 45.0..110.0 cm

Output: wfa_boys.csv, wfa_girls.csv, lhfa_*.csv, hcfa_*.csv and wfl_*.csv, each
with the header "x,L,M,S". Numbers are copied as written in the source files.
"""
import sys
from pathlib import Path

SOURCES = {
    # output prefix: (source file, x column)
    "wfa": ("weianthro.txt", "age"),
    "lhfa": ("lenanthro.txt", "age"),
    "hcfa": ("hcanthro.txt", "age"),
    "wfl": ("wflanthro.txt", "length"),
}
SEXES = {"1": "boys", "2": "girls"}


def convert(src: Path, x_col: str) -> dict[str, list[tuple[str, str, str, str]]]:
    lines = src.read_text(encoding="utf-8").splitlines()
    header = [h.strip().lower() for h in lines[0].split("\t")]
    i_sex, i_x, i_l, i_m, i_s = (header.index(k) for k in ("sex", x_col, "l", "m", "s"))
    out: dict[str, list[tuple[str, str, str, str]]] = {"boys": [], "girls": []}
    for line in lines[1:]:
        if not line.strip():
            continue
        f = [v.strip() for v in line.split("\t")]
        x, l, m, s = f[i_x], f[i_l], f[i_m], f[i_s]
        for v in (x, l, m, s):
            float(v)  # validate
        if x_col == "length":
            x = f"{float(x):.1f}"  # 45 -> 45.0, so lengths read the same everywhere
        out[SEXES[f[i_sex]]].append((x, l, m, s))
    for sex, rows in out.items():
        xs = [float(r[0]) for r in rows]
        if xs != sorted(xs) or len(set(xs)) != len(xs):
            raise SystemExit(f"{src.name} ({sex}): x values are not strictly increasing")
    return out


def main() -> None:
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    src_dir, out_dir = Path(sys.argv[1]), Path(sys.argv[2])
    out_dir.mkdir(parents=True, exist_ok=True)
    for prefix, (name, x_col) in SOURCES.items():
        for sex, rows in convert(src_dir / name, x_col).items():
            dst = out_dir / f"{prefix}_{sex}.csv"
            with dst.open("w", encoding="utf-8", newline="\n") as f:
                f.write("x,L,M,S\n")
                f.writelines(",".join(r) + "\n" for r in rows)
            print(f"{dst.name}: {len(rows)} rows, x {rows[0][0]}..{rows[-1][0]}")


if __name__ == "__main__":
    main()
