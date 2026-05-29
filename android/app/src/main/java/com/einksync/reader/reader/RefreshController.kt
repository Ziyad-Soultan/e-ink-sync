package com.einksync.reader.reader

import android.view.View

interface RefreshController {
    fun requestFullRefresh(target: View)
    fun requestPartialRefresh(target: View)
    fun isHardwareRefreshAvailable(): Boolean
    fun getDeviceProfile(): DeviceProfile
}
