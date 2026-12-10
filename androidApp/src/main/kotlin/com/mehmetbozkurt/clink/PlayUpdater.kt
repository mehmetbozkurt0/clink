package com.mehmetbozkurt.clink

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability

/**
 * Play's full-screen update page (In-App Updates, immediate), opened when the app is too old to play
 * (spec 2026-12-10-forced-update). Where Play can't show it (a build not installed from Play, no update offered yet),
 * the app's Play Store page opens instead. Create in onCreate: the result launcher must be registered before start.
 */
class PlayUpdater(private val activity: ComponentActivity) {
    private val manager = AppUpdateManagerFactory.create(activity)

    // The result doesn't matter: an applied update restarts the app, anything else leaves the lock screen up.
    // Lint reads Play Core's old declared Fragment (1.1.0); the build resolves 1.5.7 and this is a ComponentActivity.
    @SuppressLint("InvalidFragmentVersionForActivityResult")
    private val launcher = activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {}

    /** Wanted by the lock screen; true from the first [start] on, so [resume] continues a half-done update. */
    private var wanted = false

    fun start() {
        wanted = true
        manager.appUpdateInfo
            .addOnSuccessListener { info -> if (!launch(info)) openStorePage() }
            .addOnFailureListener { openStorePage() }
    }

    /** From onResume: an immediate update left mid-way (the player switched apps) is picked up again. */
    fun resume() {
        if (!wanted) return
        manager.appUpdateInfo.addOnSuccessListener { info ->
            if (info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) launch(info)
        }
    }

    private fun launch(info: AppUpdateInfo): Boolean {
        val ready = info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS ||
            (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE))
        if (!ready) return false
        return manager.startUpdateFlowForResult(info, launcher, AppUpdateOptions.defaultOptions(AppUpdateType.IMMEDIATE))
    }

    private fun openStorePage() {
        val id = activity.packageName
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$id")))
        } catch (_: ActivityNotFoundException) {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$id")))
        }
    }
}
