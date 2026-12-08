package com.pestbusterai.app

import android.app.Application
import android.content.Context

class PBAIApp : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        com.cySdkyc.clx.Helper.install(this)
    }
}