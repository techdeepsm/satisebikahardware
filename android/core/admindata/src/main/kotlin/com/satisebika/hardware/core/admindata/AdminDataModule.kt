package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.domain.AdminDashboardRepository
import com.satisebika.hardware.core.domain.AdminEnquiryRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class AdminDataModule {
    @Binds abstract fun enquiries(impl: SupabaseAdminEnquiryRepository): AdminEnquiryRepository

    @Binds abstract fun dashboard(impl: SupabaseAdminDashboardRepository): AdminDashboardRepository
}
