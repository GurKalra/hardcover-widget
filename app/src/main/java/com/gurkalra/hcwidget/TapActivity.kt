package com.gurkalra.hcwidget

import android.app.Activity
import android.content.Intent
import android.os.Bundle

class TapActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Sync.now(this)
        Sync.afterTap(this)
        val open = packageManager.getLaunchIntentForPackage(HARDCOVER_PKG)
            ?: Intent(this, MainActivity::class.java)
        startActivity(open)
        finish()
    }
}