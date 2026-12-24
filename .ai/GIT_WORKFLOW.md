# Git Workflow & Hygiene

Conventions for branching, committing, and PR hand-offs in TagStash.

## Responsibilities

| Action | Owner |
|---|---|
| Branch creation (local), coding, tests, small commits | Agent or User |
| `git push`, opening PRs, code review, merging to `main`, release tags | **User only** |

## Branch Rules

- **Never commit or push directly to `main`.** All changes land via Pull Requests into `main`.
- Always branch from an up-to-date `main` (`git checkout main && git pull --rebase`).
- **Naming**:
  - Spec work: `<spec-num>-<short-description>` (e.g., `036-media-player-playlists`).
  - Non-spec hygiene / docs / CI tweaks: `<type>/<short-description>` where `<type>` is `chore`, `docs`, `ci`, or `fix` (e.g., `docs/ai-workspace-setup`).

## Commit Rules

- **Small & frequent commits**: Prefer focused, logical commits that each keep the branch buildable. On a feature branch, the Agent may commit incrementally without asking per commit.
- **Message format**:
  - Spec work: `[<spec-num>] <imperative summary>` (e.g., `[036] Add playlist state model`).
  - Non-spec work: `[DOCS]`, `[CHORE]`, `[CI]`, or `[FIX]` + `<imperative summary>` (e.g., `[DOCS] Separate git workflow guide`).
  - Keep the subject concise (~72 chars max), imperative mood, no trailing period.
- **What not to commit**: Generated artifacts, local secrets/keystores, `local.properties`, unrelated edits outside the active task.

## Staging & Safety Guardrails

- **Stage explicitly**: Prefer `git add <path>...` over `git add -A` when unrelated modified/staged files exist in the working tree.
- **Review before committing**: Inspect `git status` and `git diff --staged` before each commit.
- **No destructive history rewrites**: Do not run `git push --force`, `git reset --hard`, `git clean -fd`, or delete branches without explicit user permission. Do not amend commits that have already been pushed.

## Syncing, PRs & Hand-Off

1. Keep feature branches up to date with `main` via `git rebase main` (prefer resolving conflicts cleanly over merge commits).
2. Before hand-off, verify checks matching CI pass locally:
   - `./gradlew checkFileLength`
   - `./gradlew detekt`
   - `./gradlew assembleDebug`
   - `./gradlew test`
3. Confirm all task changes are committed cleanly on the feature branch.
4. For spec work, ask explicit user permission to mark the spec `DONE` (and update [SPECS_SUMMARY.md](SPECS_SUMMARY.md) together with the spec).
5. Provide a ready-to-paste **PR description** following [`../.github/pull_request_template.md`](../.github/pull_request_template.md).
6. User pushes the branch, opens the PR, verifies GitHub Actions CI, and merges (squash or rebase merge recommended; delete merged head branch).
