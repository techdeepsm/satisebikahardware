package com.satisebika.hardware.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationImportant
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.NoticeStyle

/** How each notice style looks: the same on the home page and in the admin preview. */
data class NoticeLook(val container: Color, val content: Color, val icon: ImageVector)

@Composable
fun noticeLook(style: NoticeStyle): NoticeLook {
    val colors = MaterialTheme.colorScheme
    return when (style) {
        NoticeStyle.INFO -> NoticeLook(colors.primaryContainer, colors.onPrimaryContainer, Icons.Outlined.Info)
        NoticeStyle.WARNING -> NoticeLook(colors.tertiaryContainer, colors.onTertiaryContainer, Icons.Outlined.WarningAmber)
        NoticeStyle.SUCCESS -> NoticeLook(Brand.OpenTint, Brand.OpenText, Icons.Outlined.CheckCircle)
        NoticeStyle.ALERT -> NoticeLook(colors.errorContainer, colors.onErrorContainer, Icons.Outlined.NotificationImportant)
    }
}

/** The name of each style, for the admin's style picker. */
fun noticeStyleName(style: NoticeStyle): LocalizedText = when (style) {
    NoticeStyle.INFO -> tr("তথ্য", "Info")
    NoticeStyle.WARNING -> tr("সতর্কতা", "Warning")
    NoticeStyle.SUCCESS -> tr("সুখবর", "Good news")
    NoticeStyle.ALERT -> tr("জরুরি", "Urgent")
}

/** One notice as customers see it. */
@Composable
fun NoticeCard(text: String, style: NoticeStyle, modifier: Modifier = Modifier) {
    val look = noticeLook(style)
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = look.container, contentColor = look.content) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            Icon(look.icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
