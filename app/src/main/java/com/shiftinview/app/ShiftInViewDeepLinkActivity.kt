package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle

class ShiftInViewDeepLinkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent?.data
        val destination = uri?.host.orEmpty()
        val id = uri?.pathSegments?.firstOrNull().orEmpty()
        when {
            destination == "development" && id.isNotBlank() -> startActivity(
                Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", id)
            )
            else -> startActivity(Intent(this, ShiftInViewMainActivity::class.java))
        }
        finish()
    }
}
