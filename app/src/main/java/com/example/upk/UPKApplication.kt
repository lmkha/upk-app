package com.example.upk

import android.app.Application
import androidx.lifecycle.ProcessLifecycleOwner
import com.example.upk.appicon.AppIconSyncCoordinator
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class UPKApplication : Application() {

    @Inject
    lateinit var appIconSyncCoordinator: AppIconSyncCoordinator

    override fun onCreate() {
        super.onCreate()
        ProcessLifecycleOwner.get().lifecycle.addObserver(appIconSyncCoordinator)
    }
}