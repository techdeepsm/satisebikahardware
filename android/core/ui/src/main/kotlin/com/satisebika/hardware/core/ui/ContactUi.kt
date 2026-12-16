package com.satisebika.hardware.core.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.satisebika.hardware.core.common.ContactLinks
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.localisation.tr
import com.satisebika.hardware.core.model.AppLanguage
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.StoreSettings

object ContactStrings {
    val call = tr("কল করুন", "Call")
    val whatsapp = tr("হোয়াটসঅ্যাপ", "WhatsApp")
    val enquiry = tr("জিজ্ঞাসা", "Enquire")
    val noApp = tr("এই ফোনে এটি খোলার মতো অ্যাপ নেই", "No app on this phone can open this")

    /** The first line of every WhatsApp chat, so the shop knows the customer came from the app. */
    fun whatsappMessage(language: AppLanguage, productName: String? = null, unit: String? = null): String {
        val product = productName?.takeIf { it.isNotBlank() }
        return when (language) {
            AppLanguage.BN -> buildString {
                append("নমস্কার, আমি সতীসেবিকা হার্ডওয়্যার অ্যাপ থেকে লিখছি।")
                if (product != null) {
                    append(" \"").append(product).append('"')
                    unit?.takeIf { it.isNotBlank() }?.let { append(" (").append(it).append(")") }
                    append(" সম্পর্কে জানতে চাই।")
                }
            }
            AppLanguage.EN -> buildString {
                append("Hello, I'm writing from the Satisebika Hardware app.")
                if (product != null) {
                    append(" I'd like to know about \"").append(product).append('"')
                    unit?.takeIf { it.isNotBlank() }?.let { append(" (per ").append(it).append(")") }
                    append('.')
                }
            }
        }
    }
}

/** Hands contact actions to the phone's dialer, WhatsApp or maps app. */
class ContactLauncher internal constructor(private val context: Context) {
    fun call(phone: String) = open(ContactLinks.dial(phone), Intent.ACTION_DIAL)

    fun whatsapp(phone: String, message: String?) = open(ContactLinks.whatsapp(phone, message))

    fun map(settings: StoreSettings, label: String, address: String) {
        val pin = ContactLinks.mapPin(settings.latitude, settings.longitude, label, address)
        if (!tryOpen(pin, Intent.ACTION_VIEW)) open(ContactLinks.mapWeb(settings.latitude, settings.longitude, address))
    }

    private fun open(uri: String, action: String = Intent.ACTION_VIEW) {
        if (!tryOpen(uri, action)) Toast.makeText(context, noAppText, Toast.LENGTH_SHORT).show()
    }

    private fun tryOpen(uri: String, action: String): Boolean = try {
        context.startActivity(Intent(action, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }

    internal var noAppText: String = ContactStrings.noApp.en
}

@Composable
fun rememberContactLauncher(): ContactLauncher {
    val context = LocalContext.current
    val noApp = ContactStrings.noApp.resolve()
    return remember(context) { ContactLauncher(context) }.also { it.noAppText = noApp }
}

/**
 * Call, WhatsApp and Enquire side by side. Each button is shown only when its action is
 * given, so a switched-off feature leaves no gap.
 */
@Composable
fun ContactButtons(
    onCall: (() -> Unit)?,
    onWhatsapp: (() -> Unit)?,
    onEnquiry: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (onCall == null && onWhatsapp == null && onEnquiry == null) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        onCall?.let { ContactButton(ContactStrings.call, Icons.Outlined.Call, it, Style.Primary) }
        onWhatsapp?.let { ContactButton(ContactStrings.whatsapp, Icons.AutoMirrored.Outlined.Chat, it, Style.Tonal) }
        onEnquiry?.let { ContactButton(ContactStrings.enquiry, Icons.Outlined.EditNote, it, Style.Outlined) }
    }
}

private enum class Style { Primary, Tonal, Outlined }

@Composable
private fun RowScope.ContactButton(label: LocalizedText, icon: ImageVector, onClick: () -> Unit, style: Style) {
    val modifier = Modifier.weight(1f).heightIn(min = 48.dp)
    val padding = ButtonDefaults.ButtonWithIconContentPadding
    val content: @Composable RowScope.() -> Unit = {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label.resolve(), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    when (style) {
        Style.Primary -> Button(onClick, modifier, contentPadding = padding, content = content)
        Style.Tonal -> FilledTonalButton(onClick, modifier, contentPadding = padding, content = content)
        Style.Outlined -> OutlinedButton(onClick, modifier, contentPadding = padding, content = content)
    }
}
