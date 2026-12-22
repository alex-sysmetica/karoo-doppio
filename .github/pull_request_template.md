<!--
A pull request without this format is closed without review. An AI assistant can write it for you
from your branch: give it .claude/skills/doppio-pull-request/SKILL.md of this repository.

Title: the commit format, for example "[#42]: Add the wind field". Maintainer work uses its
KE number: "[KE-21]: Render the secondary value in grey". A squash merge makes the title the
subject on main and runs no hook, so keep it to about 64 characters, with no full stop.

Before you open the pull request, run the local check on your last commit and copy its results
into "Tests and checks":

    scripts/local-check.sh

Fill every section. Write "none" where a section has nothing, and delete these comments.
-->

## ⚡ At a glance

- 🛠️ What it builds:
- 🔑 The main change:
- 🧪 The local check:
- 👀 Worth a look:

Closes #

## 🛠️ What

<!-- What changed and why, file by file or part by part. -->

## 👀 Worth a look

<!-- The places a reviewer should read first: a trade-off, a shape you set, a risk. -->

## 🧪 Tests and checks

The summary of `scripts/local-check.sh`, run on the last commit of this branch:

| Step | Result |
|---|---|
| 1. Unit tests: `jvmTests`, `:app:testProbeUnitTest`, `./gradlew -p build-logic test` | ✅ / ❌, … run, … skipped |
| 2. `lint`, `checkModuleGraph`, `assembleDebug`, `assembleRelease`, `verifyApk` | ✅ / ❌ |
| 3. The hooks' checks over the commits of this branch | ✅ / ❌, … commits |
| 4. `parityCheck` | ✅ / ❌ / ⏭️ skipped: no fixtures on this machine |

### ➕ Tests added

<!-- Each new test by name, beside the rule it proves. -->

### ⏭️ Tests skipped

<!-- Each skipped test or check, and why. A test skipped as "fixtures absent" checks nothing. -->

### 🎯 Parity counts

<!-- The table that ./gradlew parityCheck prints: run, passed and skipped per test class.
Or: "not run: the fixtures are not on this machine". A change that the recorded fixtures do not
hold: record them again (scripts/record-fixtures.sh) and paste the counts of
./gradlew fixtureDiff here, by screen. -->

### 📱 Emulator and device checks

| Check | Emulator or device, software version | Result | Dump or report |
|---|---|---|---|
| | | | |

<!-- Attach the dumps and reports, or name where they are in this pull request. -->

### 🖼️ Before and after

<!-- For a visual change: before and after pictures, in the light and the dark ride theme.
Or "none: no visual change". -->

| Ride theme | Before | After |
|---|---|---|
| Light | | |
| Dark | | |

## 🔍 Not verified on the device

<!-- Every claim that needs a Karoo to prove it, anything else you did not check, and what would
settle it. Or "none". -->

## 📦 Third-party code and assets

<!-- Code, fonts or pictures by others that this change adds, with their licence and the line
for THIRD_PARTY_NOTICES.md. Or "none". -->

## 🕳️ Gaps

<!-- What this change leaves open, and what it does until then. Or "none". -->

| Gap | Default taken |
|---|---|
| | |

## 🔒 Public repository

- [ ] This text, the commits and the code hold no link to a private board, repository or document, no e-mail address and no path from a developer's machine.
