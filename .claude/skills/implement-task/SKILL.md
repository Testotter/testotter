---
name: implement-task
description: Implement the next Testotter task card from docs/implementation-plan.md end to end — pick the task, branch, implement, build, open a PR, and clean up after merge. Use when the user asks to start, continue or resume the implementation, implement a task card (e.g. "T1.2"), or says a task PR was merged.
---

# Implement a task card

The user merges PRs. You do everything else in this loop. `AGENTS.md` (rules) and `docs/LLD.md` (normative design) always apply; this skill adds the workflow.

If `CLAUDE.local.md` describes how to run `gh` or `git` on this machine (for example an environment prefix), use that form for every `gh` call and every `git` command that talks to GitHub (`fetch`, `pull`, `push`, `ls-remote`).

## 1. Pre-implementation

1. Start from an up-to-date main:
   - `git status` must be clean. If it isn't, stop and ask; never discard the user's changes.
   - `git checkout main && git pull --ff-only`.
2. Find the next task:
   - Every task card has a **Status** line (plan §2.2): `todo`, `in review — PR #n` or `done — PR #n`. Cross-check with `gh pr list --state all` and the commit subjects on main (they start with the task ID).
   - The next task is the first `todo` card in plan order whose `Depends on` tasks are all `done`. A card's **Note** can move it earlier (T0.6, T0.7 and T0.8 run before T0.3).
   - If a merged task is still marked `in review`, the post-merge status update (step 4) is missing. Do it on the new branch as part of this task's commit.
   - If the user named a task, use it, but check its dependencies first.
   - If a task is already satisfied by the repo (for example the CI workflow of T0.2), verify its acceptance criteria. Then tell the user what is still missing, or that it can be closed, and ask how to record it.
3. Read the task card, every LLD section it cites, and the related HLD parts. List the acceptance criteria. Each one needs a test, or for one-off checks, evidence for the PR.
4. Create the branch `t<id>-<slug>` from main, for example `t1.2-clause-parser`. If the previous task's status still says `in review`, set it to `done — PR #n` on this branch first (step 4).
5. Tell the user in one or two lines which task you are starting, and continue without waiting.

## 2. Implementation

- **Normative LLD.** Implement what the LLD and the task card say. If they conflict, are ambiguous, or need a design decision the docs don't make, stop. Present it with the `issue-walkthrough` skill (problem, options, recommendation), wait for the decision, then update the docs in the same PR (plan rule 2.1.6).
- **Scope.** Change only the modules listed in the task card. If another module must change, say why in the PR description.
- **Tests first.** For every acceptance criterion, write a test that would fail without the change.
  - Use JUnit Jupiter 6 + AssertJ.
  - Golden files go in `src/test/resources/golden/`.
  - Verifier and lint rules need one positive and one negative fixture each.
  - Use deterministic data and an injected `Clock`. No network in tests (live tests are tagged `@Tag("live")`).
- **Coverage.**
  - Cover every line and branch you add. The JaCoCo gate in `check` enforces at least 85% line coverage on `testotter-core` and `testotter-engine` and at least 80% elsewhere (LLD §20, once T0.6 is done).
  - Code that is truly unreachable may stay uncovered, but list it in the PR with a reason.
  - Never lower a threshold, and never exclude code just to pass the gate.
  - Coverage is a floor, not the goal: test behaviour and edge cases, not lines.
- **Code style.**
  - Java 21. Records for data, with `List.copyOf` (or similar) in compact constructors.
  - Sealed types where the LLD lists closed sets.
  - No Lombok.
  - Javadoc on public types and methods (the `javadoc` task runs in `build`).
  - Error Prone runs with `-Werror`; Checkstyle (T0.7), PMD and CPD (T0.8) fail on any violation. Fix findings; don't suppress them. If a suppression is unavoidable, scope it narrowly and justify it (a code comment, or a reason comment in `config/checkstyle/suppressions.xml` / `config/pmd/ruleset.xml`).
  - Packages per LLD §3.2.
  - **Portable output** (AGENTS.md): write `\n`, UTF-8 and `/` paths explicitly; never `System.lineSeparator()`, `%n`, default pretty printers or the default charset. Golden files are LF (`.gitattributes eol=lf`), so any platform-dependent output fails only on Windows.
- **Dependencies.** Declare every dependency in `gradle/libs.versions.toml`.
  - Use the latest stable release from Maven Central (check `maven-metadata.xml`; skip `-M`/`-RC` versions).
  - Stay within LLD §21 and the module rules of §3.1. A library outside §21 is a design decision: ask first.
- **Remove placeholders.** Delete a module's `PlaceholderTest` once the module has real tests.
- **Negative checks.** Some acceptance criteria require proving that a check fails (for example an ArchUnit rule). Prove it with a temporary change, revert the change, and record the evidence in the PR description.
- **Build.** Run `./gradlew spotlessApply` as its own invocation, then `./gradlew build` (running both in one parallel invocation can crash Error Prone, because Spotless rewrites files javac is reading). Add `./gradlew functionalTest` for plugin tasks. Redirect the output to a file under `/tmp` and inspect it with `grep`/`tail`. Fix the root cause of any failure. Never weaken a test, add `@Disabled`, or lower a threshold.
- **Long tasks.** Give the user a short progress note when something notable happens: a finding, a decision you made within the docs, or a change of plan.

## 3. Post-implementation

1. Final checks:
   - `./gradlew clean build` is green.
   - `python3 .github/scripts/check_md_links.py` passes if docs changed.
   - `git status` shows no stray files.
2. Commit everything as **one** commit on the feature branch:
   - Subject: `T<id> <task title>`.
   - Body: short bullets of what changed, plus any design changes.
   - Check that the author is the repository-local git identity (`git log -1 --format='%an <%ae>'`).
