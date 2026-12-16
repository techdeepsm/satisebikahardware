package com.satisebika.hardware

import com.satisebika.hardware.core.domain.AppInfo
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    fun appInfo(): AppInfo = object : AppInfo {
        override val versionCode: Int = BuildConfig.VERSION_CODE
        override val versionName: String = BuildConfig.VERSION_NAME
        override val isDebug: Boolean = BuildConfig.DEBUG
    }
}
