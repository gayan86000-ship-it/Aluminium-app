package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.AppNavigation
import com.example.ui.screens.PinLockScreen
import com.example.ui.theme.AlawalaTheme
import com.example.ui.viewmodel.DocumentsViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.PeopleFinanceViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as AlawalaApp).container

        setContent {
            val mainViewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(container))
            val documentsViewModel: DocumentsViewModel = viewModel(factory = DocumentsViewModel.Factory(container))
            val peopleFinanceViewModel: PeopleFinanceViewModel = viewModel(factory = PeopleFinanceViewModel.Factory(container))

            val preferences by mainViewModel.preferences.collectAsStateWithLifecycle()
            val profile by mainViewModel.businessProfile.collectAsStateWithLifecycle()
            val isUnlocked by mainViewModel.isUnlocked.collectAsStateWithLifecycle()
            val pinError by mainViewModel.pinError.collectAsStateWithLifecycle()

            AlawalaTheme(themeMode = preferences.themeMode) {
                if (preferences.pinEnabled && !isUnlocked) {
                    PinLockScreen(
                        profile = profile,
                        errorMessage = pinError,
                        onUnlock = mainViewModel::unlockWithPin,
                        onClearError = mainViewModel::clearPinError
                    )
                } else {
                    AppNavigation(
                        mainViewModel = mainViewModel,
                        documentsViewModel = documentsViewModel,
                        peopleFinanceViewModel = peopleFinanceViewModel
                    )
                }
            }
        }
    }
}
