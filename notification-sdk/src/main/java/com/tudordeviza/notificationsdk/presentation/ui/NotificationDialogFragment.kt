package com.tudordeviza.notificationsdk.presentation.ui

import android.app.Dialog
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.DialogFragment
import com.tudordeviza.notificationsdk.R
import com.tudordeviza.notificationsdk.presentation.mvi.NotificationIntent
import com.tudordeviza.notificationsdk.sdk.NotificationSdk

internal class NotificationDialogFragment : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return Dialog(requireContext()).apply {
            setCanceledOnTouchOutside(false)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val state by NotificationSdk.viewModel.state.collectAsState()
            val notification = state.activeNotification

            LaunchedEffect(notification) {
                if (notification == null) dismissAllowingStateLoss()
            }

            MaterialTheme {
                if (notification != null) {
                    NotificationDialogContent(
                        notification = notification,
                        onConfirm = {
                            NotificationSdk.viewModel.processIntent(
                                NotificationIntent.Confirm(notification.id, notification.cta.deeplink)
                            )
                        },
                        onDismiss = {
                            NotificationSdk.viewModel.processIntent(
                                NotificationIntent.Dismiss(notification.id)
                            )
                        }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.TOP)
            setBackgroundDrawableResource(android.R.color.transparent)
            attributes = attributes.also {
                it.windowAnimations = R.style.NotifSDKSlideTop
            }
        }
    }

    companion object {
        const val TAG = "NotificationDialogFragment"
    }
}
