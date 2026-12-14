#!/usr/bin/env python3
"""Build the LMS tables in app/src/main/assets/ from their published sources.

Only the standard library is used. Usage:

    python3 tools/growth_tables.py <anthro dir> <anthroplus dir> <cdc dir> <assets dir>

Sources (see the README files written next to the tables for versions and licences):

  anthro dir      WHO's R package `anthro`, data-raw/growthstandards/:
                  weianthro.txt, lenanthro.txt, hcanthro.txt (by day, 0..1826),
                  wflanthro.txt (by length, 45..110 cm). GPL-3, (c) WHO.
  anthroplus dir  WHO's R package `anthroplus`, data-raw/growthstandards/:
                  wfawho2007.txt (61..120 months), hfawho2007.txt (61..228 months).
                  GPL (>= 3), (c) WHO.
  cdc dir         CDC 2000 growth charts, https://www.cdc.gov/growthcharts/data/zscore/:
                  wtageinf.csv, lenageinf.csv, hcageinf.csv, wtleninf.csv (birth..36 months),
                  wtage.csv, statage.csv (2..20 years). US government work, public domain.

Every output file has the header "x,L,M,S". x is age in days, or length in cm.
Monthly ages are converted with WHO's and CDC's 30.4375 days per month, so the
tables join up: WHO's 2007 reference starts at 60 months = day 1826.25, right
after the 0-5 standards end at day 1826. L, M and S are copied as written.
"""
import csv
import io
import sys
from pathlib import Path

DAYS_PER_MONTH = 30.4375
SEXES = {"1": "boys", "2": "girls"}

# output path -> (source dir key, file, x column, x is in months, last x kept or None)
# The WHO 2007 files carry one row past the reference's end (121 and 229 months) for
# interpolation only; anthroplus gives no z-scores there, so those rows are dropped.
WHO_TABLES = {
    "who/wfa": ("anthro", "weianthro.txt", "age", False, None),
    "who/lhfa": ("anthro", "lenanthro.txt", "age", False, None),
    "who/hcfa": ("anthro", "hcanthro.txt", "age", False, None),
    "who/wfl": ("anthro", "wflanthro.txt", "length", False, None),
    "who/wfa2007": ("anthroplus", "wfawho2007.txt", "age", True, 120),
    "who/lhfa2007": ("anthroplus", "hfawho2007.txt", "age", True, 228),
}
CDC_TABLES = {
    "cdc/wfa_infant": ("cdc", "wtageinf.csv", "agemos", True, None),
    "cdc/lhfa_infant": ("cdc", "lenageinf.csv", "agemos", True, None),
    "cdc/hcfa_infant": ("cdc", "hcageinf.csv", "agemos", True, None),
    "cdc/wfl_infant": ("cdc", "wtleninf.csv", "length", False, None),
    "cdc/wfa_child": ("cdc", "wtage.csv", "agemos", True, None),
    "cdc/lhfa_child": ("cdc", "statage.csv", "agemos", True, None),
}


def read_rows(path: Path) -> list[dict[str, str]]:
    text = path.read_bytes().decode("utf-8-sig").replace("\r\n", "\n").replace("\r", "\n")
    delimiter = "\t" if path.suffix == ".txt" else ","
    reader = csv.reader(io.StringIO(text), delimiter=delimiter)
    header = [h.strip().lower() for h in next(reader)]
    return [dict(zip(header, (v.strip() for v in r))) for r in reader if r and r[0].strip()]


def x_text(value: str, in_months: bool, is_length: bool) -> str:
    v = float(value)
    if in_months:
        return repr(v * DAYS_PER_MONTH)  # exact: 30.4375 is a binary fraction
    if is_length:
        return f"{v:.1f}"
    return str(int(v)) if v == int(v) else repr(v)


def convert(src: Path, x_col: str, in_months: bool, last: float | None) -> dict[str, list[tuple[str, ...]]]:
    out: dict[str, list[tuple[str, ...]]] = {"boys": [], "girls": []}
    for row in read_rows(src):
        if row["sex"] not in SEXES or (last is not None and float(row[x_col]) > last):
            continue
        l, m, s = row["l"], row["m"], row["s"]
        for v in (row[x_col], l, m, s):
            float(v)  # validate
        out[SEXES[row["sex"]]].append((x_text(row[x_col], in_months, x_col == "length"), l, m, s))
    for sex, rows in out.items():
        xs = [float(r[0]) for r in rows]
        if not xs or xs != sorted(xs) or len(set(xs)) != len(xs):
            raise SystemExit(f"{src.name} ({sex}): x values are missing or not strictly increasing")
    return out


def main() -> None:
    if len(sys.argv) != 5:
        raise SystemExit(__doc__)
    dirs = {"anthro": Path(sys.argv[1]), "anthroplus": Path(sys.argv[2]), "cdc": Path(sys.argv[3])}
    assets = Path(sys.argv[4])
    for name, (key, file, x_col, in_months, last) in {**WHO_TABLES, **CDC_TABLES}.items():
        for sex, rows in convert(dirs[key] / file, x_col, in_months, last).items():
            dst = assets / f"{name}_{sex}.csv"
            dst.parent.mkdir(parents=True, exist_ok=True)
            with dst.open("w", encoding="utf-8", newline="\n") as f:
                f.write("x,L,M,S\n")
                f.writelines(",".join(r) + "\n" for r in rows)
            print(f"{dst.relative_to(assets)}: {len(rows)} rows, x {rows[0][0]}..{rows[-1][0]}")


if __name__ == "__main__":
    main()
