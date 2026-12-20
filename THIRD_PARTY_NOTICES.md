# Third-party notices

Karoo Doppio is under PolyForm Noncommercial (see `LICENSE`). It includes or links the parts below, each under
its own licence. This file ships inside the app as the text of its Licences screen.

## karoo-ext

- Hammerhead's Karoo extension library, version 1.1.9, built from source in `karoo-ext/`.
- Licence: Apache License 2.0, in `karoo-ext/LICENSE`.
- Source: https://github.com/hammerheadnav/karoo-ext (tag 1.1.9).
- Changed: one file, `internal/Emitter.kt`. Its view gate reads a monotonic clock instead of the
  wall clock; the file carries a notice that says so.

## Ride kit (karoo-common, Mountaineer, BetterIntervals)

- `karoo-doppio-kit/` is a trimmed fork of karoo-common 1.9.1, taken from the main branch of
  karoo-mountaineer (commit c94ae56, after its release 0.2.3), with the ride log of
  karoo-betterintervals 0.10.4 and the debug gallery loop that both apps share.
  `karoo-doppio-kit/FORK.md` lists every file and what changed.
- Licence: MIT, in `karoo-doppio-kit/LICENSE`, with the full text below.
- Source: https://github.com/Dubadai/karoo-mountaineer and
  https://github.com/Dubadai/karoo-betterintervals

MIT License

Copyright (c) 2026 Dubadai

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.

## IBM Plex

- Nine font files in `app-field/src/main/res/font/`: IBM Plex Sans Condensed, Sans, Mono and
  Sans JP, the unmodified TTF files of the google/fonts repository.
- Copyright © 2017 IBM Corp. with Reserved Font Name "Plex".
- Licence: SIL Open Font License 1.1, in `app-field/src/main/assets/licences/OFL.txt`, which
  ships inside the app as `assets/licences/OFL.txt`.
- Source: https://github.com/google/fonts

## Icon shapes of the Karoo

- 55 of the 87 value icons, those marked `IconOrigin.KAROO` in `IconPaths.kt`,
  `HeaderIconPaths.kt` and `BaselineIconPaths.kt`, are built on shapes of the Karoo's own ride
  app, so that a Doppio field reads like the fields beside it: its speedometer, power bolt,
  cadence crank, stopwatch, clock, lap arrow and the ground of its ascent icon, some of them cut
  or redrawn to make room for a mark. The other 32 are built on shapes drawn for Doppio.
- The lap badge in the corner of a lap value's icon is the Karoo's lap arrow, made small. Some
  icons marked `IconOrigin.OWN` carry it too.
- These shapes are Hammerhead's. No licence covers them, and the licence of this project
  does not grant any right to them. Any further icon, or part of an icon, in a shape of the
  Karoo falls under this entry.

## AndroidX Core

- `androidx.core:core-ktx` 1.17.0.
- Licence: Apache License 2.0.
- Source: https://developer.android.com/jetpack/androidx/releases/core

## Kotlin standard library

- `org.jetbrains.kotlin:kotlin-stdlib`, with the Kotlin compiler 2.4.21.
- Licence: Apache License 2.0.
- Source: https://github.com/JetBrains/kotlin

## kotlinx.coroutines

- `org.jetbrains.kotlinx:kotlinx-coroutines-android` and `-core` 1.10.2.
- Licence: Apache License 2.0.
- Source: https://github.com/Kotlin/kotlinx.coroutines

## kotlinx.serialization

- `org.jetbrains.kotlinx:kotlinx-serialization-json` 1.9.0.
- Licence: Apache License 2.0.
- Source: https://github.com/Kotlin/kotlinx.serialization

## Timber

- `com.jakewharton.timber:timber` 5.0.1.
- Licence: Apache License 2.0.
- Source: https://github.com/JakeWharton/timber
