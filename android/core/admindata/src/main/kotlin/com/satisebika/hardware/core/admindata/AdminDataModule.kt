package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.domain.AdminActivityRepository
import com.satisebika.hardware.core.domain.AdminCatalogueRepository
import com.satisebika.hardware.core.domain.AdminContentRepository
import com.satisebika.hardware.core.domain.AdminFeaturesRepository
import com.satisebika.hardware.core.domain.AdminInventoryRepository
import com.satisebika.hardware.core.domain.AdminCashRepository
import com.satisebika.hardware.core.domain.AdminSalesRepository
import com.satisebika.hardware.core.domain.AdminSettingsRepository
import com.satisebika.hardware.core.domain.AdminStaffRepository
import com.satisebika.hardware.core.domain.AdminDashboardRepository
import com.satisebika.hardware.core.domain.AdminEnquiryRepository
import com.satisebika.hardware.core.domain.AdminMediaRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class AdminDataModule {
    @Binds abstract fun enquiries(impl: SupabaseAdminEnquiryRepository): AdminEnquiryRepository

    @Binds abstract fun dashboard(impl: SupabaseAdminDashboardRepository): AdminDashboardRepository

    @Binds abstract fun catalogue(impl: SupabaseAdminCatalogueRepository): AdminCatalogueRepository

    @Binds abstract fun media(impl: AndroidAdminMediaRepository): AdminMediaRepository

    @Binds abstract fun content(impl: SupabaseAdminContentRepository): AdminContentRepository

    @Binds abstract fun settings(impl: SupabaseAdminSettingsRepository): AdminSettingsRepository

    @Binds abstract fun features(impl: SupabaseAdminFeaturesRepository): AdminFeaturesRepository

    @Binds abstract fun staff(impl: SupabaseAdminStaffRepository): AdminStaffRepository

    @Binds abstract fun activity(impl: SupabaseAdminActivityRepository): AdminActivityRepository

    @Binds abstract fun inventory(impl: SupabaseAdminInventoryRepository): AdminInventoryRepository
    @Binds abstract fun sales(impl: SupabaseAdminSalesRepository): AdminSalesRepository

    @Binds abstract fun cash(impl: SupabaseAdminCashRepository): AdminCashRepository
}
