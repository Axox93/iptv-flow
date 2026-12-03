package com.iptvflow.app

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner

class FlowTestApp: FlowApp() {
    // Test fixtures must never be transmitted to the real administrator's service.
    override val sharing by lazy { SharingController(this,prefs,SharingConfig("","","Test",false)) }
}
class FlowTestRunner: AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader,className: String,context: Context): Application =
        super.newApplication(cl,FlowTestApp::class.java.name,context)
}
