# CLAUDE.md

## Git (strict)
- NEVER run `git commit`, `git push`, `git rebase`, `git reset`, `git stash`, `git checkout -- <file>` or any other command that creates commits or rewrites history. Mehmet does all commits.
- After each step, stop and give: (1) a short summary of what changed in which files and why, (2) a ready-to-use commit message in Conventional Commits format (`feat: ...`, `fix: ...`, `chore: ...`).
- Wait for Mehmet to confirm he committed before starting the next step, so each commit holds exactly one step.
- If a skill, plugin or plan (e.g. Superpowers) includes a commit step, do not commit; propose the message instead.

## Communication
- Talk to Mehmet in Turkish. Code, identifiers, comments and commit messages in English.
- Default to ultra-short, direct "Caveman" style answers (no filler, bullet fragments only).
- Switch to detailed plain-language explanations (with key numbers, reasoning, and trade-offs) ONLY for complex architectural decisions, hard bugs, and post-step commit summaries.

## Coding principles (adapted from the Karpathy guidelines)
- **Think before coding.** State your assumptions. If something is unclear, ask instead of guessing. If a request has more than one reasonable reading, show the options instead of picking one silently. If there is a simpler way, say so.
- **Simplicity first.** Write the minimum code that does the job. No speculative features, abstractions or config "for later".
- **Surgical changes.** Touch only what the task requires. Don't "improve" adjacent code, comments or formatting; match the existing style. Report unrelated problems instead of fixing them.
- **Goal-driven.** Turn each task into a verifiable success criterion. Don't say "done" without having verified it.

## Testing (strict)
- NEVER write or run tests during feature implementation.
- After finishing implementation and giving the commit summary, write a concise `TEST_SPEC.md` containing: target file paths, exact function/rule signatures, required mocks/emulators, and numbered test cases (input -> expected output).
- `TEST_SPEC.md` holds ONLY cases Claude can automate and run (unit tests, fakes, local emulators). No manual steps in it.
- Anything that can only be checked by hand (real devices, live Firebase, sign-in, store/App Links): list it for Mehmet in the chat after the commit summary, as short numbered steps with the expected result.
- When Mehmet starts a test session (with Sonnet): DO NOT explore the codebase. Read ONLY `TEST_SPEC.md` (and the exact target file if needed for imports).
- Implement and run ONLY ONE test group at a time using silent/minimal output flags (`--silent`, `--reporter=dot`), then stop for commit. Delete `TEST_SPEC.md` after all tests pass.