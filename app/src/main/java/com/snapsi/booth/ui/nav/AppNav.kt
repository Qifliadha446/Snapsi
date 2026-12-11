package com.snapsi.booth.ui.nav

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.snapsi.booth.ui.capture.CaptureScreen
import com.snapsi.booth.ui.events.EventEditorScreen
import com.snapsi.booth.ui.sharing.SharingScreen
import com.snapsi.booth.ui.events.EventsScreen
import com.snapsi.booth.ui.layout.LayoutChooserScreen
import com.snapsi.booth.ui.payment.PaymentScreen
import com.snapsi.booth.ui.settings.SettingsScreen
import com.snapsi.booth.ui.start.SplashScreen
import com.snapsi.booth.ui.start.WizardScreen
import com.snapsi.booth.ui.welcome.WelcomeScreen

object Routes {
    const val SPLASH = "splash"
    const val WIZARD = "wizard"
    const val EVENTS = "events"
    const val EDITOR = "event/{id}"
    const val WELCOME = "welcome"
    const val SETTINGS = "settings?tab={tab}"
    const val LAYOUTS = "layouts"
    const val PACKAGES = "packages?layoutId={layoutId}"
    const val PLAY_AGAIN = "playAgain/{sessionId}"
    const val REPORT = "report"
    const val BACKUP = "backup"
    const val FRAME_EDITOR = "frameEditor"
    const val CAPTURE = "capture?layoutId={layoutId}&paymentId={paymentId}&session={session}&mode={mode}&retake={retake}&packageId={packageId}"
    const val REVIEW = "review/{sessionId}"
    const val PRINTING = "printing/{sessionId}"
    const val SHARING = "sharing/{sessionId}"
    const val PAYMENT = "payment?item={item}&sessionId={sessionId}&mode={mode}&layoutId={layoutId}&packageId={packageId}"
    const val STORAGE_PROBLEM = "storageProblem"
    const val HOME_APP = "homeApp"
    const val MEDIA = "media?session={session}"
    const val MEDIA_PREVIEW = "mediaPreview/{id}?session={session}&filter={filter}"
    const val GALLERY = "gallery"
    const val GALLERY_SESSION = "gallery/{sessionId}"
    const val SLIDESHOW = "slideshow"
    /** V1 staff home, readiness check, pause screen and end-of-event steps. */
    const val DASHBOARD = "dashboard"
    const val READINESS = "readiness"
    const val PAUSE = "pause"
    const val END_EVENT = "endEvent"
    /** 1.1.0 "Siapkan acara" for an event: [step] opens one step (blank = resume), [fresh] shows "Mulai baru / Salin" first. */
    const val SETUP = "setup/{id}?step={step}&fresh={fresh}"

    /** Guest screens: the hidden staff corner (3 taps + PIN → quick menu) sits on top of these. */
    val GUEST = setOf(WELCOME, LAYOUTS, PACKAGES, PAYMENT, CAPTURE, REVIEW, PRINTING, SHARING, PLAY_AGAIN, GALLERY, GALLERY_SESSION, SLIDESHOW)

    fun editor(id: String) = "event/$id"
    fun setup(id: String, step: String = "", fresh: Boolean = false) = "setup/$id?step=$step&fresh=$fresh"
    fun settings(tab: String = "") = "settings?tab=$tab"
    fun packages(layoutId: String) = "packages?layoutId=$layoutId"
    fun playAgain(sessionId: String) = "playAgain/$sessionId"
    fun capture(layoutId: String = "", paymentId: String = "", session: String = "", mode: String = "photo", retake: Int = 0, packageId: String = "") =
        "capture?layoutId=$layoutId&paymentId=$paymentId&session=$session&mode=$mode&retake=$retake&packageId=$packageId"
    fun review(sessionId: String) = "review/$sessionId"
    fun media(session: String = "") = "media?session=$session"
    fun mediaPreview(id: Long, session: String = "", filter: String = "ALL") = "mediaPreview/$id?session=$session&filter=$filter"
    fun gallerySession(sessionId: String) = "gallery/$sessionId"
    fun printing(sessionId: String) = "printing/$sessionId"
    fun sharing(sessionId: String) = "sharing/$sessionId"
    fun payment(item: String, sessionId: String = "", mode: String = "photo", layoutId: String = "", packageId: String = "") =
        "payment?item=$item&sessionId=$sessionId&mode=$mode&layoutId=$layoutId&packageId=$packageId"
}

