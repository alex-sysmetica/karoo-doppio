package com.alex.karoo.doppio.app.debug.lab

import android.content.Context
import com.alex.karoo.doppio.app.shell.FieldProbe

/**
 * What a field frame of the lab is made with: the lab's [context], for the debug assets, and a
 * [fieldProbe] over a field engine of its own that is used on the main thread only.
 */
class LabEnv(val context: Context, val fieldProbe: FieldProbe)
