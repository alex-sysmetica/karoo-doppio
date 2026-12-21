package com.alex.karoo.doppio.kit

import android.content.Context

/** What the update check keeps from one look to the next. */
internal data class UpdatePast(
    /** The manifest's address all of this is about. */
    val address: String = "",
    /** When to look again, in ms since 1970. */
    val nextAt: Long = 0,
    /** The version the last card was about. */
    val shownCode: Long = 0,
)

/** Where [UpdatePast] is kept. */
internal interface UpdateMemory {
    fun read(): UpdatePast

    fun write(past: UpdatePast)
}

/** In the app's preferences, under the names of [UpdateNames]. */
internal class StoredUpdateMemory(context: Context) : UpdateMemory {
    private val stored = context.getSharedPreferences(UpdateNames.FILE, Context.MODE_PRIVATE)

    override fun read() = UpdatePast(
        address = stored.getString(UpdateNames.KEY_ADDRESS, null).orEmpty(),
        nextAt = stored.getLong(UpdateNames.KEY_NEXT_AT, 0),
        shownCode = stored.getLong(UpdateNames.KEY_SHOWN_CODE, 0),
    )

    override fun write(past: UpdatePast) = stored.edit()
        .putString(UpdateNames.KEY_ADDRESS, past.address)
        .putLong(UpdateNames.KEY_NEXT_AT, past.nextAt)
        .putLong(UpdateNames.KEY_SHOWN_CODE, past.shownCode)
        .apply()
}
