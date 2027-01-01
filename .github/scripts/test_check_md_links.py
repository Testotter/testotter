"""Tests of check_md_links.py. Run: python3 -m unittest discover -s .github/scripts"""
import io
import pathlib
import tempfile
import unittest

import check_md_links as checker


class HeadingTextTest(unittest.TestCase):
    def test_strips_the_opening_hashes(self):
        self.assertEqual(checker.heading_text("## 5. Policy and audit"), "5. Policy and audit")

    def test_strips_a_closing_sequence_after_a_space(self):
        self.assertEqual(checker.heading_text("### Title ###"), "Title")

    def test_keeps_hashes_that_belong_to_the_text(self):
        self.assertEqual(checker.heading_text("## C#"), "C#")

    def test_a_heading_of_hashes_only_is_empty(self):
        self.assertEqual(checker.heading_text("## ##"), "")


class SlugTest(unittest.TestCase):
    def test_lower_case_without_punctuation(self):
        self.assertEqual(
            checker.slug("26. Configuration (`testotter.yaml`)"), "26-configuration-testotteryaml")

    def test_keeps_hyphens_underscores_and_letters(self):
        self.assertEqual(checker.slug("What do L0–L3 mean?"), "what-do-l0l3-mean")
        self.assertEqual(checker.slug("snake_case and kebab-case"), "snake_case-and-kebab-case")

    def test_links_and_html_keep_their_text(self):
        self.assertEqual(checker.slug("See [the spec](spec.md) <em>now</em>"), "see-the-spec-now")


class AnchorsTest(unittest.TestCase):
    def test_repeated_headings_are_numbered(self):
        self.assertEqual(checker.anchors("# A\n## A\n### A\n"), {"a", "a-1", "a-2"})

    def test_headings_in_fences_do_not_count(self):
        self.assertEqual(checker.anchors("# Real\n```yaml\n# comment\n```\n~~~\n# x\n~~~\n"), {"real"})

    def test_a_hash_without_a_space_is_no_heading(self):
        self.assertEqual(checker.anchors("#hashtag\n####### seven\n"), set())


class ProblemsTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = pathlib.Path(self.tmp.name)

    def tearDown(self):
        self.tmp.cleanup()

    def write(self, path, text):
        file = self.root / path
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(text, encoding="utf-8")

    def test_valid_links_have_no_problems(self):
        self.write(
            "docs/a.md", "# A\n## Part two\n[b](b.md#b) [b again](b.md#b) [self](#part-two) [img](pic.png)\n")
        self.write("docs/b.md", "# B\n")
        self.write("docs/pic.png", "")
        self.write("README.md", "[a](docs/a.md) [web](https://example.com) [mail](mailto:x@y.z)\n")

        self.assertEqual(checker.problems(self.root), [])

    def test_reports_a_missing_file(self):
        self.write("docs/a.md", "text\n\n[gone](gone.md)\n")

        self.assertEqual(checker.problems(self.root), ["docs/a.md:3: missing gone.md"])

    def test_reports_a_missing_anchor_in_another_file_and_in_the_same_file(self):
        self.write("a.md", "# A\n[b](b.md#nope)\n[self](#nope)\n")
        self.write("b.md", "# B\n")

        self.assertEqual(
            checker.problems(self.root),
            ["a.md:2: missing anchor b.md#nope", "a.md:3: missing anchor #nope"])

    def test_anchors_of_other_files_are_not_checked(self):
        self.write("a.md", "[code](Main.java#L10)\n")
        self.write("Main.java", "class Main {}\n")

        self.assertEqual(checker.problems(self.root), [])

    def test_ignores_code_fences_code_spans_and_skipped_directories(self):
        self.write("a.md", "```\n[x](gone.md)\n```\n`[y](gone.md)`\n")
        self.write("build/b.md", "[x](gone.md)\n")
        self.write(".claude/worktrees/c.md", "[x](gone.md)\n")

        self.assertEqual(checker.problems(self.root), [])

    def test_main_prints_problems_and_returns_the_exit_code(self):
        self.write("a.md", "[gone](gone.md)\n")
        out = io.StringIO()

        self.assertEqual(checker.main(self.root, out), 1)
        self.assertEqual(
            out.getvalue(),
            "::error::a.md:1: missing gone.md\nChecked Markdown links: 1 problem(s).\n")

    def test_main_returns_zero_without_problems(self):
        self.write("a.md", "# A\n")
        out = io.StringIO()

        self.assertEqual(checker.main(self.root, out), 0)
        self.assertEqual(out.getvalue(), "Checked Markdown links: 0 problem(s).\n")


if __name__ == "__main__":
    unittest.main()
