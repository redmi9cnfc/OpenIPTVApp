package com.kraftplay.openiptv.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.kraftplay.openiptv.ui.components.EmbeddedWebAppConfig
import com.kraftplay.openiptv.ui.components.EmbeddedWebPlayer

@Composable
fun RuTubeScreen(onBack: () -> Unit) {
    EmbeddedWebPlayer(
        config = EmbeddedWebAppConfig(
            title = "RuTube",
            homeUrl = "https://rutube.ru",
            searchUrlPrefix = "https://rutube.ru/search/?query=",
            icon = Icons.Rounded.OndemandVideo,
            iconTint = Color(0xFF00A2E8),
            searchKeyboardDescription = tr("Клавиатура поиска RuTube"),
            voiceSearchDescription = tr("Голосовой поиск RuTube"),
            homeDescription = tr("Главная RuTube")
        ),
        onBack = onBack
    )
}
