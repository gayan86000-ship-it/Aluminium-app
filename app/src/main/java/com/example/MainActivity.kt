package com.example

import android.os.Bundle
import android.os.Build
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.localization.LocalAppLanguage
import com.example.ui.navigation.AppNavigation
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.CloudAccountGateScreen
import com.example.ui.theme.AlawalaTheme
import com.example.ui.viewmodel.DocumentsViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.PeopleFinanceViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 2101)
        }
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
            val cloudConnected by mainViewModel.cloudConnected.collectAsStateWithLifecycle()
            val cloudSessionReady by mainViewModel.cloudSessionReady.collectAsStateWithLifecycle()
            val cloudBusy by mainViewModel.isCloudBusy.collectAsStateWithLifecycle()
            val statusMessage by mainViewModel.statusMessage.collectAsStateWithLifecycle()
            var continueOffline by remember { mutableStateOf(false) }

            AlawalaTheme(themeMode = preferences.themeMode) {
                CompositionLocalProvider(LocalAppLanguage provides preferences.appLanguage) {
                if (BuildConfig.BIZFLOW_EDITION && !cloudSessionReady) {
                    androidx.compose.foundation.layout.Box(
                        modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        androidx.compose.material3.CircularProgressIndicator()
                    }
                } else if (BuildConfig.BIZFLOW_EDITION && !cloudConnected && !continueOffline) {
                    CloudAccountGateScreen(
                        language = preferences.appLanguage,
                        busy = cloudBusy,
                        message = statusMessage,
                        onLanguageChange = mainViewModel::setAppLanguage,
                        onLogin = mainViewModel::loginCloudAccount,
                        onRegister = mainViewModel::registerStagingCloudAccount,
                        onRequestPasswordRecovery = mainViewModel::requestCloudPasswordRecovery,
                        onConfirmPasswordRecovery = mainViewModel::confirmCloudPasswordRecovery,
                        onContinueOffline = { continueOffline = true }
                    )
                } else if (preferences.pinEnabled && !isUnlocked) {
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
}
