package com.satisebika.hardware.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.designsystem.component.IconBadge
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.LocalizedText

/** Words every admin screen uses. */
object AdminUiStrings {
    val retry = tr("আবার চেষ্টা করুন", "Try again")
    val save = tr("সেভ করুন", "Save")
    val saving = tr("সেভ হচ্ছে…", "Saving…")
    val saved = tr("সেভ হয়েছে", "Saved")
    val cancel = tr("বাতিল", "Cancel")
    val back = tr("ফিরে যান", "Back")
    val refresh = tr("আবার লোড করুন", "Refresh")
    val search = tr("খুঁজুন", "Search")

    fun error(error: AdminError): LocalizedText = when (error) {
        AdminError.OFFLINE -> tr(
            "ইন্টারনেট নেই। কিছুই বদলায়নি, সংযোগ পেলে আবার চেষ্টা করুন।",
            "No internet. Nothing was changed; try again when you're connected.",
        )
        AdminError.SIGNED_OUT -> tr(
            "আপনার সাইন-ইন শেষ হয়ে গেছে। আবার সাইন ইন করুন।",
            "Your sign-in has ended. Please sign in again.",
        )
        AdminError.NOT_ALLOWED -> tr(
            "এটি করার অনুমতি আপনার নেই, বা তথ্যটি নিয়ম মানছে না।",
            "You don't have permission for this, or the details break a rule.",
        )
        AdminError.BAD_FILE -> tr(
            "ছবিটি খোলা গেল না। অন্য একটি ছবি বেছে নিন।",
            "This photo couldn't be opened. Please pick another one.",
        )
        AdminError.SERVER -> tr(
            "সার্ভারে সমস্যা হয়েছে। একটু পরে আবার চেষ্টা করুন।",
            "Something went wrong on the server. Please try again shortly.",
        )
    }
}

/** Centres admin content and keeps it readable on tablets. */
@Composable
fun AdminWidth(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 720.dp).fillMaxSize(), content = content)
    }
}

/** The title row at the top of an admin screen, with optional action buttons on the right. */
@Composable
fun AdminHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        actions()
    }
}

@Composable
fun AdminLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Brand.Orange)
    }
}

/** Explains a failed read or save in plain words, with a retry button when one helps. */
@Composable
fun AdminErrorCard(error: AdminError, modifier: Modifier = Modifier, detail: String? = null, onRetry: (() -> Unit)? = null) {
    BrandCard(modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val icon = when (error) {
                AdminError.OFFLINE -> Icons.Outlined.CloudOff
                AdminError.SIGNED_OUT, AdminError.NOT_ALLOWED -> Icons.Outlined.Lock
                AdminError.SERVER, AdminError.BAD_FILE -> Icons.Outlined.ErrorOutline
            }
            IconBadge(icon, tint = MaterialTheme.colorScheme.error, container = Brand.ClosedTint, size = 40.dp, iconSize = 22.dp)
            Column(Modifier.weight(1f)) {
                Text(AdminUiStrings.error(error).resolve(), style = MaterialTheme.typography.bodyMedium)
                if (!detail.isNullOrBlank()) {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (onRetry != null) {
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp).fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(AdminUiStrings.retry.resolve()) }
        }
    }
}
