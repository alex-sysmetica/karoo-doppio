# Third-party notices

Karoo Doppio is Copyright (C) 2026 Alex Chaku. You can use, change and share it for any
noncommercial purpose under the PolyForm Noncommercial License 1.0.0. It comes with no warranty.

- Licence: `LICENSE`, which ships inside the app as
  `assets/licences/PolyForm-Noncommercial-1.0.0.txt`.
- Source: https://github.com/alex-sysmetica/karoo-doppio

It includes or links the parts below, each under its own licence. This file ships inside the app
as the text of its Licences screen.

## karoo-ext

- Hammerhead's Karoo extension library, version 1.1.9, built from source in `karoo-ext/`.
- Licence: Apache License 2.0, in `karoo-ext/LICENSE`, which ships inside the app as
  `assets/licences/Apache-2.0.txt`. The parts below under the Apache License 2.0 share that text.
- Source: https://github.com/hammerheadnav/karoo-ext (tag 1.1.9).
- Changed: one file, `internal/Emitter.kt`. Its view gate reads a monotonic clock instead of the
  wall clock; the file carries a notice that says so.

## karoo-mountaineer and karoo-betterintervals

- Parts of the ride code are adapted from these two apps. Copyright (c) 2026 Dubadai.
- Licence: MIT, in `karoo-doppio-kit/LICENSE`, which ships inside the app as
  `assets/licences/ride-kit-MIT.txt`.
- Source: https://github.com/Dubadai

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
- These shapes are Hammerhead's. No licence covers them, and the licence of this project does not
  grant any right to them. Any further icon, or part of an icon, in a shape of the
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
