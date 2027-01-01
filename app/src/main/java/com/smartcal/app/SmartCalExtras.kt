package com.smartcal.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * State added in v2.0.3 kept outside SmartCalViewModel's constructor:
 * the ViewModel constructor is already near the JVM 64 KB method limit,
 * so new property initializers there fail compilation ("Method too large").
 */
object SmartCalExtras {
    var cardOrderCal by mutableStateOf(DEFAULT_CAL_CARDS)
    var cardOrderMkt by mutableStateOf(DEFAULT_MKT_CARDS)
    var layoutEditMode by mutableStateOf(false)
    var updateInfo by mutableStateOf<UpdateInfo?>(null)
    var updateChecking by mutableStateOf(false)
    var updateDismissedVersion by mutableStateOf("")
    var region by mutableStateOf("")
    var marketUpdatedAtMs by mutableLongStateOf(0L)
    var initialized by mutableStateOf(false)
}
