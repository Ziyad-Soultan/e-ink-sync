package com.einksync.reader.reader

import android.view.View

class GenericRefreshController(
    private val fullRefreshEveryTurns: Int,
) : RefreshController {
    private var turnsSinceFullRefresh: Int = 0

    fun recordPageTurn(target: View) {
        turnsSinceFullRefresh += 1
        if (turnsSinceFullRefresh >= fullRefreshEveryTurns) {
            turnsSinceFullRefresh = 0
            requestFullRefresh(target)
        } else {
            requestPartialRefresh(target)
        }
    }

    override fun requestFullRefresh(target: View) {
        target.invalidate()
    }

    override fun requestPartialRefresh(target: View) {
        target.invalidate()
    }

    override fun isHardwareRefreshAvailable(): Boolean = false

    override fun getDeviceProfile(): DeviceProfile = DeviceProfile.GENERIC_ANDROID
}
