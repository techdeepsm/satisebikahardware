package com.satisebika.hardware.feature.storeinfo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.HomeSectionRenderer
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.HomeSection
import com.satisebika.hardware.core.model.HomeSectionTypes
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.ui.ContactStrings
import com.satisebika.hardware.core.ui.rememberContactLauncher
import javax.inject.Inject

/** Home's "contact the shop" row: Call, WhatsApp, Directions and Enquire, each shown only when switched on. */
class QuickContactRenderer @Inject constructor() : HomeSectionRenderer {
    override val type = HomeSectionTypes.QUICK_CONTACT
    override val flagKey = FeatureKeys.HOME_CONTACT

    @Composable
    override fun Content(section: HomeSection, navigator: AppNavigator) {
        val viewModel: QuickContactViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val current = state ?: return
        if (!current.contact.any) return
        val language = LocalAppLanguage.current
        val launcher = rememberContactLauncher()
        val settings = current.settings
        val name = settings.name.resolve()
        val address = settings.address.resolve()
        BrandCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    StoreInfoStrings.quickContactTitle.resolve(),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    if (current.contact.call) {
                        RoundAction(Icons.Outlined.Call, ContactStrings.call, Brand.Navy, Brand.NavyTint) {
                            viewModel.onCall(); launcher.call(settings.phone)
                        }
                    }
                    if (current.contact.whatsapp) {
                        RoundAction(Icons.AutoMirrored.Outlined.Chat, ContactStrings.whatsapp, Brand.OpenText, Brand.OpenTint) {
                            viewModel.onWhatsapp(); launcher.whatsapp(settings.whatsapp, ContactStrings.whatsappMessage(language))
                        }
                    }
                    RoundAction(Icons.Outlined.Directions, StoreInfoStrings.directions, Brand.OrangeDark, Brand.OrangeTint) {
                        launcher.map(settings, name, address)
                    }
                    if (current.contact.enquiry) {
                        RoundAction(Icons.Outlined.EditNote, ContactStrings.enquiry, Brand.Navy, Brand.Gold.copy(alpha = 0.35f)) {
                            navigator.openTab(Routes.ENQUIRY)
                        }
                    }
                }
            }
        }
    }
}

/** A round tinted icon with its label underneath; the whole column is the button. */
@Composable
private fun RoundAction(icon: ImageVector, label: LocalizedText, tint: Color, container: Color, onClick: () -> Unit) {
    Column(
        Modifier
            .widthIn(min = 72.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(52.dp).background(container, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Text(label.resolve(), style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}
