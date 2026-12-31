package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun CloudAccountGateScreen(
    language: String,
    busy: Boolean,
    message: String?,
    onLanguageChange: (String) -> Unit,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String) -> Unit,
    onRequestPasswordRecovery: (String) -> Unit,
    onConfirmPasswordRecovery: (String, String, String) -> Unit,
    onContinueOffline: () -> Unit
) {
    var registering by remember { mutableStateOf(true) }
    var recovering by remember { mutableStateOf(false) }
    var recoveryCode by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    fun label(en: String, si: String, ta: String): String = when (language) {
        "si" -> si
        "ta" -> ta
        else -> en
    }

    val validUsername = username.trim().matches(Regex("[A-Za-z0-9_.-]{4,32}"))
    val validPassword = password.length >= 12
    val canSubmit = !busy && validUsername && if (recovering) {
        validPassword && recoveryCode.length == 6
    } else {
        password.isNotEmpty() && (!registering || (validPassword && password == confirmPassword))
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("en" to "English", "si" to "සිංහල", "ta" to "தமிழ்").forEach { (code, title) ->
                    FilterChip(
                        selected = language == code,
                        onClick = { onLanguageChange(code) },
                        label = { Text(title) },
                        enabled = !busy
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("BizFlow", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("ERP", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                label("One workspace for your business", "ඔබේ ව්‍යාපාරයට එකම කළමනාකරණ පද්ධතියක්", "உங்கள் வணிகத்திற்கான ஒரே நிர்வாகத் தளம்"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        when {
                            recovering -> label("Reset password", "මුරපදය නැවත සකසන්න", "கடவுச்சொல்லை மீட்டமைக்கவும்")
                            registering -> label("Create your account", "ගිණුමක් සාදන්න", "கணக்கை உருவாக்கவும்")
                            else -> label("Welcome back", "නැවතත් සාදරයෙන් පිළිගනිමු", "மீண்டும் வரவேற்கிறோம்")
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        when {
                            recovering -> label("Enter your username, the code sent to your verified email, and a new password.", "පරිශීලක නාමය, තහවුරු කළ විද්‍යුත් තැපෑලට ලැබුණු කේතය සහ නව මුරපදය ඇතුළත් කරන්න.", "பயனர் பெயர், சரிபார்க்கப்பட்ட மின்னஞ்சலுக்கு வந்த குறியீடு மற்றும் புதிய கடவுச்சொல்லை உள்ளிடவும்.")
                            registering -> label("Choose a username and a strong password.", "පරිශීලක නාමයක් සහ ශක්තිමත් මුරපදයක් තෝරන්න.", "பயனர் பெயர் மற்றும் வலுவான கடவுச்சொல்லைத் தேர்ந்தெடுக்கவும்.")
                            else -> label("Sign in to sync and protect your BizFlow workspace.", "දත්ත සමමුහුර්ත කිරීමට සහ ආරක්ෂා කිරීමට පිවිසෙන්න.", "தரவை ஒத்திசைத்து பாதுகாக்க உள்நுழையவும்.")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it.take(32) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(label("Username", "පරිශීලක නාමය", "பயனர் பெயர்")) },
                        supportingText = { Text(label("4–32 letters, numbers, dot, dash or underscore", "අකුරු/ඉලක්කම් 4–32ක්", "4–32 எழுத்துகள் அல்லது எண்கள்")) }
                    )
                    if (recovering) {
                        OutlinedTextField(
                            value = recoveryCode,
                            onValueChange = { recoveryCode = it.filter(Char::isDigit).take(6) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(label("6-digit recovery code", "අංක 6ක ප්‍රතිසාධන කේතය", "6 இலக்க மீட்பு குறியீடு")) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it.take(128) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(if (recovering) label("New password", "නව මුරපදය", "புதிய கடவுச்சொல்") else label("Password", "මුරපදය", "கடவுச்சொல்")) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        supportingText = { Text(label("At least 12 characters", "අවම වශයෙන් අක්ෂර 12ක්", "குறைந்தது 12 எழுத்துகள்")) }
                    )
                    if (registering) {
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it.take(128) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(label("Confirm password", "මුරපදය නැවත ඇතුළත් කරන්න", "கடவுச்சொல்லை உறுதிப்படுத்தவும்")) },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            isError = confirmPassword.isNotEmpty() && confirmPassword != password
                        )
                    }
                    if (!message.isNullOrBlank()) {
                        Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            when {
                                recovering -> onConfirmPasswordRecovery(username.trim(), recoveryCode, password)
                                registering -> onRegister(username.trim(), password)
                                else -> onLogin(username.trim(), password)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = canSubmit
                    ) {
                        if (busy) {
                            CircularProgressIndicator(modifier = Modifier.width(18.dp).height(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            when {
                                recovering -> label("Reset password", "මුරපදය නැවත සකසන්න", "கடவுச்சொல்லை மீட்டமைக்கவும்")
                                registering -> label("Create account", "ගිණුම සාදන්න", "கணக்கை உருவாக்கவும்")
                                else -> label("Log in", "පිවිසෙන්න", "உள்நுழையவும்")
                            }
                        )
                    }
                    if (recovering) {
                        TextButton(
                            onClick = { recovering = false; registering = false; recoveryCode = ""; password = "" },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(label("Back to login", "පිවිසුමට ආපසු", "உள்நுழைவுக்குத் திரும்பு")) }
                        OutlinedButton(
                            onClick = { onRequestPasswordRecovery(username.trim()) },
                            enabled = !busy && validUsername,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(label("Send a new recovery code", "නව ප්‍රතිසාධන කේතයක් යවන්න", "புதிய மீட்பு குறியீட்டை அனுப்பவும்")) }
                    } else {
                        if (!registering) {
                            TextButton(
                                onClick = { recovering = true; recoveryCode = ""; password = "" },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(label("Forgot password?", "මුරපදය අමතකද?", "கடவுச்சொல்லை மறந்துவிட்டீர்களா?")) }
                        }
                        OutlinedButton(
                            onClick = { registering = !registering },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !busy
                        ) {
                            Text(
                                if (registering) label("I already have an account", "මට දැනටමත් ගිණුමක් ඇත", "எனக்கு ஏற்கனவே கணக்கு உள்ளது")
                                else label("New here? Sign up", "අලුත් පරිශීලකයෙක්ද? ලියාපදිංචி செய்யவும்", "புதியவரா? பதிவு செய்யவும்")
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            OutlinedButton(
                onClick = onContinueOffline,
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy
            ) {
                Text(label("Continue without a cloud account", "Cloud ගිණුමක් නොමැතිව ඉදිරියට යන්න", "Cloud கணக்கு இல்லாமல் தொடரவும்"))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                label(
                    "You can create an account above to sign in automatically, or continue without a cloud account. Local data stays on this device; cloud backup and QR verification need an account.",
                    "ඉහතදී අලුත් ගිණුමක් සාදා ස්වයංක්‍රීයව පිවිසිය හැකියි, නැතිනම් Cloud ගිණුමක් නොමැතිව ඉදිරියට යා හැකියි. දත්ත මෙම දුරකථනයේ පවතී; Cloud backup සහ QR තහවුරු කිරීමට ගිණුමක් අවශ්‍යයි.",
                    "மேலே புதிய கணக்கை உருவாக்கி தானாக உள்நுழையலாம் அல்லது Cloud கணக்கு இல்லாமல் தொடரலாம். உள்ளூர் தரவு இந்த சாதனத்தில் இருக்கும்; Cloud backup மற்றும் QR சரிபார்ப்புக்கு கணக்கு தேவை."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
