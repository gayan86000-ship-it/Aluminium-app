package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun CloudAccountGateScreen(
    language: String,
    busy: Boolean,
    message: String?,
    onLanguageChange: (String) -> Unit,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String) -> Unit,
    onRequestPasswordRecovery: (String) -> Unit,
    onConfirmPasswordRecovery: (String, String, String) -> Unit
) {
    var registering by remember { mutableStateOf(false) }
    var recovering by remember { mutableStateOf(false) }
    var recoveryCode by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    fun label(en: String, si: String, ta: String): String = when (language) {
        "si" -> si
        "ta" -> ta
        else -> en
    }

    val validUsername = username.trim().matches(Regex("[A-Za-z0-9_.-]{4,32}"))
    val validEmail = username.trim().matches(Regex("^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$")) && username.length <= 254
    val validLoginIdentifier = validUsername || validEmail
    val validPassword = password.length >= 12
    val canSubmit = !busy && (if (registering || recovering) validUsername else validLoginIdentifier) && if (recovering) {
        validPassword && recoveryCode.length == 6
    } else {
        password.isNotEmpty() && (!registering || (validPassword && password == confirmPassword))
    }
    val navy = Color(0xFF102A43)
    val brandBlue = Color(0xFF087FC2)

    Scaffold(containerColor = Color(0xFF0A4F9C)) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A4F9C))
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("en" to "English", "si" to "සිංහල", "ta" to "தமிழ்").forEach { (code, title) ->
                    FilterChip(
                        selected = language == code,
                        onClick = { onLanguageChange(code) },
                        label = { Text(title, style = MaterialTheme.typography.labelSmall) },
                        enabled = !busy,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.bizflow_logo),
                    contentDescription = "BizFlow ERP logo",
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(18.dp)),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        "BizFlow",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        "ERP  •  BUSINESS MANAGEMENT",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB9DDFB)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                label(
                    "One workspace for your business",
                    "ඔබේ ව්‍යාපාරයට එකම කළමනාකරණ පද්ධතියක්",
                    "உங்கள் வணிகத்திற்கான ஒரே நிர்வாகத் தளம்"
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.90f)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                label(
                    "Complete business solution for Sales, Inventory, Finance and Reporting",
                    "විකුණුම්, තොග, මූල්‍ය සහ වාර්තාකරණය සඳහා සම්පූර්ණ ව්‍යාපාරික විසඳුමක්",
                    "விற்பனை, சரக்கு, நிதி மற்றும் அறிக்கையிடலுக்கான முழுமையான வணிகத் தீர்வு"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.82f)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                label(
                    "Multi-business • Inventory • Finance • Reports & Backups",
                    "ව්‍යාපාර කිහිපයක් • තොග • මූල්‍ය • වාර්තා සහ Backup",
                    "பல வணிகங்கள் • சரக்கு • நிதி • அறிக்கைகள் மற்றும் காப்புப்பிரதி"
                ),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.92f)
            )
            Spacer(Modifier.height(22.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f), RoundedCornerShape(26.dp)),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        when {
                            recovering -> label("Reset password", "මුරපදය නැවත සකසන්න", "கடவுச்சொல்லை மீட்டமைக்கவும்")
                            registering -> label("Create your account", "ඔබේ ගිණුම සාදන්න", "உங்கள் கணக்கை உருவாக்கவும்")
                            else -> label("Welcome back", "නැවතත් සාදරයෙන් පිළිගනිමු", "மீண்டும் வரவேற்கிறோம்")
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = navy
                    )
                    Text(
                        when {
                            recovering -> label("Enter your username, the code sent to your verified email, and a new password.", "පරිශීලක නාමය, තහවුරු කළ විද්‍යුත් තැපෑලට ලැබුණු කේතය සහ නව මුරපදය ඇතුළත් කරන්න.", "பயனர் பெயர், சரிபார்க்கப்பட்ட மின்னஞ்சலுக்கு வந்த குறியீடு மற்றும் புதிய கடவுச்சொல்லை உள்ளிடவும்.")
                            registering -> label("Get started with a secure BizFlow workspace.", "ආරක්ෂිත BizFlow ගිණුමක් සාදා ආරම්භ කරන්න.", "பாதுகாப்பான BizFlow கணக்கை உருவாக்கித் தொடங்குங்கள்.")
                            else -> label("Sign in to sync and protect your BizFlow workspace.", "දත්ත සමමුහුර්ත කිරීමට සහ ආරක්ෂා කිරීමට පිවිසෙන්න.", "தரவை ஒத்திசைத்து பாதுகாக்க உள்நுழையவும்.")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it.take(254) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        label = { Text(if (!registering && !recovering) label("Username or email", "පරිශීලක නාමය හෝ විද්‍යුත් තැපෑල", "பயனர் பெயர் அல்லது மின்னஞ்சல்") else label("Username", "පරිශීලක නාමය", "பயனர் பெயர்")) },
                        supportingText = {
                            Text(if (!registering && !recovering)
                                label("Use your username or verified email address", "ඔබගේ පරිශීලක නාමය හෝ තහවුරු කළ ඊමේල් ලිපිනය භාවිතා කරන්න", "பயனர் பெயர் அல்லது சரிபார்க்கப்பட்ட மின்னஞ்சலைப் பயன்படுத்தவும்")
                            else label("4–32 letters, numbers, dot, dash or underscore", "අකුරු/ඉලක්කම් 4–32ක්", "4–32 எழுத்துகள் அல்லது எண்கள்"))
                        }
                    )
                    if (recovering) {
                        OutlinedTextField(
                            value = recoveryCode,
                            onValueChange = { recoveryCode = it.filter(Char::isDigit).take(6) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            label = { Text(label("6-digit recovery code", "අංක 6ක ප්‍රතිසාධන කේතය", "6 இலக்க மீட்பு குறியீடு")) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it.take(128) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        label = { Text(if (recovering) label("New password", "නව මුරපදය", "புதிய கடவுச்சொல்") else label("Password", "මුරපදය", "கடவுச்சொல்")) },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (passwordVisible) label("Hide password", "මුරපදය සඟවන්න", "கடவுச்சொல்லை மறை") else label("Show password", "මුරපදය පෙන්වන්න", "கடவுச்சொல்லைக் காட்டு")
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        supportingText = { Text(label("At least 12 characters for new accounts or password reset", "නව ගිණුමක් හෝ මුරපදය නැවත සැකසීමට අවම අක්ෂර 12ක්", "புதிய கணக்கு அல்லது கடவுச்சொல் மீட்டமைப்புக்கு குறைந்தது 12 எழுத்துகள்")) }
                    )
                    if (registering) {
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it.take(128) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            label = { Text(label("Confirm password", "මුරපදය තහවුරු කරන්න", "கடவுச்சொல்லை உறுதிப்படுத்தவும்")) },
                            visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                    Icon(
                                        imageVector = if (confirmPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (confirmPasswordVisible) label("Hide password", "මුරපදය සඟවන්න", "கடவுச்சொல்லை மறை") else label("Show password", "මුරපදය පෙන්වන්න", "கடவுச்சொல்லைக் காட்டு")
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            isError = confirmPassword.isNotEmpty() && confirmPassword != password,
                            supportingText = if (confirmPassword.isNotEmpty() && confirmPassword != password) {
                                { Text(label("Passwords do not match", "මුරපද ගැළපෙන්නේ නැහැ", "கடவுச்சொற்கள் பொருந்தவில்லை")) }
                            } else null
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = brandBlue),
                        enabled = canSubmit
                    ) {
                        if (busy) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            when {
                                recovering -> label("Reset password", "මුරපදය නැවත සකසන්න", "கடவுச்சொல்லை மீட்டமைக்கவும்")
                                registering -> label("Create account", "ගිණුම සාදන්න", "கணக்கை உருவாக்கவும்")
                                else -> label("Log in", "පිවිසෙන්න", "உள்நுழையவும்")
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (recovering) {
                        TextButton(
                            onClick = { recovering = false; registering = false; recoveryCode = ""; password = ""; passwordVisible = false },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(label("Back to login", "පිවිසුමට ආපසු", "உள்நுழைவுக்குத் திரும்பு")) }
                        OutlinedButton(
                            onClick = { onRequestPasswordRecovery(username.trim()) },
                            enabled = !busy && validUsername,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) { Text(label("Send a new recovery code", "නව ප්‍රතිසාධන කේතයක් යවන්න", "புதிய மீட்பு குறியீட்டை அனுப்பவும்")) }
                    } else {
                        if (!registering) {
                            TextButton(
                                onClick = { recovering = true; recoveryCode = ""; password = ""; passwordVisible = false },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(label("Forgot password?", "මුරපදය අමතකද?", "கடவுச்சொல்லை மறந்துவிட்டீர்களா?")) }
                        }
                        OutlinedButton(
                            onClick = {
                                registering = !registering
                                password = ""
                                confirmPassword = ""
                                passwordVisible = false
                                confirmPasswordVisible = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            enabled = !busy,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                if (registering) label("I already have an account", "මට දැනටමත් ගිණුමක් ඇත", "எனக்கு ஏற்கனவே கணக்கு உள்ளது")
                                else label("New here? Sign up", "අලුත් පරිශීලකයෙක්ද? ලියාපදිංචි වන්න", "புதியவரா? பதிவு செய்யவும்")
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                label(
                    "Powerful Features for Your Business",
                    "ඔබේ ව්‍යාපාරයට බලවත් විශේෂාංග",
                    "உங்கள் வணிகத்திற்கான சக்திவாய்ந்த அம்சங்கள்"
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
            )
            val featureItems = listOf(
                Triple(
                    label("Smart Inventory Management", "ස්මාර්ට් තොග කළමනාකරණය", "சிறந்த சரக்கு மேலாண்மை"),
                    label("Track products, stock levels and movements.", "භාණ්ඩ, තොග මට්ටම් සහ චලනයන් නිරීක්ෂණය කරන්න.", "பொருட்கள், சரக்கு நிலைகள் மற்றும் நகர்வுகளைக் கண்காணிக்கவும்."),
                    Icons.Default.Assessment
                ),
                Triple(
                    label("Sales & Documents", "විකුණුම් සහ ලේඛන", "விற்பனை மற்றும் ஆவணங்கள்"),
                    label("Create invoices and quotations with clear records.", "පැහැදිලි වාර්තා සමඟ ඉන්වොයිසි සහ මිල ගණන් සාදන්න.", "தெளிவான பதிவுகளுடன் விலைப்பட்டியல் மற்றும் மேற்கோள்களை உருவாக்கவும்."),
                    Icons.Default.Receipt
                ),
                Triple(
                    label("Finance & Cash Flow", "මූල්‍ය සහ මුදල් ප්‍රවාහය", "நிதி மற்றும் பணப்புழக்கம்"),
                    label("Monitor income, expenses and outstanding balances.", "ආදායම්, වියදම් සහ හිඟ ශේෂ නිරීක්ෂණය කරන්න.", "வருமானம், செலவுகள் மற்றும் நிலுவைகளை கண்காணிக்கவும்."),
                    Icons.Default.AccountBalanceWallet
                ),
                Triple(
                    label("Reports & Backups", "වාර්තා සහ Backup", "அறிக்கைகள் மற்றும் காப்புப்பிரதி"),
                    label("Review business performance and protect your records.", "ව්‍යාපාර කාර්යසාධනය සමාලෝචනය කර දත්ත ආරක්ෂා කරන්න.", "வணிக செயல்திறனை மதிப்பாய்வு செய்து பதிவுகளைப் பாதுகாக்கவும்."),
                    Icons.Default.Description
                )
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                featureItems.forEachIndexed { index, feature ->
                    val featureTint = listOf(
                        Color(0xFF1687D9),
                        Color(0xFF0D9488),
                        Color(0xFFD69E2E),
                        Color(0xFF6D5BD0)
                    )[index]
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            androidx.compose.material3.Surface(
                                color = featureTint.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = feature.third,
                                    contentDescription = null,
                                    tint = featureTint,
                                    modifier = Modifier.padding(13.dp).size(28.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(feature.first, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = navy)
                                Text(feature.second, style = MaterialTheme.typography.bodySmall, color = Color(0xFF64748B))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    label(
                        "Secure sign-in • Your account is required",
                        "ආරක්ෂිත පිවිසුම • ගිණුමක් අනිවාර්යයි",
                        "பாதுகாப்பான உள்நுழைவு • கணக்கு கட்டாயம்"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f)
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
