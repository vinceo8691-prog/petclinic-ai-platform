# Releasing

Status as of 2026-10-25. How a release of the PetClinic AI platform is versioned, cut, tagged and
published. It is a **draft for review** (⚠️ marks choices to confirm). What goes into each release is in
[roadmap.md](roadmap.md) (five releases, with acceptance tests); what shipped is in
[CHANGELOG.md](../CHANGELOG.md); the GitHub Releases page is the public release history.

## Versioning

- **One platform version** for the REST API, the UI and the agent together (the monorepo,
  [ADR-0001](adr/0001-use-a-monorepo.md)). Tags look like `v0.2.0`.
- [Semantic Versioning](https://semver.org/) below 1.0.0, meaning anything may still change:
  `v0.MINOR.PATCH`.
  - **MINOR** is bumped for each release in the roadmap.
  - **PATCH** is for fixes to an already released version (`v0.2.1`) with no new features.
  - **`v1.0.0`** is the portfolio release; from then on the usual rules apply (MAJOR for breaking REST API
    or deployment changes).
- **Releases and tags** (from the owner's release plan, see [roadmap.md](roadmap.md)):

  | Release | Tag | Theme |
  |---|---|---|
  | 1 | `v0.1.0` | Cloud foundation |
  | 2 | `v0.2.0` | First AI capability |
  | 3 | `v0.3.0` | Complete PetClinic workflows |
  | 4 | `v0.4.0` | AI follow-up plans |
  | 5 | `v1.0.0` ⚠️ | RAG and production engineering (the portfolio release) |

  **Rule for the Release 5 tag (owner decision 2026-10-26):** the plan is `v1.0.0`, and it is tagged `v1.0.0` **only if
  the production-readiness gates of [ADR-0007](adr/0007-ai-agent-acts-on-behalf-of-the-employee.md) are met** when
  Release 5 is finished. Otherwise Release 5 is tagged `v0.5.0`, its release notes list the gates still open under
  "Known limitations", and `v1.0.0` follows once they are met and the portfolio is declared final. The gates are:
  1. token-based authentication with delegation (decision 1);
  2. optimistic concurrency, `@Version` and `If-Match`, on every updatable resource (decision 5, backlog B-055);
  3. nothing relies on the stage-2 fallbacks, so the confirm-time comparison is removed;
  4. the audit record is not oversold: either independently verifiable, or every description says "audit record" and
     states that the AI-assisted mark is a browser claim and the log is not tamper-resistant.

  The decision is taken at the end of Release 5 by checking these four against the release's acceptance results.
  `v1.0.0` also means the usual rules apply from then on (MAJOR for breaking REST API or deployment changes), so a
  `v1.0.0` tag is not given to a release with a known, accepted gate failure. Everything merged before Release 1 is the
  untagged baseline: there is no earlier tag.
- ⚠️ The applications' own version fields (`pom.xml`, `package.json`) are left alone for now. From
  Release 1 the pipeline builds container images tagged with the platform version, so the tag is the single
  source of truth and nothing is edited in files at release time.

## What a release consists of

| Part | Where | When |
|---|---|---|
| Annotated git tag `vX.Y.Z` on `main` | the repository | every release |
| GitHub Release with notes | the Releases page | every release |
| `CHANGELOG.md` entry | repository root | merged before the tag |
| README "What is built" section, screenshots | repository root | merged before the tag |
| Updated roadmap, backlog and project status | `docs/` | merged before the tag |
| Container images tagged `vX.Y.Z` in ECR, and a deployment | AWS | from Release 1 (`v0.1.0`), started by the tag |

## Rules

1. **Tag `main` only**, on the squash-merge commit of the last pull request included. Never tag a feature
   branch.
2. **Tags are annotated** (`git tag -a`), so they carry a message, a date and an author.
3. **Tags are never moved or deleted** once pushed. A mistake is fixed with a new patch version.
4. **Push one tag by name** (`git push origin v0.2.0`). **Never run `git push --tags`**: see the next
   section.
5. A release is tagged only when every acceptance criterion for it in the roadmap passes and the result is
   recorded in the release notes.

## The tags already in a local clone

A local clone of this repository contains seven tags inherited from the upstream `spring-petclinic-rest`
history (`v1.5.2`, `v2.1.5`, `v2.4.2`, `v2.6.2`, `v3.2.1`, `v3.4.0`, `v4.0.2`). They exist **only locally**:
GitHub has none of them (check with `git ls-remote --tags origin`). They are not this project's versions,
and `git push --tags` would publish all of them into the release history.

To remove them locally (safe: nothing on GitHub changes):

```sh
git tag -d v1.5.2 v2.1.5 v2.4.2 v2.6.2 v3.2.1 v3.4.0 v4.0.2
```

(Tracked as [B-042](backlog.md).) ⚠️ After this, `git tag` should list only this project's tags.

## Protecting release tags

⚠️ Recommended once the first tag exists: add a repository ruleset for tags matching `v*` (Settings, Rules,
Rulesets, New tag ruleset) that blocks deletion and updates, so a published version cannot be rewritten.
This complements the existing `main protection` ruleset.

## Release checklist

**Before (a pull request, reviewed like any other)**
1. Every acceptance criterion for the release in [roadmap.md](roadmap.md) passes. Note how each was
   checked (a test name, a command, a screenshot).
2. CI is green on `main` (backend, UI, Newman).
3. [CHANGELOG.md](../CHANGELOG.md): move the entries from `Unreleased` into a new `[X.Y.Z]` section, grouped
   as Added, Changed, Fixed, Security, Documentation, each pointing at its pull request.
4. [README.md](../README.md): update "What is built", the status table, the quick start if it changed, and
   the screenshots.
5. [roadmap.md](roadmap.md) and [backlog.md](backlog.md): mark the release's items done and re-check the
   order of what remains. [project-status.md](project-status.md): update the table of merged pull requests.
6. Check the documentation links (the link check used for earlier documentation passes).
7. Merge that pull request. Its merge commit is the tag point.

**Cut (from an up-to-date `main`)**
```sh
git fetch origin
git checkout main
git pull --ff-only origin main
git tag -a v0.2.0 -m "v0.2.0: First AI capability"
git push origin v0.2.0
gh release create v0.2.0 --title "v0.2.0: First AI capability" --notes-file release-notes.md --verify-tag
```

(`--verify-tag` refuses to create a release for a tag that is not on GitHub yet.) Write `release-notes.md`
from the template below; do not commit it.

**After**
1. The tag-triggered workflow (from Release 1) builds the images and, after the reviewer approves, deploys.
   Check the deployment, then the smoke tests, then record the live URL in the release notes.
2. Delete the local `release-notes.md`. Confirm the Releases page shows the new release as the latest.
3. Update [project-status.md](project-status.md) with the release and the next milestone.

## Release notes template

```markdown
## Highlights
Two or three sentences: what a reader can now do that they could not before.

## What's new
- Item (#PR)

## Fixed
- Item (#PR)

## Acceptance criteria
- [x] Criterion from the roadmap, and how it was checked

## Known limitations
- Anything a reader might expect that is not there yet (for example: security off by default).

## Upgrading
Anything that changes how to run it (new configuration, new commands). "None" if nothing.

Full changelog: https://github.com/vinceo8691-prog/petclinic-ai-platform/compare/v0.1.0...v0.2.0
(For `v0.1.0`, which has no earlier tag, link the commit history of `main` instead.)
```

## Fixing a released version

By default the next release comes from `main`. If `main` already holds unreleased work that must not ship
with a fix:

1. Create a branch from the tag: `git checkout -b release/v0.2 v0.2.0`.
2. Apply the fix (a cherry-pick of the fix's squash commit from `main`, or the fix itself).
3. Run CI on that branch, tag `v0.2.1` on it, push the tag, publish the release.
4. Make sure the fix is also on `main`.

No long-lived release branches are kept until one is needed.

## Pre-releases

⚠️ Releases below 1.0.0 are published as normal releases, with "Known limitations" stating what is
missing, rather than as GitHub pre-releases, so each shows up as the latest release. Use the pre-release
flag only for a candidate that is not meant to be the latest (for example `v1.0.0-rc.1`).