/** Current route, for debug jank logging (read by the debug-only JankLogger). */
object ScreenTracker {
    @Volatile var current: String = "start"
}

/** The app's single screen transition: fade + 3 % scale, 280 ms in, 200 ms out. */
object ScreenTransition {
    const val IN_MS = 280
    const val OUT_MS = 200
    val enter: EnterTransition = fadeIn(tween(IN_MS, easing = FastOutSlowInEasing)) +
        scaleIn(tween(IN_MS, easing = FastOutSlowInEasing), initialScale = 0.97f)
    val exit: ExitTransition = fadeOut(tween(OUT_MS, easing = FastOutSlowInEasing)) +
        scaleOut(tween(OUT_MS, easing = FastOutSlowInEasing), targetScale = 1.02f)
}

/** Navigate to [route] and clear the back stack, used for "back to start" style transitions. */
fun NavHostController.resetTo(route: String) {
    navigate(route) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}

@Composable
fun AppNav(nav: NavHostController = rememberNavController()) {
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route?.substringBefore('?')?.substringBefore('/') ?: "start"
    androidx.compose.runtime.SideEffect { ScreenTracker.current = route }
    Box(Modifier.fillMaxSize()) {
        AppNavHost(nav)
        if (entry?.destination?.route in Routes.GUEST) {
            com.snapsi.booth.ui.staff.HiddenStaffCorner(nav, Modifier.align(Alignment.TopEnd))
        }
    }
}