3. Push the branch with `git push -u origin <branch>`.
4. Open the PR with `gh pr create --base main`. Title: `T<id> <task title>`. Set its milestone and labels in the same call:
   - `--milestone` is the task's plan milestone, titled exactly like its heading in the plan (T6.5 → `M6 — Engine, Configuration, CLI, Governance`).
   - `--label` is `enhancement` (`documentation` or `bug` when that fits better), plus `java` if Java code changes, plus one `module: <name>` per `testotter-<name>` module the PR changes (e.g. `module: cli`). Don't create new labels or milestones without asking.
   Then set the task's Status line to `in review — PR #<n>`, amend the commit (`git commit --amend --no-edit`) and run `git push --force-with-lease`. The body contains:
   - **Task** and **LLD sections implemented**;
   - a table **Acceptance criterion → test name or evidence**;
   - **Design changes**, if any: which issue was decided, how, and which doc sections changed;
   - **Coverage**: line and branch coverage per changed module (from `build/reports/jacoco/test/jacocoTestReport.xml`), and any uncovered code with its reason;
   - **Notes**: deviations, follow-ups, modules touched outside the card.
5. Watch CI with `gh pr checks <n> --watch`, run in the background.
   - PR CI runs Linux only during Phase 1. Once per milestone, on the branch of the PR that completes it (in a stack, the top branch), also run the cross-platform job before the merge: `gh workflow run ci.yml --ref <branch>`, then watch it with `gh run watch <id>`. Report its result with the PR; a macOS job that GitHub never starts ("not acquired by Runner") is a capacity problem: rerun it once with `gh run rerun <id> --failed` and report it if it fails again. Locally, `-Dline.separator=\r\n` on the test JVM reproduces most Windows line-ending failures.
   - The SonarQube Cloud quality gate is a required check: fix its new issues and coverage findings the same way as build failures. If any check fails, fix it, amend the single commit (`git commit --amend`), and run `git push --force-with-lease`.
6. Report the PR URL and CI status to the user, then stop. Never merge a PR yourself.

## Stacked PRs (only when the user approved a stacked series)

The user may approve implementing several dependent tasks at once (plan rule 2.1.3). The first M0 series was approved: T0.7 → T0.8 → T0.3 → T0.4 → T0.5.

- **Branching.** Create each task branch from the previous task's branch, and open its PR with `--base <previous branch>`, so the PR shows only its own task. Every PR is still one commit, and still sets its own task's Status line. Add `Stacked on #<n>` at the top of the PR body.
- **Changes requested on a lower PR.** Amend the lower branch first. Then, for each branch above it, in order, run `git rebase --onto <lower> <old lower tip> <upper>` and `git push --force-with-lease`.
- **After a lower PR is merged** (rebase- or squash-merged, so it has new hashes on main):
  1. Update main.
  2. While the merged branch still exists locally, run `git rebase --onto main <merged branch> <next branch>`.
  3. Retarget the next PR with `gh pr edit <n> --base main`, then run `git push --force-with-lease`.
  4. Only then delete the merged branch, locally and on GitHub. Deleting a PR's base branch on GitHub closes that PR, so retarget first.
  5. Repeat for the rest of the stack: each next branch is rebased onto the branch just below it (`git rebase --onto <rebased lower> <old lower tip> <upper>`).
  6. Watch CI on every rebased PR.
- **Merging the stack.** A PR whose base is another stack branch merges into that branch, not into main. In the first series, #9–#12 were merged that way and had to be landed again on main through #14. When the user asks how to merge a stack, recommend one of these:
  - **All at once:** retarget only the top PR to main (`gh pr edit <top> --base main`) and rebase-merge it, so main gets one commit per task; then close the lower PRs with "Merged via #<top>".
  - **One at a time, bottom-up:** after each merge, follow the steps above, so the next PR targets main before it is merged.
  - Before the user merges, check that the PR being merged has base `main`. If a PR merged into a stack branch anyway, replay its commits onto main in a new PR (`git rebase --onto main <commit already on main> <top branch>`), and delete the stack branches only after `git diff` against main is empty.
- **Status lines.** Each branch carries the Status updates of the PRs below it. Mark a task `done` in the lowest open PR once its PR is merged; if no PR is open, use a status-only PR.

## 4. Post-merge (when the user says the PR is merged)

1. Confirm the PR is merged: `gh pr view <n> --json state,mergedAt`.
2. Update main: `git checkout main && git pull --ff-only && git fetch --prune`.
3. Delete the feature branch:
   - PRs may be rebase- or squash-merged, so the branch commits get new hashes on main. Before deleting, check that `git diff main <branch>` is empty. If it isn't, stop and show the difference.
   - Then run `git branch -D <branch>`, and `git push origin --delete <branch>` if the remote branch still exists.
4. Set the merged task's Status line to `done — PR #<n>`, and update the milestone's Status in plan §3 (`<n>/<m> done`, or `done <date>` with the merge date once its last task is merged) and the Phase 1 total:
   - Normally commit this as part of the next task: it goes on the next feature branch, in that task's single commit (see step 1.4).
   - If no task follows, or the user said to stop, open a status-only PR instead. Use branch `status-t<id>` and subject `Mark T<id> done`.
   - Never commit to main directly.
5. Continue with step 1 for the next task, unless the user said to stop.

## When to stop and ask

- Any doc conflict, ambiguity or design decision. Use the `issue-walkthrough` skill.
- A new library outside LLD §21, or a change outside the task's modules that is more than trivial.
- CI or build failures whose cause you can't find.
- Anything destructive or outward-facing beyond this loop: force-pushing main, deleting branches other than the merged feature branch, changing repository settings, publishing artifacts.
