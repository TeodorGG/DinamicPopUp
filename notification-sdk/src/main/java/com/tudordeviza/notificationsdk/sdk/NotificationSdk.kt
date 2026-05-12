package com.tudordeviza.notificationsdk.sdk

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.util.Log
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.tudordeviza.notificationsdk.data.remote.NotificationApiService
import com.tudordeviza.notificationsdk.data.repository.NotificationRepositoryImpl
import com.tudordeviza.notificationsdk.domain.usecase.AcknowledgeNotificationUseCase
import com.tudordeviza.notificationsdk.domain.usecase.ObserveNotificationsUseCase
import com.tudordeviza.notificationsdk.presentation.NotificationViewModel
import com.tudordeviza.notificationsdk.presentation.NotificationViewModelFactory
import com.tudordeviza.notificationsdk.presentation.mvi.NotificationEffect
import com.tudordeviza.notificationsdk.presentation.mvi.NotificationIntent
import com.tudordeviza.notificationsdk.presentation.ui.NotificationDialogFragment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object NotificationSdk {

    private const val TAG = "NotifSDK"

    private val sdkScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val vmStore = ViewModelStore()

    internal lateinit var viewModel: NotificationViewModel
        private set

    private lateinit var repositoryImpl: NotificationRepositoryImpl
    private lateinit var config: NotificationSdkConfig

    @Volatile private var currentActivity: FragmentActivity? = null

    fun init(application: Application, config: NotificationSdkConfig) {
        this.config = config
        Log.d(TAG, "init: baseUrl=${config.baseUrl}, wsUrl=${config.wsUrl}")

        val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
        val client = OkHttpClient.Builder().addInterceptor(logging).build()

        val api = Retrofit.Builder()
            .baseUrl(config.baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(NotificationApiService::class.java)

        repositoryImpl = NotificationRepositoryImpl(api, client, config.wsUrl)

        val factory = NotificationViewModelFactory(
            ObserveNotificationsUseCase(repositoryImpl),
            AcknowledgeNotificationUseCase(repositoryImpl)
        )
        viewModel = ViewModelProvider(vmStore, factory)[NotificationViewModel::class.java]

        application.registerActivityLifecycleCallbacks(activityCallbacks)
        observeState()
        observeEffects()
    }

    fun start() {
        Log.d(TAG, "start")
        viewModel.processIntent(NotificationIntent.Connect)
    }

    fun stop() {
        viewModel.processIntent(NotificationIntent.Disconnect)
        repositoryImpl.disconnect()
    }

    fun release() {
        stop()
        vmStore.clear()
    }

    private fun maybeShowDialog() {
        val activity = currentActivity
        if (activity == null) { Log.w(TAG, "maybeShowDialog: no activity"); return }
        if (viewModel.state.value.activeNotification == null) { Log.d(TAG, "maybeShowDialog: no notification"); return }
        val fm = activity.supportFragmentManager
        if (fm.isStateSaved) { Log.w(TAG, "maybeShowDialog: state saved"); return }
        if (fm.findFragmentByTag(NotificationDialogFragment.TAG) != null) { Log.d(TAG, "maybeShowDialog: already shown"); return }
        Log.d(TAG, "maybeShowDialog: showing")
        NotificationDialogFragment().show(fm, NotificationDialogFragment.TAG)
    }

    private fun observeState() {
        sdkScope.launch {
            viewModel.state.collect { state ->
                Log.d(TAG, "state: loading=${state.isLoading}, notification=${state.activeNotification?.id}, error=${state.error}")
                if (state.activeNotification != null) maybeShowDialog()
            }
        }
    }

    private fun observeEffects() {
        sdkScope.launch {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is NotificationEffect.OpenDeepLink -> {
                        Log.d(TAG, "deeplink: ${effect.url}")
                        config.onDeepLink(effect.url)
                    }
                }
            }
        }
    }

    private val activityCallbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityResumed(activity: Activity) {
            val fa = activity as? FragmentActivity
            currentActivity = fa
            Log.d(TAG, "onActivityResumed: ${activity.localClassName}, isFragmentActivity=${fa != null}")
            if (::viewModel.isInitialized) maybeShowDialog()
        }

        override fun onActivityPaused(activity: Activity) {
            if (currentActivity == activity) currentActivity = null
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }
}
