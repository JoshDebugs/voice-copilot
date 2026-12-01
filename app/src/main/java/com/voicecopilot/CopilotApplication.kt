package com.voicecopilot

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Application entry point. [HiltAndroidApp] generates the DI container that the
 * rest of the app (Activity, Service, ViewModels) is injected from.
 */
@HiltAndroidApp
class CopilotApplication : Application()
