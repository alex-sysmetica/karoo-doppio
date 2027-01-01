#!/usr/bin/env bash
# The local check: everything a pull request needs, run on this machine. There is no CI service.
#
#   scripts/local-check.sh [--base <branch>] [--only <steps>]
#
#   1. Unit tests: every module's JVM tests (jvmTests), the probe build's
#      (:app:testProbeUnitTest; a build without that task is noted in the summary) and
#      build-logic's own (./gradlew -p build-logic test). The guard tests always run again
#      (--rerun): they read files that are not inputs of their test task.
#   2. lint, checkModuleGraph, assembleDebug, assembleRelease and verifyApk.
#   3. The hooks' checks over every commit of the branch since <base> (default: main): the
#      commit-msg hook on each message, and the pre-commit hook on each commit's two e-mails,
#      files and added lines. A commit made without the hooks, or with --no-verify, is caught
#      here. The hooks' own scripts run, so their patterns have one home: .githooks/.
#   4. parityCheck, when both fixture folders are present: the code still makes the fixtures
#      recorded from it. The fixtures are not part of this repository: without them this step
#      says so and is skipped, and so are the tests of step 1 that compare with them.
#
# It runs no generator and never releaseManifest, so the strict switches stay off: a stub passes
# here and blocks only a release. Every step runs, also after a failure. The exit status is 0
# only when no step failed. The last line says what was skipped: that part checked nothing. Copy
# the summary at the end into the pull request.
#
#   --base <branch>   the branch this one starts from, for step 3 (default: main)
#   --only <steps>    run only these steps, for example --only 3 or --only 1,2. A partial
#                     run is for a quick look, never for a pull request.

set -u

usage() {
    sed -n '2,/^$/p' "$0" | sed -e 's/^#//' -e 's/^ //'
}

base=main
only=1,2,3,4
while [ $# -gt 0 ]; do
    case "$1" in
        --base)
            [ $# -ge 2 ] || { echo "local-check: --base needs a branch" >&2; exit 2; }
            base=$2
            shift 2
            ;;
        --only)
            [ $# -ge 2 ] || { echo "local-check: --only needs steps, such as 1,2" >&2; exit 2; }
            only=$2
            shift 2
            ;;
        -h | --help)
            usage
            exit 0
            ;;
        *)
            echo "local-check: unknown argument '$1'. See --help." >&2
            exit 2
            ;;
    esac
done

root=$(git -C "$(dirname "$0")" rev-parse --show-toplevel) || {
    echo "local-check: run me inside the repository." >&2
    exit 2
}
cd "$root" || exit 2

fixture_folders="app-core/src/testFixtures/resources/fixtures/field
app-shell/src/test/resources/fixtures/screens"

summary=""
failed=0
skipped_steps=""
skipped_tests=0
scratch=$(mktemp -d "${TMPDIR:-/tmp}/local-check.XXXXXX") || exit 2
tree="$scratch/tree"

cleanup() {
    if [ -e "$tree" ]; then
        git worktree remove --force "$tree" >/dev/null 2>&1
    fi
    rm -rf "$scratch"
}
trap cleanup EXIT
trap 'exit 130' INT TERM

# record <step> <passed|FAILED|skipped> [note]
record() {
    line=$(printf '  %-8s %s' "$2" "$1")
    [ $# -ge 3 ] && [ -n "$3" ] && line="$line: $3"
    summary="$summary$line
"
    [ "$2" = "FAILED" ] && failed=1
    [ "$2" = "skipped" ] && skipped_steps="$skipped_steps, step $1"
    return 0
}

# want <n>: true when step <n> runs; else it is recorded as not run.
want() {
    case ",$only," in
        *",$1,"*) return 0 ;;
    esac
    record "$2" "not run"
    return 1
}

heading() {
    printf '\n== %s\n\n' "$1"
}

# gradle <args...>: runs Gradle without its "> Task" lines; the status is Gradle's own.
gradle() {
    ./gradlew --console=plain "$@" 2>&1 | grep -v -E '^> Task |^$'
    return "${PIPESTATUS[0]}"
}

# counts <task path> <results folder>: one line of test counts from the task's JUnit XML.
counts() {
    files=$(ls "$2"/TEST-*.xml 2>/dev/null)
    if [ -z "$files" ]; then
        printf '    %-44s no test results\n' "$1"
        return
    fi
    # shellcheck disable=SC2086
    grep -h -o '<testsuite [^>]*>' $files | awk -v task="$1" '
        function attr(name,   m) {
            if (match($0, name "=\"[0-9]+\"")) {
                m = substr($0, RSTART, RLENGTH); gsub(/[^0-9]/, "", m); return m + 0
            }
            return 0
        }
        {
            run += attr("tests"); skipped += attr("skipped")
            bad += attr("failures") + attr("errors")
        }
        END { printf "    %-44s %d run, %d skipped, %d failed\n", task, run, skipped, bad }'
}

