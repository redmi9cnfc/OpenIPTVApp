package com.kraftplay.openiptv.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.kraftplay.openiptv.ui.components.EmbeddedWebAppConfig
import com.kraftplay.openiptv.ui.components.EmbeddedWebPlayer

@Composable
fun YouTubeScreen(onBack: () -> Unit) {
    EmbeddedWebPlayer(
        config = EmbeddedWebAppConfig(
            title = "YouTube",
            homeUrl = "https://m.youtube.com",
            searchUrlPrefix = "https://m.youtube.com/results?search_query=",
            icon = Icons.Rounded.PlayCircle,
            iconTint = Color(0xFFFF0000),
            searchKeyboardDescription = tr("Клавиатура поиска YouTube"),
            voiceSearchDescription = tr("Голосовой поиск YouTube"),
            homeDescription = tr("Главная YouTube")
        ),
        onBack = onBack
    )
}
