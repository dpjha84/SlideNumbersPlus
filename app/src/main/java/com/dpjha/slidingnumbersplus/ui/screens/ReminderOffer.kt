package com.dpjha.slidingnumbersplus.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dpjha.slidingnumbersplus.ui.GoldButton
import com.dpjha.slidingnumbersplus.ui.Small
import com.dpjha.slidingnumbersplus.ui.TextLink
import com.dpjha.slidingnumbersplus.ui.Title
import com.dpjha.slidingnumbersplus.ui.panel
import com.dpjha.slidingnumbersplus.ui.theme.Ink

/** Asks once whether the player wants the daily puzzle reminder. Android's own question follows a yes. */
@Composable
fun ReminderOffer(yes: () -> Unit, no: () -> Unit) {
    BackHandler(onBack = no)
    Box(
        // swallows taps meant for the win card underneath
        Modifier.fillMaxSize().background(Color(0xCC120A30)).clickable(remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(24.dp).widthIn(max = 380.dp).fillMaxWidth().panel(color = Ink).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Title("A new puzzle every day", 24)
            Small(
                "Solve the daily puzzle to build a streak and open chests. Want a reminder around 7 in the evening if you have not played it?",
                Modifier.padding(top = 8.dp, bottom = 16.dp), size = 14, align = TextAlign.Center,
            )
            GoldButton("Remind me", calm = true, onClick = yes)
            TextLink("No thanks", Modifier.padding(top = 8.dp), onClick = no)
        }
    }
}