# total <run|skipped>: that column of the lines of counts, added up.
total() {
    awk -v what="$1," '{ for (i = 2; i <= NF; i++) if ($i == what) sum += $(i - 1) }
        END { print sum + 0 }' "$scratch/counts"
}

# failures <results folder>: the message of every test case that failed in this run, read from
# the task's JUnit XML (Gradle's console names a failed test but not its message).
failures() {
    [ -d "$1" ] || return 0
    find "$1" -name 'TEST-*.xml' -newer "$scratch/started" | while IFS= read -r file; do
        grep -o -E '<(failure|error) message="[^"]*"' "$file" |
            sed -E 's/^<(failure|error) message="//; s/"$//' |
            awk '{
                gsub(/&#10;/, "\n"); gsub(/&#13;/, ""); gsub(/&#9;/, "\t")
                gsub(/&quot;/, "\""); gsub(/&apos;/, "\047"); gsub(/&lt;/, "<"); gsub(/&gt;/, ">")
                gsub(/&amp;/, "\\&"); sub(/^java\.lang\.AssertionError: /, "")
                print
            }' |
            sed 's/^/      /'
    done
}

# results <task path>: the JUnit XML folder of a test task, as the build lays it out.
results() {
    module=$(printf '%s' "$1" | sed -E 's/^:([^:]+):.*/\1/')
    task=${1##*:}
    printf '%s/build.nosync/test-results/%s' "$module" "$task"
}

branch=$(git rev-parse --abbrev-ref HEAD)
printf 'Local check of %s at %s\n' "$branch" "$(git rev-parse --short HEAD)"
if [ -n "$(git status --porcelain)" ]; then
    echo "Note: the working tree has changes that are not committed. Steps 1, 2 and 4 check the"
    echo "files as they are on disk; step 3 checks the commits."
fi

# 1. Unit tests -------------------------------------------------------------------------------

unit_tests() {
    heading "$1"
    touch "$scratch/started"
    status=passed
    note=""
    probe=:app:testProbeUnitTest
    if ! ./gradlew --console=plain -q help --task "$probe" >/dev/null 2>&1; then
        note="the build has no task $probe, so the probe build's tests did not run"
        echo "Note: $note."
        probe=""
    fi
    # The guards (GeneratedFilesTest and both ArchitectureTests) read files that are not inputs
    # of their test task: other modules' gen folders and sources, the kit files. Gradle would
    # call the task up to date after a hand edit there, so these two tasks run every time.
    gradle --continue jvmTests ${probe:+"$probe"} \
        :app-core:test --rerun :app:testDebugUnitTest --rerun || status=FAILED
    ./gradlew --console=plain -p build-logic test 2>&1 | grep -v -E '^> Task |^$'
    [ "${PIPESTATUS[0]}" -eq 0 ] || status=FAILED
    tasks=":app-core:test :karoo-doppio-ui:test :app-shell:test
        :karoo-doppio-kit:testDebugUnitTest :karoo-doppio-ui-android:testDebugUnitTest
        :app-field:testDebugUnitTest :app:testDebugUnitTest :app:testProbeUnitTest"
    echo "Test counts:"
    for task in $tasks; do
        counts "$task" "$(results "$task")"
    done >"$scratch/counts"
    counts "build-logic test" "build-logic/build/test-results/test" >>"$scratch/counts"
    cat "$scratch/counts"
    skipped_tests=$(total skipped)
    note="$(total run) run, $skipped_tests skipped${note:+; $note}"
    if [ "$status" = "FAILED" ]; then
        echo "Messages of the failed tests:"
        for task in $tasks; do
            failures "$(results "$task")"
        done
        failures "build-logic/build/test-results/test"
    fi
    record "$1" "$status" "$note"
}

# 2. Lint, module graph, APKs ------------------------------------------------------------------

lint_and_apks() {
    heading "$1"
    status=passed
    gradle --continue lint checkModuleGraph assembleDebug assembleRelease verifyApk ||
        status=FAILED
    record "$1" "$status"
}

# 3. The hooks over the branch's commits -------------------------------------------------------

# check_commit <commit>: prints what the hooks refuse in one commit; false when they refuse it.
check_commit() {
    problems=""

    # The message, through the commit-msg hook as it is. It is as git keeps it, so all of its
    # lines are read, as for a commit without an editor.
    git log -1 --format=%B "$1" >"$scratch/message"
    if ! out=$(GIT_EDITOR=: sh .githooks/commit-msg "$scratch/message" 2>&1); then
        problems="$problems$out
"
    fi

    # The two e-mails, the files and the added lines, through the pre-commit hook as it is: in a
    # scratch worktree whose HEAD is the parent and whose index is this commit's tree, so "the
    # staged changes" are exactly this commit's changes.
    if parent=$(git rev-parse -q --verify "$1^1"); then
        if git worktree add --quiet --detach --no-checkout "$tree" "$parent" >/dev/null 2>&1 &&
            git -C "$tree" read-tree "$1"; then
            name=$(git log -1 --format=%an "$1")
            email=$(git log -1 --format=%ae "$1")
            by_name=$(git log -1 --format=%cn "$1")
            by_email=$(git log -1 --format=%ce "$1")
            if ! out=$(cd "$tree" && GIT_AUTHOR_NAME=$name GIT_AUTHOR_EMAIL=$email \
                GIT_COMMITTER_NAME=$by_name GIT_COMMITTER_EMAIL=$by_email \
                sh "$root/.githooks/pre-commit" 2>&1); then
                problems="$problems$out
"
            fi
        else
            problems="${problems}local-check: could not stage this commit in a scratch worktree
"
        fi
        git worktree remove --force "$tree" >/dev/null 2>&1
    else
        echo "  (the first commit of the history: only its message is checked)"
    fi

    [ -z "$problems" ] && return 0
    printf '%s' "$problems" | sed 's/^/    /'
    return 1
}

commits() {
    heading "$1"
    if ! git rev-parse -q --verify "$base^{commit}" >/dev/null; then
        echo "local-check: there is no '$base' to compare with. Fetch it, or name the branch this"
        echo "one starts from: --base <branch>."
        record "$1" FAILED "no '$base'"
        return
    fi
    total=0
    bad=0
    for commit in $(git rev-list --reverse "$base..HEAD"); do
        total=$((total + 1))
        label="$(git rev-parse --short "$commit") \"$(git log -1 --format=%s "$commit")\""
        if result=$(check_commit "$commit"); then
            echo "ok      $label"
        else
            bad=$((bad + 1))
            echo "REFUSED $label"
        fi
        [ -n "$result" ] && printf '%s\n' "$result"
    done
    note="$total commit(s), $bad refused"
    [ "$total" -eq 0 ] && note="no commit since $base"
    if [ "$bad" -gt 0 ]; then
        echo
        echo "Fix the commits before you push: reword or amend them (git rebase -i $base)."
        record "$1" FAILED "$note"
    else
        record "$1" passed "$note"
    fi
}

# 4. parityCheck -------------------------------------------------------------------------------

parity() {
    heading "$1"
    missing=""
    for folder in $fixture_folders; do
        [ -d "$folder" ] || missing="$missing $folder/"
    done
    if [ -n "$missing" ]; then
        echo "Skipped: these fixture folders are not here:$missing"
        echo "The fixtures are not part of this repository, so this clone checks none."
        record "$1" skipped "no fixture folder:$missing"
        return
    fi
    status=passed
    gradle parityCheck || status=FAILED
    record "$1" "$status" "its table is above"
}

if want 1 "1. Unit tests: jvmTests, :app:testProbeUnitTest, build-logic"; then
    unit_tests "1. Unit tests: jvmTests, :app:testProbeUnitTest, build-logic"
fi
if want 2 "2. lint, checkModuleGraph, assembleDebug, assembleRelease, verifyApk"; then
    lint_and_apks "2. lint, checkModuleGraph, assembleDebug, assembleRelease, verifyApk"
fi
if want 3 "3. The hooks' checks over the commits since $base"; then
    commits "3. The hooks' checks over the commits since $base"
fi
if want 4 "4. parityCheck"; then
    parity "4. parityCheck"
fi

# Summary --------------------------------------------------------------------------------------

heading "Summary"
printf 'Branch %s at %s, compared with %s\n\n' "$branch" "$(git rev-parse --short HEAD)" "$base"
printf '%s' "$summary"
echo
if [ "$failed" -ne 0 ]; then
    echo "The local check FAILED: the messages above say what to fix."
    exit 1
fi
if [ "$only" != "1,2,3,4" ]; then
    echo "A partial run (steps $only) passed. A pull request needs the whole check."
    exit 0
fi
if [ -n "$skipped_steps" ] || [ "$skipped_tests" -gt 0 ]; then
    echo "The local check passed, but this part of it was skipped and checked nothing:"
    echo "$skipped_tests test(s)$skipped_steps."
    exit 0
fi
echo "The local check passed."
