#!/usr/bin/env python3
"""RCT-593 regression gate for the validator test-suite corpus.

The CorpusRecorderExtension (enabled with -Drct.corpus.dir=DIR) records, per test, every RDAP
validation result (code, value, message, http status) and validation group. This script
normalizes that output (order-independent) and compares it with the committed baseline.

  python3 corpus.py normalize DIR baseline/test-suite.txt.gz
  python3 corpus.py compare   DIR baseline/test-suite.txt.gz
"""
import gzip
import os
import re
import sys

# Parameterized tests feed java.util.Set.of(...) inputs whose iteration order is randomized per
# JVM, so string arrays echoed back in result values can legitimately differ in order only.
STRING_ARRAY = re.compile(r'\[("(?:[^"\\]|\\.)*"(?:,"(?:[^"\\]|\\.)*")*)\]')

ITEM = re.compile(r'"(?:[^"\\]|\\.)*"')


def order_insensitive(lines):
    def sort_items(m):
        return "[" + ",".join(sorted(ITEM.findall(m.group(1)))) + "]"
    return sorted(STRING_ARRAY.sub(sort_items, line) for line in lines)


def load_dir(path):
    blocks = {}
    current = None
    for root, _, files in os.walk(path):
        for name in files:
            with open(os.path.join(root, name), encoding="utf-8") as fh:
                for line in fh:
                    line = line.rstrip("\n")
                    if line.startswith("## "):
                        current = line[3:]
                        blocks.setdefault(current, [])
                    elif current is not None:
                        blocks[current].append(line)
    return {k: sorted(v) for k, v in blocks.items()}


def dump(blocks):
    out = []
    for key in sorted(blocks):
        out.append("## " + key)
        out.extend(blocks[key])
    return "\n".join(out) + "\n"


def load_baseline(path):
    blocks = {}
    current = None
    with gzip.open(path, "rt", encoding="utf-8") as fh:
        for line in fh:
            line = line.rstrip("\n")
            if line.startswith("## "):
                current = line[3:]
                blocks[current] = []
            else:
                blocks[current].append(line)
    return blocks


def main():
    cmd, src, baseline = sys.argv[1:4]
    actual = load_dir(src)
    if cmd == "normalize":
        with gzip.GzipFile(baseline, "wb", mtime=0) as fh:
            fh.write(dump(actual).encode("utf-8"))
        print(f"wrote {len(actual)} test entries to {baseline}")
        return 0
    expected = load_baseline(baseline)
    diffs = 0
    reordered = 0
    for key in sorted(set(expected) | set(actual)):
        exp, act = expected.get(key), actual.get(key)
        if exp != act and exp is not None and act is not None \
                and order_insensitive(exp) == order_insensitive(act):
            reordered += 1
        elif exp != act:
            diffs += 1
            print(f"DIFF {key}\n  expected: {exp}\n  actual:   {act}")
    total = len(set(expected) | set(actual))
    print(f"{total} test entries compared, {diffs} differences "
          f"({reordered} Set.of input-order-only matches)")
    return 1 if diffs else 0


if __name__ == "__main__":
    sys.exit(main())
