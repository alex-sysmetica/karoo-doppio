// STUB for doppio-gen tokens
package com.alex.karoo.doppio.app.core.field.gen

import com.alex.karoo.doppio.app.core.field.FieldTokens

val FieldTokensGen: FieldTokens = FieldTokens(
    proposal = FieldTokens.Proposal(
        secRatio = 0.0,
        secRatioSmaller = 0.0,
        iconInkLeft = 0,
        gapRatio = 0.0,
        gapMin = 0,
        step1Min = 0.0,
        step3Min = 0.0,
        labelMinScale = 0.0,
        zoneChip = FieldTokens.Proposal.ZoneChip(
            caps = 0.0,
            padX = 0.0,
            gap = 0.0,
            barW = 0.0,
            barGap = 0.0,
            edge = 0.0,
            edgeDarken = 0.0,
            radius = 0.0,
            weight = 0,
            heavy = 0.0,
        ),
        labelBothFullMin = 0.0,
    ),
    type = FieldTokens.Type(
        number = FieldTokens.Type.Number(
            nativeFamily = "",
            standIn = "",
            standInWeight = 0,
            standInSize = 0,
            letterSpacing = 0.0,
            digitHeight = 0.0,
            digitAdvance = 0.0,
            periodAdvance = 0.0,
            colonAdvance = 0.0,
            otherAdvance = 0.0,
            rightBearing = emptyMap(),
            dot = FieldTokens.Type.Number.Dot(
                w = 0.0,
                h = 0.0,
                bottom = 0.0,
                colonBottom = 0.0,
                r = 0.0,
            ),
        ),
        label = FieldTokens.Type.Label(
            family = "",
            weight = 0,
            capsRatio = 0.0,
            letterSpacing = 0,
            transform = "",
            iconGap = 0,
        ),
        empty = FieldTokens.Type.Empty(
            caps = 0,
            weight = 0,
            insetOff = 0,
        ),
    ),
    colors = FieldTokens.Colors(
        light = FieldTokens.Colors.ThemeColors(
            pageNoBoundaries = "#000000",
            cell = "#000000",
            border = "#000000",
            text = "#000000",
            iconIdle = "#000000",
            secondary = "#000000",
            dialTrack = "#000000",
        ),
        dark = FieldTokens.Colors.ThemeColors(
            pageNoBoundaries = "#000000",
            cell = "#000000",
            border = "#000000",
            text = "#000000",
            iconIdle = "#000000",
            secondary = "#000000",
            dialTrack = "#000000",
        ),
        zones = FieldTokens.Colors.Zones(
            colours = emptyList(),
            used = emptyMap(),
        ),
    ),
    page = FieldTokens.Page(
        top = 0,
        columns = emptyList(),
        fullWidth = emptyList(),
        cornerRadius = 0,
        borderWidth = 0,
        layouts = FieldTokens.Page.Layouts(
            on = emptyMap(),
            off = emptyMap(),
        ),
    ),
    tokenHash = "",
)
