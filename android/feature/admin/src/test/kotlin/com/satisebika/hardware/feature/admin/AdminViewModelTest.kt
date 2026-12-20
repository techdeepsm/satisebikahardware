package com.satisebika.hardware.feature.admin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.navigation.NavGraphBuilder
import com.satisebika.hardware.core.featureapi.AdminFeature
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.FeatureRegistry
import com.satisebika.hardware.core.model.AdminAccount
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.CreateLoginResult
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.SignInError
import com.satisebika.hardware.core.testing.FakeAdminAuthRepository
import com.satisebika.hardware.core.testing.FakeAdminDashboardRepository
import com.satisebika.hardware.core.testing.FakeAppInfo
import com.satisebika.hardware.core.testing.FakeFeatureFlagRepository
import com.satisebika.hardware.core.testing.MainDispatcherRule
import com.satisebika.hardware.core.testing.RecordingAnalyticsTracker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private class FakeTool(
    override val route: String,
    override val requiredPermission: String,
    override val flagKey: String = FeatureRegistry.ALWAYS_ON,
) : AdminFeature {
    override val title = LocalizedText(route, route)
    override val icon = Icons.Outlined.Inbox
    override val order = 0
    override fun NavGraphBuilder.register(navigator: AppNavigator) = Unit
}

class AdminViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val staff = AdminAccount(
        userId = "u2",
        email = "staff@shop.in",
        displayName = "Rahim",
        roleName = LocalizedText("কর্মী", "Staff"),
        permissions = Permissions.STAFF_DEFAULT,
    )
    private val demo = staff.copy(userId = "u9", email = "u.demo@login.satisebika.invalid", isDemo = true)
    private val auth = FakeAdminAuthRepository(mapOf("staff@shop.in" to staff, "u.demo@login.satisebika.invalid" to demo))
    private val analytics = RecordingAnalyticsTracker()
    private val registry = FeatureRegistry(
        customer = emptySet(),
        sections = emptySet(),
        admin = setOf(
            FakeTool("admin/enquiries", Permissions.ENQUIRIES_VIEW),
            FakeTool("admin/staff", Permissions.STAFF_MANAGE),
            FakeTool("admin/notices", Permissions.ENQUIRIES_VIEW, flagKey = "notices.off"),
        ),
    )

    private val dashboard = FakeAdminDashboardRepository()

    private fun viewModel() = AdminViewModel(auth, FakeFeatureFlagRepository(), registry, FakeAppInfo(), analytics, dashboard)

    private fun signedInViewModel(): AdminViewModel {
        val vm = viewModel()
        vm.onEmailChange("staff@shop.in")
        vm.onPasswordChange("secret")
        vm.signIn()
        return vm
    }

    @Test
    fun `the sign-in button waits for an email and a password`() {
        val vm = viewModel()
        assertFalse(vm.form.value.canSubmit)
        vm.onEmailChange("staff@shop.in")
        assertFalse(vm.form.value.canSubmit)
        vm.onPasswordChange("secret")
        assertTrue(vm.form.value.canSubmit)
    }

    @Test
    fun `a staff member sees only the tools their role allows`() = runTest {
        val vm = viewModel()
        vm.state.launchIn(backgroundScope)
        vm.onEmailChange("Staff@Shop.in ")
        vm.onPasswordChange("secret")

        vm.signIn()

        val state = vm.state.first { it is AdminUiState.SignedIn } as AdminUiState.SignedIn
        assertEquals(listOf("admin/enquiries"), state.tools.map { it.route })
        assertEquals("", vm.form.value.password)
        assertEquals(listOf("admin_signed_in"), analytics.events.map { it.name })
    }

    @Test
    fun `a failed sign-in shows why and clears the password`() {
        val vm = viewModel()
        vm.onEmailChange("staff@shop.in")
        vm.onPasswordChange("wrong")

        vm.signIn()

        assertEquals(SignInError.WRONG_DETAILS, vm.form.value.error)
        assertEquals("", vm.form.value.password)
        assertFalse(vm.form.value.submitting)

        vm.onPasswordChange("x")
        assertEquals(null, vm.form.value.error)
    }

    @Test
    fun `signing out returns to the sign-in form`() = runTest {
        val vm = viewModel()
        vm.state.launchIn(backgroundScope)
        vm.onEmailChange("staff@shop.in")
        vm.onPasswordChange("secret")
        vm.signIn()

        vm.signOut()

        assertEquals(AdminUiState.SignedOut, vm.state.first { it !is AdminUiState.SignedIn && it !is AdminUiState.Restoring })
    }

    @Test
    fun `only the demo login can reset the demo data`() {
        val vm = signedInViewModel()
        vm.askResetDemo()
        vm.resetDemo()
        assertEquals(0, dashboard.resets)

        vm.signOut()
        vm.onEmailChange("u.demo@login.satisebika.invalid")
        vm.onPasswordChange("secret")
        vm.signIn()
        vm.askResetDemo()
        assertEquals(DemoReset.CONFIRMING, vm.demoReset.value)
        vm.resetDemo()

        assertEquals(1, dashboard.resets)
        assertEquals(DemoReset.DONE, vm.demoReset.value)
    }

    @Test
    fun `the dashboard loads after sign-in for a role that may see it`() {
        val vm = signedInViewModel()
        assertEquals(DashboardUi.Loaded(FakeAdminDashboardRepository.SAMPLE_DASHBOARD), vm.dashboard.value)
    }

    @Test
    fun `a failed refresh keeps the numbers already shown`() {
        val vm = signedInViewModel()
        dashboard.result = AdminResult.Failed(AdminError.OFFLINE)

        vm.refreshDashboard()

        assertEquals(DashboardUi.Loaded(FakeAdminDashboardRepository.SAMPLE_DASHBOARD), vm.dashboard.value)
    }

    @Test
    fun `the dashboard shows the error when nothing has loaded yet`() {
        dashboard.result = AdminResult.Failed(AdminError.SERVER)
        val vm = signedInViewModel()
        assertEquals(DashboardUi.Failed(AdminError.SERVER), vm.dashboard.value)
    }

    @Test
    fun `signing out hides the dashboard`() {
        val vm = signedInViewModel()
        vm.signOut()
        assertEquals(DashboardUi.Hidden, vm.dashboard.value)
    }
    @Test
    fun `a new login needs a mobile or username, a code and two matching passwords`() {
        val vm = viewModel()
        vm.openCreateLogin()
        vm.onCreateEmail("9876543210")
        vm.onCreateCode("12a3 456")
        assertEquals("123456", vm.createForm.value!!.code)
        vm.onCreatePassword("short")
        vm.onCreateRepeat("short")
        assertTrue(vm.createForm.value!!.tooShort)
        assertFalse(vm.createForm.value!!.canSubmit)

        vm.onCreatePassword("longenough")
        vm.onCreateRepeat("longenougX")
        assertTrue(vm.createForm.value!!.mismatch)
        assertFalse(vm.createForm.value!!.canSubmit)

        vm.onCreateRepeat("longenough")
        assertTrue(vm.createForm.value!!.canSubmit)

        vm.onCreateEmail("new@shop.in")
        assertFalse(vm.createForm.value!!.canSubmit)
    }

    @Test
    fun `making a login clears the passwords and fills the sign-in field`() {
        val vm = viewModel()
        vm.openCreateLogin()
        vm.onCreateEmail(" 98765 43210")
        vm.onCreateCode("123456")
        vm.onCreatePassword("longenough")
        vm.onCreateRepeat("longenough")

        vm.createLogin()

        val form = vm.createForm.value!!
        assertEquals(CreateLoginResult.READY, form.result)
        assertTrue(form.done)
        assertEquals("", form.password)
        assertEquals("", form.repeat)
        assertEquals(listOf(" 98765 43210"), auth.created)
        assertEquals(listOf("123456"), auth.createdCodes)

        vm.closeCreateLogin()
        assertNull(vm.createForm.value)
        assertEquals("98765 43210", vm.form.value.email)
    }

    @Test
    fun `a wrong code keeps the form open and says so`() {
        auth.nextCreateLogin = CreateLoginResult.WRONG_CODE
        val vm = viewModel()
        vm.openCreateLogin()
        vm.onCreateEmail("ramesh")
        vm.onCreateCode("123456")
        vm.onCreatePassword("longenough")
        vm.onCreateRepeat("longenough")

        vm.createLogin()

        assertEquals(CreateLoginResult.WRONG_CODE, vm.createForm.value!!.result)
        assertFalse(vm.createForm.value!!.done)
        vm.closeCreateLogin()
        assertEquals("", vm.form.value.email)
    }
}
