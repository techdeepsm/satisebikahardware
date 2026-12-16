package com.satisebika.hardware.core.common

import javax.inject.Qualifier

enum class AppDispatchers { Default, IO }

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class Dispatcher(val dispatcher: AppDispatchers)

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class ApplicationScope
