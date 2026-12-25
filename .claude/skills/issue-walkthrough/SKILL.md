---
name: issue-walkthrough
description: Work through a list of issues (design-review findings, bugs, doc inconsistencies) one at a time with the user deciding each fix. Use when the user asks to go through multiple issues "one by one", or when a review produced several findings that need individual decisions.
---

# Issue walkthrough

Handle a list of issues strictly one at a time. Never batch decisions or fixes.

## Loop (per issue)

1. **Describe** the problem:
   - what is wrong, with exact references (`file:line`, LLD/HLD section, task card ID);
   - why it matters: a concrete failure scenario or the contradiction it causes;
   - every place that is affected (docs, code, CI, task cards).
2. **Offer options** (usually 2–3):
   - for each one: what changes, where, and the trade-offs;
   - mark one as **Recommended** and give the reason;
   - "leave as is / defer" is a valid option when that is reasonable.
3. **Wait** for the user's decision. End the turn. Do not edit anything for this issue before the user decides. If the user asks questions or picks a variant, refine and confirm before you edit.
4. **Apply** the chosen fix:
   - change every affected place consistently (HLD ↔ LLD ↔ implementation plan ↔ CI);
   - keep document revision tables in sync when the project convention requires it (see below);
   - for docs, run `python3 .github/scripts/check_md_links.py`; for code, run the build;
   - report briefly what changed (files and sections).
5. **Move on** to the next issue: say "Issue N/M" and start again at step 1.

## Rules

- Keep a numbered list of the issues and show progress (`Issue 2/6`).
- If the fix for one issue changes or makes obsolete a later issue, say so before you present that issue.
- Do not commit unless the user asks. When the user asks, follow the repository's commit conventions.
- If you find a new issue while you work, add it to the end of the list and tell the user. Do not fix it silently.
- At the end, give a short summary: each issue → decision → files changed.

## Testotter conventions

- The LLD is normative. A design change must update the HLD, the LLD and `docs/implementation-plan.md` together.
- For a group of fixes in one review round, add a single new revision row (for example 2.3) to each changed doc and bump its `Version` / `Last Updated`. Do not add one row per issue. Agree the version number with the user at the first doc edit.
