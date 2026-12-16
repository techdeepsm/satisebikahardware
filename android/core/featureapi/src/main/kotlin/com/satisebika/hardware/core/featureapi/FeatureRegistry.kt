package com.satisebika.hardware.core.featureapi

import com.satisebika.hardware.core.model.FeatureFlags
import dagger.Module
import dagger.multibindings.Multibinds
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

/** Everything the feature modules contributed, filtered by the live feature flags. */
@Singleton
class FeatureRegistry @Inject constructor(
    customer: Set<@JvmSuppressWildcards CustomerFeature>,
    sections: Set<@JvmSuppressWildcards HomeSectionRenderer>,
    admin: Set<@JvmSuppressWildcards AdminFeature>,
) {
    val customerFeatures: List<CustomerFeature> = customer.sortedBy { it.route }
    val adminFeatures: List<AdminFeature> = admin.sortedBy { it.order }
    private val renderers: Map<String, HomeSectionRenderer> = sections.associateBy { it.type }

    fun activeCustomerFeatures(flags: FeatureFlags, versionCode: Int): List<CustomerFeature> =
        customerFeatures.filter { isOn(it.flagKey, flags, versionCode) }

    fun bottomBar(flags: FeatureFlags, versionCode: Int): List<CustomerFeature> =
        activeCustomerFeatures(flags, versionCode)
            .filter { it.bottomBar != null }
            .sortedBy { it.bottomBar!!.order }

    /** Renderer for a section, or null when the type is unknown or its flag is off. */
    fun rendererFor(type: String, flags: FeatureFlags, versionCode: Int): HomeSectionRenderer? =
        renderers[type]?.takeIf { isOn(it.flagKey, flags, versionCode) }

    fun activeAdminFeatures(flags: FeatureFlags, versionCode: Int, permissions: Set<String>): List<AdminFeature> =
        adminFeatures.filter { isOn(it.flagKey, flags, versionCode) && it.requiredPermission in permissions }

    /** A blank key ([ALWAYS_ON]) marks a core screen that can't be switched off, such as Home. */
    private fun isOn(key: String, flags: FeatureFlags, versionCode: Int) =
        key == ALWAYS_ON || flags.isActive(key, versionCode)

    companion object {
        const val ALWAYS_ON = ""
    }
}

/** Declares the sets so the app builds even before any module contributes to one of them. */
@Module
@InstallIn(SingletonComponent::class)
abstract class FeatureSetsModule {
    @Multibinds abstract fun customerFeatures(): Set<CustomerFeature>
    @Multibinds abstract fun homeSections(): Set<HomeSectionRenderer>
    @Multibinds abstract fun adminFeatures(): Set<AdminFeature>
}
