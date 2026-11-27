package com.floatingteleprompter.testing

import com.floatingteleprompter.overlay.TeleprompterLauncher

class FakeTeleprompterLauncher : TeleprompterLauncher {

    val startedScriptIds = mutableListOf<Long>()

    override fun start(scriptId: Long) {
        startedScriptIds += scriptId
    }
}
