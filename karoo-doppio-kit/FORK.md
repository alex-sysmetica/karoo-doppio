# The ride kit: a trimmed fork

This module is code adapted from karoo-common 1.9.1, the shared kit of the Karoo apps by
Dubadai, from karoo-mountaineer at commit c94ae56, and from two files of the reference apps:
`RideLog.kt` of karoo-betterintervals 0.10.4, and the debug `FieldGallery.kt`, the same file in
karoo-mountaineer 0.2.3 and karoo-betterintervals 0.10.4. The sources are public:
<https://github.com/Dubadai/karoo-mountaineer> and
<https://github.com/Dubadai/karoo-betterintervals>. Nothing else of those repositories is in
this module, and adapted code lives nowhere else in this repository.

Release 0.2.3 of karoo-mountaineer ships kit 1.8.4. Kit 1.9.1 came after it, on that
repository's main branch (commit c94ae56). Between the two, only files this module does not
take changed, so each file here reads the same against either.

## Licence

MIT License, "Copyright (c) 2026 Dubadai": see [`LICENSE`](LICENSE), the reference text as it
is. Every source file of the module starts with a header that names the file it is adapted
from.

## Fork map

All classes are in the package `com.alex.karoo.doppio.kit`. Resources start with `kit_`.
`KC/` is `karoo-common/src/main/kotlin/com/dubadai/karoo/common/`, `KC-res/` is
`karoo-common/src/main/res/`.

| Our class | Their file | Kept | Cut or changed |
|---|---|---|---|
| `FieldSplit`, with `res/layout/kit_field_split_end.xml` | `KC/KarooField.kt:39-68`, `KC-res/layout/kit_field_split_end.xml` | The header image at its true height (`setViewLayoutHeight` behind the API 31 guard), the body with `fitEnd`, the view ids, the content description on the body | No `headerBandPx`: the caller passes the band. No centred or stretched body, no footer, no `Body` enum. The band is `headerPx.coerceAtMost(h - 2)`, without the reference's lower limit of 1. New: `headerPx <= 0` gives one image, the header `GONE` and a copy of the whole bitmap as the body. New: an optional click on the whole cell, from a second layout, `kit_field_split_end_tap`, so a field without a click never holds one |
| `PageRule` | `KC/KarooType.kt:93-104` (`onPage`) | The rule and its six lines of code | The rest of `KarooType`. The doc comment is rewritten |
| `FramePacer`, with `Dirty` and `Decision` | `KC/FieldPacer.kt:25-50`, `karoo-common/src/test/…/FieldPacerTest.kt:62-68` | The gap and the idle resend of `nextMs`, and its two tests with their numbers | A pure decision for one view: no flows inside, no `mark` and `sleep`, no default numbers (`CAP_MS`). New: `onAttempt`, the lag of a change of the second value alone, the `Sleep` answer |
| `UpdateCheck`, `UpdateActivity`, `UpdatePort`, `SdkUpdatePort`, `UpdateTexts` | `KC/UpdateCheck.kt`, the activity entry of `karoo-common/src/main/AndroidManifest.xml:5-15` | The schedule (at every start, then daily, only while the ride is idle, 60 s settle, 1 h retry), the version compare, one card per version, the file `update_check` with `next_check`, `notified_code` and `manifest_url`, the manifest URL from the meta-data, the hand-over of `UpdateActivity` | Every Karoo call sits behind `UpdatePort`. The texts come in through `UpdateTexts.Provider`: no `strings.xml`. No `enabled` key: the switch comes in as a function. The clock comes in as `now`. The manifest is read with kotlinx-serialization-json, not `org.json`. `User-Agent` is the package name. A ride start that cancels a running check stores no retry time. A card the Karoo cannot take (not connected) is not marked as shown: the check tries again in an hour. A ride state consumer that the Karoo ends counts as "not idle". The activity is declared by the app's manifest, not the kit's |
| `RideLogTree` | `karoo-betterintervals` `RideLog.kt:17-62` | `files/ridelog.txt`, 256 kB, one rotation into `ridelog.1.txt`, level INFO and up, one line per entry | The package. The doc comment is rewritten |
| `GalleryHarness`, `GalleryShot` (debug source set) | `FieldGallery.kt:40-69` | The loop, a PNG per case in light and dark, `DONE` or `FAILED` | The cases and the `render` function come in as parameters. No fixed sizes, no tile colour behind the field, no forced `uiMode`, no `useKarooFonts`. One name per case and theme (`<case>-light.png`, `<case>-dark.png`), the shot's JSON as `<case>.json`. The harness writes `FAILED` itself |

Not taken: `SettingsKit.kt`, `ExampleCard.kt`, `Physics.kt`, `KarooFlows.kt`, the rest of
`KarooType.kt`, the kit's strings, colours, shapes and icons, `kit_field_split.xml` and
`kit_field_split_center.xml`, the kit's `README.md`, `CHANGELOG.md`, `VERSION` and build file, and
`useKarooFonts` of the gallery.

## Fixes offered upstream

Findings in the reference code, each checked in the source. Nothing is sent without the
maintainer's OK.

| Where | Finding | Here |
|---|---|---|
| karoo-ext 1.1.9 `internal/Emitter.kt:124` | The view gate reads the wall clock, so a clock that steps back can freeze a field | Fixed in the vendored SDK (`karoo-ext/`). Upstream pull request #88 asks for the same change |
| `KC/KarooField.kt:48` | A header band of 0 becomes a 1 px band, so a caller cannot ask for "no split" | `FieldSplit`: `headerPx <= 0` gives one image |
| `KC/KarooFlows.kt:15-25` | The flow helpers pass neither `onError` nor `onComplete` to `addConsumer`. A consumer that ends leaves one info log line, and the flow stays silent | Not forked. `SdkUpdatePort` passes both |
| `KC-res/values/strings.xml:12` | The help text of the switch describes a card on the field, but the code posts a notification | Not taken |
| `KC/KarooType.kt:21` | The comment says the value font falls back to monospace off a Karoo. Android falls back to its default sans-serif | Not taken |
