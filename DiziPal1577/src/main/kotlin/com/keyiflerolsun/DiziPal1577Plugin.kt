package com.keyiflerolsun

import android.content.Context
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class DiziPal1577Plugin : Plugin() {
    override fun load(context: Context) {
        registerMainAPI(DiziPal1577())
    }
}
