package com.alex.karoo.doppio.app.shell.blocks

import com.alex.karoo.doppio.app.core.i18n.gen.StringIds
import com.alex.karoo.doppio.app.core.model.Bold
import com.alex.karoo.doppio.app.shell.BuildCtx

/**
 * The words of a bold strip, one per [Bold] in its order: Off, then `+1` to `+3`. The same on
 * Style and in the setup (KE-163).
 */
internal fun boldWords(ctx: BuildCtx): List<String> = Bold.entries.map {
    if (it.step == 0) ctx.t[StringIds.OFF] else "+${it.step}"
}
