package com.snapsi.booth.ui.flow

import androidx.navigation.NavHostController
import com.snapsi.booth.core.event.CaptureMode
import com.snapsi.booth.core.flow.GuestFlowRules
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.ui.nav.Routes

/**
 * Round C guest flow order (D105): idle → layout (always) → package (when there is a choice) → payment (when
 * needed) → camera → processing → printing → download QR → play again.
 */
object GuestFlow {
    fun modeName(m: CaptureMode) = m.name.lowercase()

    fun modeOf(name: String?): CaptureMode = CaptureMode.entries.firstOrNull { it.name.equals(name, true) } ?: CaptureMode.PHOTO

    /** From the idle screen (tap, volume key or motion). */
    fun start(nav: NavHostController) = nav.navigate(Routes.LAYOUTS) { launchSingleTop = true }

    /** A layout (photo) or GIF/boomerang card was chosen. */
    fun afterLayout(nav: NavHostController, e: Event, layoutId: String, mode: CaptureMode) {
        if (GuestFlowRules.showPackageStep(e.config, mode)) nav.navigate(Routes.packages(layoutId))
        else afterPackage(nav, e, layoutId, if (mode == CaptureMode.PHOTO) e.config.flow.packages.first().id else "", mode)
    }

    /** A package was chosen (or the only one was taken): payment if needed, else straight to the camera. */
    fun afterPackage(nav: NavHostController, e: Event, layoutId: String, packageId: String, mode: CaptureMode, fromPlayAgain: Boolean = false) {
        val pkg = if (mode == CaptureMode.PHOTO) e.config.flow.packageOrDefault(packageId.ifBlank { null }) else null
        val route = if (GuestFlowRules.paymentNeeded(e.config, pkg, mode)) {
            Routes.payment("session", mode = modeName(mode), layoutId = layoutId, packageId = pkg?.id.orEmpty())
        } else {
            Routes.capture(layoutId, mode = modeName(mode), packageId = pkg?.id.orEmpty())
        }
        if (fromPlayAgain) nav.navigate(route) { popUpTo(Routes.WELCOME) } else nav.navigate(route)
    }
}
