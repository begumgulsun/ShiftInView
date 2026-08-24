package com.shiftinview.app

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigation.NavigationBarView

class ShiftInViewMainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!ShiftInViewSession.isPreview() && ShiftInViewFirebase.auth.currentUser == null) {
            startActivity(Intent(this, ShiftInViewAuthActivity::class.java))
            finish()
            return
        }
        if (!ShiftInViewFirstRun.isComplete(this)) {
            // First-run setup owns the foreground until it is complete. Do not inflate
            // the main navigation graph, request notification permission, or start feed
            // repositories behind onboarding; that can crash the whole process before
            // the user even chooses a language. Onboarding launches a fresh MainActivity
            // after it marks setup complete.
            startActivity(Intent(this, ShiftInViewOnboardingActivity::class.java))
            finish()
            return
        }
        setContentView(R.layout.shiftinview_activity_main)
        ShiftInViewDeviceRegistration.ensureRegistered(this)
        ShiftInViewBriefingRepository.beginSession()
        ShiftInViewProgressRepository.recordActiveDay()
        ShiftInViewQuickGlanceRepository.refresh(this)
        val navHost = supportFragmentManager.findFragmentById(R.id.shiftinview_nav_host) as NavHostFragment
        val nav = navHost.navController
        val bottomNav = findViewById<BottomNavigationView>(R.id.shiftinview_bottom_nav)
        bottomNav.labelVisibilityMode = if (ShiftInViewDeviceQa.isCompact(this)) NavigationBarView.LABEL_VISIBILITY_SELECTED else NavigationBarView.LABEL_VISIBILITY_LABELED
        val navStates = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        val navColors = intArrayOf(ShiftInViewUi.accentColor(this), ShiftInViewUi.mutedColor(this))
        bottomNav.itemIconTintList = ColorStateList(navStates, navColors)
        bottomNav.itemTextColor = ColorStateList(navStates, navColors)
        bottomNav.setBackgroundColor(ShiftInViewUi.surfaceColor(this))
        bottomNav.setupWithNavController(nav)
        ShiftInViewDeviceQa.prepareActivity(this, findViewById<android.view.View>(R.id.shiftinview_nav_host).rootView)
        nav.addOnDestinationChangedListener { _, destination, _ ->
            val screenName = when (destination.id) {
                R.id.shiftinview_for_you -> "for_you"
                R.id.shiftinview_explore -> "explore"
                R.id.shiftinview_create -> "create"
                R.id.shiftinview_community -> "community"
                R.id.shiftinview_profile -> "profile"
                else -> "main"
            }
            ShiftInViewTelemetry.screen(this, screenName)
        }
        if (savedInstanceState == null) {
            val dest = when(intent.getStringExtra("tab")) {
                "following" -> R.id.shiftinview_for_you
                "explore" -> R.id.shiftinview_explore
                "create" -> R.id.shiftinview_create
                "community" -> R.id.shiftinview_community
                "profile" -> R.id.shiftinview_profile
                else -> R.id.shiftinview_for_you
            }
            if (dest != nav.currentDestination?.id) nav.navigate(dest)
        }
    }
}
