package com.satisebika.hardware.feature.storeinfo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.satisebika.hardware.core.designsystem.component.BrandCard
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.HomeSectionRenderer
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.HomeSection
import com.satisebika.hardware.core.model.HomeSectionTypes
import com.satisebika.hardware.core.ui.ContactButtons
import com.satisebika.hardware.core.ui.ContactStrings
import com.satisebika.hardware.core.ui.rememberContactLauncher
import javax.inject.Inject

/** Home's "contact the shop" card: Call, WhatsApp and Enquire, each shown only when switched on. */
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
        BrandCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(StoreInfoStrings.quickContactTitle.resolve(), style = MaterialTheme.typography.titleMedium)
                Text(
                    StoreInfoStrings.quickContactBody.resolve(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ContactButtons(
                    onCall = if (current.contact.call) {
                        { viewModel.onCall(); launcher.call(current.settings.phone) }
                    } else null,
                    onWhatsapp = if (current.contact.whatsapp) {
                        { viewModel.onWhatsapp(); launcher.whatsapp(current.settings.whatsapp, ContactStrings.whatsappMessage(language)) }
                    } else null,
                    onEnquiry = if (current.contact.enquiry) {
                        { navigator.navigate(Routes.enquiry()) }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
