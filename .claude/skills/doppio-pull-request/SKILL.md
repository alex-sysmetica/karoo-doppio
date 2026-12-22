---
name: doppio-pull-request
description: Write the title and the description of a pull request to Karoo Doppio in the only format that gets reviewed, at a glance first and then the details, from what the branch really changes and what was really checked. Use when a branch of karoo-doppio, or of a fork of it, is about to become a pull request, or when the description of an open one needs to be written again.
---

# Write a pull request for Doppio

Every pull request for Doppio has the same description: a few lines that tell it at a glance, then the details. It comes from the branch itself, not from memory.

**A pull request without this format is closed without review.** This skill makes one that gets read.

## 1. Read the branch

Compare it with the `main` of the repository itself. The first line works in a clone and in a fork:

```bash
git fetch https://github.com/alex-sysmetica/karoo-doppio.git main
git log FETCH_HEAD..HEAD
git diff FETCH_HEAD...HEAD
```

Write about what the difference does, not about what was planned.

## 2. Is it ready?

Read [CONTRIBUTING.md](https://raw.githubusercontent.com/alex-sysmetica/karoo-doppio/main/CONTRIBUTING.md), then ask the person, in one message, for everything the branch cannot tell you:

- The number of its issue. For a new feature: did the maintainer agree to it there?
- Have they read, built and tried the code, also the part an assistant wrote?
- What they tried on a Karoo or an emulator, with the software version, and what came out.
- For anything you can see: pictures from before and after, in the light and the dark ride theme.
- What they did not check.

Stop here, and say why, when one of these is missing. A good description does not save a branch that is not ready:

- It belongs to an issue, and a new feature has the maintainer's go-ahead.
- It does one thing. Unrelated changes are pull requests of their own.
- The person knows the code and has tried it.
- A change you can see has its pictures.
- It leaves version numbers, releases, signing and tags alone.

**The maintainer's own work** is the one exception, on a branch named `<type>/KE-<n>-<slug>`: it has that number in place of an issue, and it raises `doppio.versionCode` in `gradle.properties` by one.

## 3. Run the local check

There is no CI service, so the check on this machine is the only one. Run it on the last commit of the branch:

```bash
git fetch https://github.com/alex-sysmetica/karoo-doppio.git main
scripts/local-check.sh --base FETCH_HEAD
```

Fetch again as above, right before the check: any other fetch moves `FETCH_HEAD`. The check's step 3 must count as many commits as `git log` showed.

Keep all it prints. The template's table takes the result of each step from the summary at the end, and the tests run, skipped and failed from "Test counts", added up.

The check's own step 4, `parityCheck`, needs recorded fixtures that are not in the repository. Without them it is skipped, which is fine. If one of its steps failed, stop and say what to fix: such a pull request is closed. If the check was not run, the description says so. **Never write that a check passed that you did not see pass.**

## 4. Take the template

It is [`.github/pull_request_template.md`](https://raw.githubusercontent.com/alex-sysmetica/karoo-doppio/main/.github/pull_request_template.md). Keep its headings, their emoji and their order, write "none" where a section has nothing, and leave out its comments.

## 5. Write it

**The title** has the format of a commit, because it becomes one: `[#42]: Update Sunset at the start of a ride`. It starts with a verb, has about 64 characters at most, and no full stop. The maintainer's own work has its `KE-` number there.

**⚡ At a glance** is the part that is always read. One line each, with the thing itself and not a promise of it. The example is made up: take its form, not its words.

```markdown
## ⚡ At a glance

- 🛠️ What it builds: Sunset shows today's time from the first minute of a ride
- 🔑 The main change: the field asks for the time again when a ride starts, not only at the first stop
- 🧪 The local check: passed, 0 tests failed, parity skipped (no fixtures here)
- 👀 Worth a look: a ride that goes past midnight keeps the time it began with

Closes #42
```

The maintainer's own work has no issue to close: "Ticket KE-21 (no GitHub issue)" stands in that place.

**The details** follow under the template's headings:

- Short, plain sentences in English, for someone who has not seen the code yet.
- What changed and why, part by part. A table where there are more than three parts.
- Under "👀 Worth a look", what a reviewer should not miss: a trade-off, a risk, a choice that could have gone the other way.
- Tests by name, beside the rule each one proves.
- Under "🔍 Not verified on the device", everything that was not checked, also what needs no Karoo, and what would settle it.
- Under "🕳️ Gaps", what the change leaves open, and what it does until then.
- No praise, and no text that only fills the page.

## 6. Take out what is private

No keys, tokens or passwords, no e-mail addresses (a noreply one is fine), no links to private boards, repositories or documents, no paths from a computer, no serial numbers, no ride files, no maps or places in the pictures. This holds for the commits too. Tick the box under "🔒 Public repository" only when it is true.

## 7. Show it, then open it

Show the person the title and the whole description, and ask if they are right. **Open nothing before their yes:** it is public and carries their name. Then:

- **With `gh`:** write the description to a file, push the branch, and run

  ```bash
  gh pr create --repo alex-sysmetica/karoo-doppio --base main --title "<title>" --body-file <file>
  ```

- **For one that is open already:** `gh pr edit <number> --repo alex-sysmetica/karoo-doppio --title "<title>" --body-file <file>`
- **In the browser:** GitHub fills in the empty template by itself. They put your text in its place.

GitHub takes pictures only in the browser. If there are some, they drop them into the table under "🖼️ Before and after".
