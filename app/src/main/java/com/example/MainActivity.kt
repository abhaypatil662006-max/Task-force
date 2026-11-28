package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.LivePinApp
import com.example.ui.LivePinViewModel

class MainActivity : ComponentActivity() {

    private val quickAddTriggerCounter = mutableIntStateOf(0)
    private val openMoneyTriggerCounter = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleLaunchIntent(intent)

        val app = application as LivePinApplication
        val factory = LivePinViewModel.Factory(
            repository = app.taskRepository,
            capsuleRegistry = app.capsuleRegistry
        )

        setContent {
            val livePinViewModel: LivePinViewModel = viewModel(factory = factory)
            LivePinApp(
                viewModel = livePinViewModel,
                openQuickAddTrigger = quickAddTriggerCounter.intValue,
                openMoneyTabTrigger = openMoneyTriggerCounter.intValue
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_QUICK_ADD_REMINDER, false) == true) {
            intent.removeExtra(EXTRA_OPEN_QUICK_ADD_REMINDER)
            quickAddTriggerCounter.intValue += 1
        }
        if (intent?.getBooleanExtra(EXTRA_OPEN_MONEY_TAB, false) == true) {
            intent.removeExtra(EXTRA_OPEN_MONEY_TAB)
            openMoneyTriggerCounter.intValue += 1
        }
    }

    companion object {
        const val EXTRA_OPEN_QUICK_ADD_REMINDER = "extra_open_quick_add_reminder"
        const val EXTRA_OPEN_MONEY_TAB = "extra_open_money_tab"
    }
}
