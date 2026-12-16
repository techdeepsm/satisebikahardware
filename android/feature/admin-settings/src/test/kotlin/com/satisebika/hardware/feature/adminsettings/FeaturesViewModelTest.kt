package com.satisebika.hardware.feature.adminsettings

import com.satisebika.hardware.core.domain.SettingsRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.FeatureFlag
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.testing.FakeAdminFeaturesRepository
import com.satisebika.hardware.core.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FeaturesViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeAdminFeaturesRepository(
        listOf(
            FeatureFlag(FeatureKeys.HOME_BANNERS, true),
            FeatureFlag(FeatureKeys.CATALOGUE_SEARCH, true),
            FeatureFlag(FeatureKeys.TEMPLATE, false),
            FeatureFlag(FeatureKeys.PUSH, true),
        ),
    )

    @Test
    fun `shows the listed switches only, unbuilt ones left out`() {
        val state = FeaturesViewModel(repository).state.value
        assertEquals(SettingsRules.SWITCHES.map { it.first }, state.switches.map { it.key })
        assertFalse(state.switches.any { it.key == FeatureKeys.TEMPLATE || it.key == FeatureKeys.PUSH })
        assertTrue(state.switches.first { it.key == FeatureKeys.HOME_BANNERS }.enabled)
        assertFalse(state.switches.first { it.key == FeatureKeys.HOME_NOTICES }.enabled)
    }

    @Test
    fun `switching off is stored`() {
        val vm = FeaturesViewModel(repository)
        vm.setEnabled(FeatureKeys.HOME_BANNERS, false)
        assertFalse(repository.flags.first { it.key == FeatureKeys.HOME_BANNERS }.enabled)
        assertFalse(vm.state.value.switches.first { it.key == FeatureKeys.HOME_BANNERS }.enabled)
        assertEquals(FeatureKeys.HOME_BANNERS, vm.state.value.changed?.key)
    }

    @Test
    fun `a refusal puts the switch back`() {
        val vm = FeaturesViewModel(repository)
        repository.failures["setEnabled"] = AdminError.NOT_ALLOWED
        vm.setEnabled(FeatureKeys.CATALOGUE_SEARCH, false)
        assertTrue(vm.state.value.switches.first { it.key == FeatureKeys.CATALOGUE_SEARCH }.enabled)
        assertEquals(AdminError.NOT_ALLOWED, vm.state.value.actionError)
    }
}
