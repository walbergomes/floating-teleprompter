package com.floatingteleprompter.testing

import com.floatingteleprompter.overlay.TeleprompterLauncher

class FakeTeleprompterLauncher : TeleprompterLauncher {

    val startedScriptIds = mutableListOf<Long>()
    var stopCount = 0
        private set

    override fun start(scriptId: Long) {
        startedScriptIds += scriptId
    }

    override fun stop() {
        stopCount++
    }
}
