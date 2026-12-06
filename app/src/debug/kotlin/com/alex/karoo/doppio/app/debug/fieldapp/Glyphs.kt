package com.alex.karoo.doppio.app.debug.fieldapp

/**
 * The field app's own small line glyphs, on a 24-unit grid, stroked with round ends and joins.
 * They mark the panel's groups, the tabs and the buttons of this debug tool only: the app's own
 * icons come from the design rounds, not from here.
 */
enum class Glyph(val d: String) {
    KAROO(
        "M8 2.5h8a2 2 0 0 1 2 2v15a2 2 0 0 1 -2 2h-8a2 2 0 0 1 -2 -2v-15a2 2 0 0 1 2 -2z" +
            " M9 6h6v8h-6z",
    ),
    PREVIEW(
        "M2.5 12c2.3 -4.3 5.5 -6.5 9.5 -6.5s7.2 2.2 9.5 6.5c-2.3 4.3 -5.5 6.5 -9.5 6.5" +
            "s-7.2 -2.2 -9.5 -6.5z M12 9a3 3 0 1 0 0 6a3 3 0 0 0 0 -6z",
    ),
    STATES("M3 12h4l3 -7l4 14l3 -7h4"),
    STYLE("M4 7h9 M17 7h3 M15 5v4 M4 17h3 M11 17h9 M9 15v4"),
    FONT("M5 20l7 -16l7 16 M8 14h8"),
    COLOURS("M12 3.5c3.5 4 6 7.3 6 10.5a6 6 0 0 1 -12 0c0 -3.2 2.5 -6.5 6 -10.5z"),
    ZONES("M5 20v-4 M10 20v-8 M15 20v-11 M20 20v-15"),
    ICONS(
        "M12 3.5l2.5 5.3l5.8 0.8l-4.2 4l1 5.7l-5.1 -2.8l-5.1 2.8l1 -5.7l-4.2 -4l5.8 -0.8z",
    ),
    TEXT(
        "M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0 -18z M3 12h18 M12 3c2.4 2.5 3.6 5.5 3.6 9" +
            "s-1.2 6.5 -3.6 9 M12 3c-2.4 2.5 -3.6 5.5 -3.6 9s1.2 6.5 3.6 9",
    ),
    GUIDES("M3 8v-5h5 M16 3h5v5 M21 16v5h-5 M8 21h-5v-5 M8 8h8v8h-8z"),
    FIELDS("M4 4h7v7h-7z M13 4h7v7h-7z M4 13h7v7h-7z M13 13h7v7h-7z"),
    SIZES("M3 5h18v14h-18z M7 9h6v6h-6z"),
    SAVE("M12 4v11 M7 10l5 5l5 -5 M5 20h14"),
    PLUS("M12 5v14 M5 12h14"),
    MINUS("M5 12h14"),
    RESET("M4 4v6h6 M5.6 15a7 7 0 1 0 1.6 -7.3l-3.2 2.3"),
    PREV("M15 5l-7 7l7 7"),
    NEXT("M9 5l7 7l-7 7"),
    BACK("M19 12h-14 M11 6l-6 6l6 6"),
    MAIN("M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0 -18z M12 9a3 3 0 1 0 0 6a3 3 0 0 0 0 -6z"),
    SECOND("M4 18h16 M4 12h10 M4 6h6"),
    BLENDS("M9 7a5 5 0 1 0 0 10a5 5 0 0 0 0 -10z M15 7a5 5 0 1 0 0 10a5 5 0 0 0 0 -10z"),
    DOWN("M6 9l6 6l6 -6"),
}