@Composable
private fun AppNavHost(nav: NavHostController) {
    // Phone polish: one short transition for every screen (280 ms fade + slight scale), forward and back.
    NavHost(
        nav, startDestination = Routes.SPLASH,
        enterTransition = { ScreenTransition.enter }, exitTransition = { ScreenTransition.exit },
        popEnterTransition = { ScreenTransition.enter }, popExitTransition = { ScreenTransition.exit },
    ) {
        composable(Routes.DASHBOARD) { com.snapsi.booth.ui.staff.DashboardScreen(nav) }
        composable(Routes.READINESS) { com.snapsi.booth.ui.staff.ReadinessScreen(nav) }
        composable(Routes.PAUSE) { com.snapsi.booth.ui.staff.PauseScreen(nav) }
        composable(Routes.END_EVENT) { com.snapsi.booth.ui.staff.EndEventScreen(nav) }
        composable(Routes.SPLASH) { SplashScreen(nav) }
        composable(Routes.EVENTS) { EventsScreen(nav) }
        composable(Routes.EDITOR, arguments = listOf(navArgument("id") { type = NavType.StringType })) {
            EventEditorScreen(nav, it.arguments?.getString("id").orEmpty())
        }
        composable(Routes.WELCOME) { WelcomeScreen(nav) }
        composable(
            Routes.SETUP,
            arguments = listOf(
                navArgument("id") { type = NavType.StringType },
                navArgument("step") { type = NavType.StringType; defaultValue = "" },
                navArgument("fresh") { type = NavType.BoolType; defaultValue = false },
            ),
        ) {
            com.snapsi.booth.ui.setup.SetupScreen(
                nav, it.arguments?.getString("id").orEmpty(), it.arguments?.getString("step").orEmpty(), it.arguments?.getBoolean("fresh") == true,
            )
        }
        composable(
            Routes.SETTINGS,
            arguments = listOf(navArgument("tab") { type = NavType.StringType; defaultValue = "" }),
        ) { SettingsScreen(nav, it.arguments?.getString("tab").orEmpty()) }
        composable(Routes.LAYOUTS) { LayoutChooserScreen(nav) }
        composable(Routes.PACKAGES, arguments = listOf(navArgument("layoutId") { type = NavType.StringType; defaultValue = "" })) {
            com.snapsi.booth.ui.flow.PackageScreen(nav, it.arguments?.getString("layoutId").orEmpty())
        }
        composable(Routes.FRAME_EDITOR) { com.snapsi.booth.ui.frame.FrameEditorScreen(nav) }
        composable(Routes.REPORT) { com.snapsi.booth.ui.report.EventReportScreen(nav) }
        composable(Routes.BACKUP) { com.snapsi.booth.ui.report.BackupScreen(nav) }
        composable(Routes.PLAY_AGAIN, arguments = listOf(navArgument("sessionId") { type = NavType.StringType })) {
            com.snapsi.booth.ui.flow.PlayAgainScreen(nav, it.arguments?.getString("sessionId").orEmpty())
        }

        composable(
            Routes.CAPTURE,
            arguments = listOf(
                navArgument("layoutId") { type = NavType.StringType; defaultValue = "" },
                navArgument("paymentId") { type = NavType.StringType; defaultValue = "" },
                navArgument("session") { type = NavType.StringType; defaultValue = "" },
                navArgument("mode") { type = NavType.StringType; defaultValue = "photo" },
                navArgument("retake") { type = NavType.StringType; defaultValue = "0" },
                navArgument("packageId") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { CaptureScreen(nav) }
        composable(Routes.REVIEW, arguments = listOf(navArgument("sessionId") { type = NavType.StringType })) {
            com.snapsi.booth.ui.components.GuestTheme { com.snapsi.booth.ui.review.ReviewScreen(nav, it.arguments?.getString("sessionId").orEmpty()) }
        }
        composable(Routes.PRINTING, arguments = listOf(navArgument("sessionId") { type = NavType.StringType })) {
            com.snapsi.booth.ui.review.PrintingScreen(nav, it.arguments?.getString("sessionId").orEmpty())
        }
        composable(Routes.WIZARD) { WizardScreen(nav) }
        composable(Routes.HOME_APP) { com.snapsi.booth.ui.kiosk.HomeAppScreen(nav) }
        composable(Routes.MEDIA, arguments = listOf(navArgument("session") { type = NavType.StringType; defaultValue = "" })) {
            com.snapsi.booth.ui.media.StaffMediaScreen(nav, it.arguments?.getString("session").orEmpty())
        }
        composable(
            Routes.MEDIA_PREVIEW,
            arguments = listOf(
                navArgument("id") { type = NavType.LongType },
                navArgument("session") { type = NavType.StringType; defaultValue = "" },
                navArgument("filter") { type = NavType.StringType; defaultValue = "ALL" },
            ),
        ) {
            com.snapsi.booth.ui.media.MediaPreviewScreen(
                nav, it.arguments?.getLong("id") ?: 0L, it.arguments?.getString("session").orEmpty(), it.arguments?.getString("filter").orEmpty(),
            )
        }
        composable(Routes.GALLERY) { com.snapsi.booth.ui.components.GuestTheme { com.snapsi.booth.ui.media.GalleryScreen(nav) } }
        composable(Routes.GALLERY_SESSION, arguments = listOf(navArgument("sessionId") { type = NavType.StringType })) {
            com.snapsi.booth.ui.components.GuestTheme { com.snapsi.booth.ui.media.GallerySessionScreen(nav, it.arguments?.getString("sessionId").orEmpty()) }
        }
        composable(Routes.SLIDESHOW) { com.snapsi.booth.ui.media.SlideshowScreen(nav) }
        composable(Routes.SHARING, arguments = listOf(navArgument("sessionId") { type = NavType.StringType })) {
            SharingScreen(nav, it.arguments?.getString("sessionId").orEmpty())
        }
        composable(
            Routes.PAYMENT,
            arguments = listOf(
                navArgument("item") { type = NavType.StringType; defaultValue = "session" },
                navArgument("sessionId") { type = NavType.StringType; defaultValue = "" },
                navArgument("mode") { type = NavType.StringType; defaultValue = "photo" },
                navArgument("layoutId") { type = NavType.StringType; defaultValue = "" },
                navArgument("packageId") { type = NavType.StringType; defaultValue = "" },
            ),
        ) {
            PaymentScreen(
                nav, it.arguments?.getString("item").orEmpty().ifBlank { "session" }, it.arguments?.getString("sessionId").orEmpty(),
                it.arguments?.getString("mode").orEmpty().ifBlank { "photo" },
                it.arguments?.getString("layoutId").orEmpty(), it.arguments?.getString("packageId").orEmpty(),
            )
        }
    }
}
