package com.ybvr.ybvrmobiledemoapp.screens.contentListScreen.contentListScreenPhone

import android.content.Context
import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.ybvr.ybvrmobiledemoapp.R
import com.ybvr.ybvrmobiledemoapp.ui.theme.Generic700
import com.ybvr.ybvrmobiledemoapp.ui.theme.White
import androidx.navigation.NavController
import com.ybvr.ybvrmobiledemoapp.screens.contentListScreen.VideoLibrary
import com.ybvr.ybvrmobiledemoapp.viewmodels.VideoContentViewModel

/**
 * The content selector for phone devices.
 *
 * One column: a portrait phone has room for a single card per row. The layout itself is [VideoLibrary]; this exists as the per-form-factor seam, so a
 * customer can diverge one device class without touching the others.
 *
 * @param navController navigation controller used to open the player.
 * @param context application context, unused here but kept for parity with the other variants.
 * @param viewModel supplies the catalogue and records the selection.
 */
@Composable
fun ContentListPhoneContent(
    navController: NavController,
    context: Context,
    viewModel: VideoContentViewModel
) {
    VideoLibrary(navController = navController, viewModel = viewModel, columns = 1)
}

@SuppressLint("RestrictedApi")
@Composable
fun TopBar(navController: NavController, elevation: Int, deviceType: Int, screen: String) {

    TopAppBar(
        contentColor = White, backgroundColor = Generic700, elevation = elevation.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painterResource(id = R.drawable.company_logo_small),
                contentDescription = "Small company Logo",
                tint = White, modifier = Modifier.padding(start = 19.dp)
            )
            Text(
                text = "Mobile Demo APP", modifier = Modifier.padding(4.dp),
                style = MaterialTheme.typography.h6, color = White
            )
        }
    }
}
