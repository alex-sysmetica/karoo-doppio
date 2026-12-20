# Help build Doppio

The full guide for anyone who wants to help: what to put in an issue, how to build Doppio, and the rules for branches, commits and pull requests. Back to the [README](README.md).

- 🐞 **Found a bug?** [Report an issue](#-report-an-issue).
- 💡 **Have an idea for a new feature?** Open an issue first, so we agree on it before you write code.
- 🔀 **Have a fix?** [Open a pull request](#-open-a-pull-request) into `main` that links its issue.

<br>

## 🐞 Report an issue

Search the [issues](../../issues?q=is%3Aissue) first, the closed ones too. If yours is there, add to it.

An issue is written like a pull request: **⚡ At a glance** first, four lines that tell it, then the details. There are two ways to write one:

- 📝 **The template.** [Open an issue](../../issues/new/choose) and pick "Something is off" or "I have an idea". GitHub fills in the title and the text; you fill in every section.
- 🤖 **The skill.** Let your AI assistant write it with [`doppio-issue`](.claude/skills/doppio-issue/SKILL.md). Claude Code finds it by itself in a clone of this repository; any other assistant can read the page. It asks you for what is missing, and you send the issue yourself.

**An issue that uses neither is closed without review.**

For anything you can see, add a screenshot or a photo of the Karoo, and say whether the ride theme was light or dark. The Doppio version is on Doppio's Home page and on every page of the first-run introduction.

Leave out personal data: no ride files, and crop maps and places out of your pictures.

<br>

## 🔀 Open a pull request

1. Find or open the issue for your change. For a new feature, wait for the maintainer's go-ahead on it.
2. Fork the repository and branch from `main`.
3. Make your change, in commits that follow the rules below.
4. Run the local check, `scripts/local-check.sh`: the unit tests, lint, the builds and the hooks' checks. Its step 4 and some of the tests need recorded fixtures that are not in this repository, so on your machine they are skipped, which is fine. Its last line says so.
5. Open the pull request into `main`, with a description from the template or the skill.
6. The maintainer reviews it and squash-merges it. Only the maintainer merges.

**Branches.** Nobody pushes to `main` directly: every change comes through a pull request. Branches on this repository must start with `feature/`, `bugfix/`, `refactor/` or `task/`. `release/` branches and tags are the maintainer's.

Name a branch `<type>/<n>-<slug>`, where `<n>` is the issue number and the slug is two to four lower-case words, for example `feature/42-wind-field`. Use the same names in a fork.

**Commits.**

- Subject: `[#<n>]: <Summary>`, for example `[#42]: Add the wind field`. Several issues: `[#42][#43]: …`. The maintainer's own work uses `KE-<n>` ids instead, as in `[KE-21]: Render the secondary value in grey`.
  - Starts with a verb in the imperative: Add, Fix, Remove, Rename, Update.
  - At most 72 characters, no full stop at the end.
- Blank line, then a body that says why the change was needed and anything a reader of the diff cannot see. Wrap it at 72 characters. Skip the body only when the subject says it all.
- One logical change per commit. Formatting-only changes go in their own commit.

**Title.** A squash merge turns the whole pull request into one commit on `main`. Its title becomes that commit's subject, and GitHub adds the pull request's number, as in `[#42]: Add the wind field (#57)`. Write the title in the commit format and keep it to about 64 characters, so the number still fits in 72.

**Description.** It is written like an issue: **⚡ At a glance** first, then the details. There are two ways to write one:

- 📝 **The template.** GitHub puts it into the description when you open the pull request. Fill in every section.
- 🤖 **The skill.** Let your AI assistant write it from your branch with [`doppio-pull-request`](.claude/skills/doppio-pull-request/SKILL.md). It asks you for what is missing and opens nothing before your yes.

**A pull request that uses neither is closed without review.**

The description must hold:

- What changed and why.
- The linked issue, for example `Closes #42`.
- For a visual change: before and after pictures, in the light and the dark ride theme.
- How you tested it: the tests you ran, and the Karoo and software version you tried it on.

**Licence.** Doppio is under the [PolyForm Noncommercial License 1.0.0](LICENSE): everyone can use, change and share it for noncommercial purposes. By opening a pull request you agree that:

- The change is yours to give: you wrote it, or you may pass it on and the description names whose it is.
- You keep your copyright, and your change is published under Doppio's licence.
- You also give Doppio's copyright holder, named in the [LICENSE](LICENSE), a perpetual, worldwide, non-exclusive, irrevocable and royalty-free right to use, change, share and sublicense your change under any terms, commercial ones included.

<br>

## 🚫 What gets closed without review

We close these without review. You are welcome to open a new one once the gap is fixed.

**Issues**

- Not written with a [template or the skill](#-report-an-issue): the "⚡ At a glance" section is missing or empty.
- No description, or a title only.
- Anything visual without a screenshot or a photo of the Karoo.
- About the Karoo 2 or any device other than the Karoo 3.
- A duplicate of an open issue. We link the open one.
- A support question that is not about Doppio: the Karoo itself, your Hammerhead account or another extension. Ask Hammerhead's support about the Karoo and your account, and the other extension's authors about theirs.

**Pull requests**

- Not written with the [template or the skill](#-open-a-pull-request): the "⚡ At a glance" section is missing or empty.
- No description, or one that does not say what changed and why.
- No linked issue.
- A visual change without before and after pictures, in the light and dark ride themes.
- A new feature the maintainer has not agreed to in its issue.
- Several unrelated changes in one pull request.
- Private data: keys, tokens, passwords, e-mail addresses, absolute paths from your machine, device serial numbers or ride files.
- Generated code, from an AI assistant or any other tool, that the author has not read, built and tested.
- Code that does not build, or whose tests fail.
- A change that breaks the native look, in the light or dark ride theme, or at any cell size the Karoo offers.
- Support for the Karoo 2 or other devices.
- Changes to version numbers, releases, signing or tags. These are the maintainer's.
- Third-party code, fonts or pictures without a licence that allows them here.
- A duplicate of an open pull request.

<br>

## 🔧 Build it yourself

> 🚧 Under development. The JDK version and the build commands will be listed here. `scripts/local-check.sh` checks it all.

- 🔨 `./gradlew :app:assembleDebug` builds **Doppio DEV**: the same app with an id, an icon, fields and settings of its own. It installs beside the Doppio you ride with and never changes it. Its fields are called `DEV Blend 1`, `DEV Blend 2` and so on.
- 🏷️ On Home and at the end of Settings it says which branch and commit it was built from. For pictures of the app, `-Pdoppio.devMark=false` leaves that out.
- 🚴 For a ride, `-Pdoppio.debuggable=false` makes it as fast as a release.

After cloning, turn on the repository's git hooks once:

```bash
git config core.hooksPath .githooks
```

They check the commit message format and stop keys, tokens and personal data from being committed.

Commit with a GitHub noreply address (`<id>+<user>@users.noreply.github.com`). The pre-commit hook refuses any other author e-mail.

There is no CI service.

<br>

## 🏗️ Architecture

> 🚧 Under development. The project skeleton is in place; the features are being built. A fuller description of each module will follow.

Eight Gradle modules:

- `:karoo-ext`: Hammerhead's karoo-ext SDK, vendored: its source is part of this repository.
- `:karoo-doppio-kit`, `:karoo-doppio-ui`, `:karoo-doppio-ui-android`: reusable kits.
- `:app-core`, `:app-shell`, `:app-field`, `:app`: Doppio's own app.

<br>

## 🏭 Generated files

Some files are written by a tool of the maintainer, from drawings and tables that are not in this repository:

- **The value icons**: their paths, ids and sizes, in every `*Icon*.kt` file of a `gen/` folder.
- **The field's design tokens**: `FieldTokens.kt`, and `CellTable.kt` with the sizes of the Karoo's cells.
- **The world of the Home ride**: `HomeWorldGen.kt`, its pictures, `pic_home_*.webp` and `pic_look_*.webp`, and their tables, `pic_home_art.json`, `pic_home_riders.json` and `pic_look_riders.json`, with `pic_home_art_night.json` and `pic_home_riders_night.json` for the night.

You know such a Kotlin file by its first line: `// GENERATED by doppio-gen …. Do not edit.` The line holds a hash of the rest, and `GeneratedFilesTest` fails when the two do not match. Do not edit the file, and do not correct the hash: the next run of the tool would undo your change.

**To change one of them**, open an [issue](#-report-an-issue) that says what should be different, and attach your drawing (an SVG, for an icon) or the new numbers. The maintainer changes the source, runs the tool and commits the result.

A file in a `gen/` folder without that first line, such as the texts in `Strings_en.kt`, is edited by hand like any other. Every language has two sets of texts: the café's in `Strings_<language>.kt`, and the same in plain words in `Strings_<language>_mechanic.kt`. A new or changed text goes into both.

<br>

## 📐 Code conventions

- Kotlin, 4-space indent, 100-character lines (`.editorconfig`).
- Keep logic that needs no Android classes in plain Kotlin, so it can be unit-tested on the JVM.
- Fields must look native in light and dark, at every cell size the Karoo offers.

The full list is in [CLAUDE.md](CLAUDE.md).
