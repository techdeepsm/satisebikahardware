package com.satisebika.hardware.core.auth

import com.satisebika.hardware.core.domain.AdminAuthRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class AuthModule {
    @Binds abstract fun adminAuth(impl: SupabaseAdminAuthRepository): AdminAuthRepository

    @Binds abstract fun authApi(impl: SupabaseAuthApi): AuthApi

    @Binds abstract fun tokenStore(impl: KeystoreTokenStore): TokenStore
}
