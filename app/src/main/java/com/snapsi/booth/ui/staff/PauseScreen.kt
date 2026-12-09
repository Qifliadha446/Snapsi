package com.snapsi.booth.ui.staff

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.ui.components.GuestScaffold
import com.snapsi.booth.ui.components.GuestSubtitle
import com.snapsi.booth.ui.components.GuestTitle
import com.snapsi.booth.ui.components.KioskWindow
import com.snapsi.booth.ui.components.PillButton
import com.snapsi.booth.ui.components.PillKind
import com.snapsi.booth.ui.components.SnapsiLogo
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.pin.LocalStaffGate
import com.snapsi.booth.ui.theme.BoothTheme

/** V1 pause screen "istirahat sebentar" (mockup 10). A tap asks for the PIN; then the booth goes back to idle. */
@Composable
fun PauseScreen(nav: NavHostController) {
    val gate = LocalStaffGate.current
    KioskWindow(keepOn = true, hideBars = true)
    val resume: () -> Unit = { gate.request(force = true) { nav.resetTo(Routes.WELCOME) } }
    BackHandler { resume() }
    PauseContent(onTap = resume)
}

@Composable
fun PauseContent(onTap: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, onClick = onTap)) {
        GuestScaffold {
            SnapsiLogo(Modifier.widthIn(max = if (BoothTheme.dims.isTablet) 360.dp else 220.dp).fillMaxWidth())
            Image(painterResource(R.drawable.illus_pause), null, Modifier.size(if (BoothTheme.dims.isTablet) 320.dp else 220.dp))
            GuestTitle(stringResource(R.string.v1_pause_title), hero = true)
            GuestSubtitle(stringResource(R.string.v1_pause_sub))
            PillButton(stringResource(R.string.v1_tagline), onTap, kind = PillKind.OutlineOnRed)
        }
    }
}
