#!/usr/bin/env python3
"""Fail if a Markdown file links to a relative file, image or heading anchor that does not exist.

Anchors are checked for links to Markdown files of the repository (and in-page links), with the
heading slugs GitHub generates: lower case, punctuation removed, spaces to hyphens, and -1, -2, ...
for repeated headings. Tests: test_check_md_links.py.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
SKIP_DIRS = {".git", "build", ".gradle", "node_modules", "_archive", ".claude"}
LINK = re.compile(r"!?\[[^\]]*\]\(([^)\s]+)(?:\s+\"[^\"]*\")?\)")
FENCE = re.compile(r"^(```|~~~)")
HEADING = re.compile(r"#{1,6}\s")
SCHEME = re.compile(r"^[a-z][a-z0-9+.-]*:", re.I)
CODE_SPAN = re.compile(r"`[^`]*`")


def lines_outside_fences(text):
    """The (line number, line) pairs of a Markdown text outside fenced code blocks."""
    in_fence = False
    for no, line in enumerate(text.splitlines(), 1):
        if FENCE.match(line.strip()):
            in_fence = not in_fence
            continue
        if not in_fence:
            yield no, line


def heading_text(line):
    """The text of an ATX heading line, without its opening and optional closing #s."""
    text = line.lstrip("#").strip()
    closed = text.rstrip("#")
    if closed != text and (not closed or closed.endswith((" ", "\t"))):
        text = closed.strip()
    return text


def slug(heading):
    """The anchor GitHub generates for a heading text."""
    text = re.sub(r"\[([^\]]*)\]\([^)]*\)", r"\1", heading)  # a link keeps its text
    text = re.sub(r"<[^>]+>", "", text).lower()
    text = "".join(c for c in text if c.isalnum() or c in " -_")
    return text.replace(" ", "-")


def anchors(text):
    """Every heading anchor of a Markdown text."""
    found, seen = set(), {}
    for _, line in lines_outside_fences(text):
        if HEADING.match(line):
            base = slug(heading_text(line))
            count = seen.get(base, 0)
            seen[base] = count + 1
            found.add(base if count == 0 else f"{base}-{count}")
    return found


def problems(root):
    """One message per broken link of the Markdown files below root."""
    cache = {}

    def anchors_of(file):
        if file not in cache:
            cache[file] = anchors(file.read_text(encoding="utf-8"))
        return cache[file]

    errors = []
    for md in sorted(root.rglob("*.md")):
        if any(part in SKIP_DIRS for part in md.relative_to(root).parts):
            continue
        for no, line in lines_outside_fences(md.read_text(encoding="utf-8")):
            for target in LINK.findall(CODE_SPAN.sub("", line)):
                if SCHEME.match(target):
                    continue  # external URL or mailto:
                path, _, anchor = target.partition("#")
                file = (md.parent / path) if path else md
                where = f"{md.relative_to(root).as_posix()}:{no}"
                if not file.exists():
                    errors.append(f"{where}: missing {target}")
                elif anchor and file.suffix == ".md" and anchor not in anchors_of(file.resolve()):
                    errors.append(f"{where}: missing anchor {target}")
    return errors


def main(root=ROOT, out=sys.stdout):
    """Prints the problems below root and returns the exit code."""
    errors = problems(root)
    for e in errors:
        print(f"::error::{e}", file=out)
    print(f"Checked Markdown links: {len(errors)} problem(s).", file=out)
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
