#!/usr/bin/env python3
"""Fail if a Markdown file links to a relative file or image that does not exist."""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
SKIP_DIRS = {".git", "build", ".gradle", "node_modules", "_archive"}
LINK = re.compile(r"!?\[[^\]]*\]\(([^)\s]+)(?:\s+\"[^\"]*\")?\)")
FENCE = re.compile(r"^(```|~~~)")

errors = []
for md in sorted(ROOT.rglob("*.md")):
    if any(part in SKIP_DIRS for part in md.relative_to(ROOT).parts):
        continue
    in_fence = False
    for no, line in enumerate(md.read_text(encoding="utf-8").splitlines(), 1):
        if FENCE.match(line.strip()):
            in_fence = not in_fence
            continue
        if in_fence:
            continue
        for target in LINK.findall(line):
            if re.match(r"^[a-z][a-z0-9+.-]*:", target, re.I) or target.startswith("#"):
                continue  # external URL, mailto: or in-page anchor
            path = target.split("#", 1)[0]
            if path and not (md.parent / path).exists():
                errors.append(f"{md.relative_to(ROOT)}:{no}: missing {target}")

for e in errors:
    print(f"::error::{e}")
print(f"Checked Markdown links: {len(errors)} problem(s).")
sys.exit(1 if errors else 0)
