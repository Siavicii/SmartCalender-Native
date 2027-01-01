package com.smartcal.app

import android.content.Context
import android.view.View

object Haptics {
    @Volatile var enabled: Boolean = true
    fun tick(context: Context, view: View? = null, heavy: Boolean = false) {}
}
