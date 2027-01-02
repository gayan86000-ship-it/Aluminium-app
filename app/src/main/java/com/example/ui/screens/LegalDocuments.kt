package com.example.ui.screens

import com.example.BuildConfig
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private enum class LegalDocument { TERMS, PRIVACY }

@Composable
fun LegalDocumentsSection(language: String) {
    var selected by remember { mutableStateOf<LegalDocument?>(null) }
    val si = language == "si"
    val ta = language == "ta"
    val appName = if (BuildConfig.BIZFLOW_EDITION) "BizFlow ERP" else "Alawala Aluminium"
    val supportEmail = if (BuildConfig.BIZFLOW_EDITION) "gayan86000@gmail.com" else "gayan75000@gmail.com"
    val lastUpdated = "2027-01-02"
    val planTermsSi = if (BuildConfig.BIZFLOW_EDITION) {
        "දින 7ක Premium අත්හදා බැලීම අවසන් වූ පසු ගිණුම Free සැලසුමට මාරු වේ. Free සැලසුමට කැලැන්ඩර් වසරකට ඉන්වොයිස් 20ක් සහ මිල ගණන් 20ක් වෙන වෙනම, PDF වාර්තා සහ අතින් උපස්ථ ඇතුළත් වේ. Free සැලසුමට JPG වාර්තා හෝ WhatsApp බෙදාගැනීම ඇතුළත් නොවේ. Premium සැලසුමට බහු ව්‍යාපාර, JPG වාර්තා, WhatsApp බෙදාගැනීම සහ cloud backup ඇතුළත් වේ. අවසන් මිල: මාසික LKR 1,000; මාස 2 LKR 2,000; මාස 3 LKR 3,000; වාර්ෂික LKR 10,000. පළමු 100 පාරිභෝගිකයන් සඳහා LKR 499 ප්‍රවර්ධනයක් නොමැත."
    } else {
        "දින 7ක Premium අත්හදා බැලීම අවසන් වූ පසු ගිණුම Free සැලසුමට මාරු වේ. Free සැලසුමට වසරකට ඉන්වොයිස් 20ක් සහ මිල ගණන් 20ක් වෙන වෙනම, PDF වාර්තා සහ අතින් උපස්ථ ඇතුළත් වේ. Premium සැලසුමට බහු ව්‍යාපාර, JPG වාර්තා, WhatsApp බෙදාගැනීම සහ cloud backup වැනි අමතර පහසුකම් ඇතුළත් වේ. වර්තමාන ප්‍රකාශිත මිල මාසිකව LKR 999 (පළමු ලියාපදිංචි පාරිභෝගිකයන් 100 සඳහා LKR 499) සහ වාර්ෂිකව LKR 10,000 වේ. මිල සහ ලබාගත හැකි පහසුකම් වෙනස් විය හැක."
    }
    val planTermsTa = if (BuildConfig.BIZFLOW_EDITION) {
        "7 நாள் Premium சோதனை முடிந்ததும் கணக்கு Free திட்டத்திற்குத் திரும்பும். Free திட்டத்தில் ஒவ்வொரு காலண்டர் ஆண்டுக்கும் 20 விலைப்பட்டியல்கள் மற்றும் 20 மேற்கோள்கள் தனித்தனியாக, PDF அறிக்கைகள் மற்றும் கைமுறை காப்புப்பிரதி அடங்கும். Free திட்டத்தில் JPG அறிக்கை ஏற்றுமதி அல்லது WhatsApp பகிர்வு இல்லை. Premium-ல் பல வணிகங்கள், JPG அறிக்கைகள், WhatsApp பகிர்வு மற்றும் cloud backup அடங்கும். இறுதி விலைகள்: மாதம் LKR 1,000; 2 மாதங்கள் LKR 2,000; 3 மாதங்கள் LKR 3,000; ஆண்டு LKR 10,000. முதல் 100 வாடிக்கையாளர்களுக்கான LKR 499 சலுகை இல்லை."
    } else {
        "7 நாள் Premium சோதனை முடிந்ததும் கணக்கு Free திட்டத்திற்குத் திரும்பும். Free திட்டத்தில் ஆண்டுக்கு 20 விலைப்பட்டியல்கள், 20 மேற்கோள்கள் தனித்தனியாக, PDF அறிக்கைகள் மற்றும் கைமுறை காப்புப்பிரதி அடங்கும். Premium-ல் பல வணிகங்கள், JPG அறிக்கைகள், WhatsApp பகிர்வு மற்றும் cloud backup போன்ற கூடுதல் அம்சங்கள் உள்ளன. தற்போதைய விலை மாதம் LKR 999 (முதல் 100 பதிவுகளுக்கு LKR 499), ஆண்டு LKR 10,000. விலைகள் மாறலாம்."
    }
    val planTermsEn = if (BuildConfig.BIZFLOW_EDITION) {
        "After the 7-day Premium trial, the account returns to the Free plan. Free includes 20 invoices and 20 quotations per calendar year separately, PDF reports and manual backup. Free does not include JPG report export or WhatsApp sharing. Premium adds multi-business support, JPG reports, WhatsApp sharing and cloud backup. Final prices: LKR 1,000 monthly; LKR 2,000 for 2 months; LKR 3,000 for 3 months; LKR 10,000 annually. There is no LKR 499 first-100-customer promotion."
    } else {
        "After the 7-day Premium trial, the account returns to the Free plan. Free includes 20 invoices and 20 quotations per calendar year separately, PDF reports and manual backup. Premium adds multi-business support, JPG reports, WhatsApp sharing and cloud backup. Current stated prices are LKR 999 monthly (LKR 499 for the first 100 registered customers) and LKR 10,000 annually. Prices and features may change."
    }
    val paymentTermsSi = if (BuildConfig.BIZFLOW_EDITION) {
        "දින 7ක අත්හදා බැලීම අවසන් වූ විට ස්වයංක්‍රීය ගාස්තුවක් අය නොකෙරේ. Premium සක්‍රිය කිරීම යෙදුමේ පෙන්වන සහාය දක්වන ගෙවීම් ක්‍රමය සහ සේවාදායක තහවුරු කිරීම මත රඳා පවතී."
    } else {
        "දින 7ක අත්හදා බැලීම අවසන් වූ විට ස්වයංක්‍රීය ගාස්තුවක් අය නොකෙරේ. Premium සක්‍රිය කිරීම අදාළ ගෙවීම් ක්‍රමය සහ සේවාදායක තහවුරු කිරීම මත රඳා පවතී. Google Play හරහා බෙදාහරින අනුවාදයක ඩිජිටල් පහසුකම් සඳහා ගෙවීම් Google Play හි අදාළ ගෙවීම් නීතිවලට අනුකූල විය යුතුය."
    }
    val paymentTermsTa = if (BuildConfig.BIZFLOW_EDITION) {
        "7 நாள் சோதனை முடிவில் தானாக கட்டணம் வசூலிக்கப்படாது. Premium செயல்படுத்தல் செயலியில் காட்டப்படும் ஆதரவு கட்டண முறையையும் சேவையக உறுதிப்படுத்தலையும் சார்ந்தது."
    } else {
        "7 நாள் சோதனை முடிவில் தானாக கட்டணம் வசூலிக்கப்படாது. Premium செயல்படுத்தல் பொருந்தும் கட்டண முறையையும் சேவையக உறுதிப்படுத்தலையும் சார்ந்தது. Google Play பதிப்பில் டிஜிட்டல் அம்சங்களுக்கான கட்டணங்கள் Google Play விதிகளுக்கு இணங்க வேண்டும்."
    }
    val paymentTermsEn = if (BuildConfig.BIZFLOW_EDITION) {
        "No automatic charge is made when the 7-day trial ends. Premium activation depends on the supported payment method shown in the app and server verification."
    } else {
        "No automatic charge is made when the 7-day trial ends. Premium activation depends on the applicable payment method and server verification. In a Google Play-distributed version, payments for digital features must follow applicable Google Play billing rules."
    }

    val heading = when { si -> "නීතිමය තොරතුරු"; ta -> "சட்டத் தகவல்கள்"; else -> "Legal information" }
    val termsLabel = when { si -> "භාවිත නියමයන් සහ කොන්දේසි"; ta -> "பயன்பாட்டு விதிமுறைகள்"; else -> "Terms & Conditions" }
    val privacyLabel = when { si -> "පෞද්ගලිකත්ව ප්‍රතිපත්තිය"; ta -> "தனியுரிமைக் கொள்கை"; else -> "Privacy Policy" }
    val subtitle = when {
        si -> "$appName භාවිතයට පෙර ඔබගේ අයිතිවාසිකම්, වගකීම් සහ දත්ත භාවිතය කියවන්න."
        ta -> "$appName பயன்படுத்துவதற்கு முன் உங்கள் உரிமைகள், பொறுப்புகள் மற்றும் தரவு பயன்பாட்டைப் படிக்கவும்."
        else -> "Read how $appName may be used and how app data is handled."
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(heading, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = { selected = LegalDocument.TERMS }, modifier = Modifier.fillMaxWidth()) {
                Text(termsLabel)
            }
            OutlinedButton(onClick = { selected = LegalDocument.PRIVACY }, modifier = Modifier.fillMaxWidth()) {
                Text(privacyLabel)
            }
            Text(
                when {
                    si -> "අවසන් යාවත්කාලීන කිරීම: $lastUpdated • ප්‍රශ්න සඳහා: $supportEmail"
                    ta -> "கடைசியாகப் புதுப்பிக்கப்பட்டது: $lastUpdated • தொடர்புக்கு: $supportEmail"
                    else -> "Last updated: $lastUpdated • Contact: $supportEmail"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    selected?.let { document ->
        val title = if (document == LegalDocument.TERMS) termsLabel else privacyLabel
        val body = when (document) {
            LegalDocument.TERMS -> when {
                si -> """
                    $appName — භාවිත නියමයන් සහ කොන්දේසි
                    අවසන් යාවත්කාලීන කිරීම: $lastUpdated

                    1. සේවාව
                    $appName යනු ව්‍යාපාර ලේඛන සහ ව්‍යාපාර කළමනාකරණයට සහාය වන මෘදුකාංගයකි. යෙදුම භාවිතා කිරීමෙන් ඔබ මෙම නියමයන් කියවා අවබෝධ කරගත් බවට එකඟ වේ.

                    2. ගිණුම සහ ආරක්ෂාව
                    ඔබගේ ගිණුම් තොරතුරු, මුරපදය සහ PIN රහසිගතව තබාගැනීම ඔබගේ වගකීමකි. ඔබගේ ගිණුම හරහා සිදුවන ක්‍රියාකාරකම් සඳහා ඔබ වගකිව යුතුය. අනවසර ප්‍රවේශයක් සැක කළහොත් සහාය අමතන්න.

                    3. ලේඛන සහ දත්ත
                    ඉන්වොයිස්, මිල ගණන්, පාරිභෝගික, සැපයුම්කරු, සේවක, වැටුප් සහ මූල්‍ය තොරතුරු නිවැරදිව ඇතුළත් කිරීම සහ ඒවායේ නීත්‍යානුකූල භාවිතය ඔබගේ වගකීමකි. බදු හෝ ගිණුම්කරණ උපදෙස් වෙනුවට මෙම යෙදුම භාවිතා නොකරන්න. වැදගත් දත්ත සඳහා නිතිපතා උපස්ථ තබාගන්න.

                    4. නොමිලේ සහ Premium සැලසුම්
                    $planTermsSi

                    5. ගෙවීම් සහ අත්හදා බැලීම
                    $paymentTermsSi

                    6. සේවාවේ සීමා
                    ජාලය, උපාංගය, තෙවන පාර්ශ්ව සේවා හෝ නඩත්තු කටයුතු නිසා සේවාව තාවකාලිකව නොලැබිය හැක. දත්ත අහිමිවීම වැළැක්වීමට ඔබගේම උපස්ථ තබාගන්න. නීතියෙන් අවසර දී ඇති සීමාව තුළ, යෙදුම භාවිතයෙන් ඇතිවන ව්‍යාපාරික තීරණ සහ ප්‍රතිඵල සඳහා අවසාන වගකීම ඔබ සතුය.

                    7. පිළිගත නොහැකි භාවිතය
                    නීතිවිරෝධී කටයුතු, වංචා, අනවසර ප්‍රවේශය හෝ වෙනත් අයගේ අයිතිවාසිකම් උල්ලංඝනය කිරීම සඳහා යෙදුම භාවිතා නොකරන්න.

                    8. සහාය සහ වෙනස්කම්
                    මෙම නියමයන් හෝ යෙදුම වෙනස් කළ හැක. වැදගත් වෙනස්කම් යෙදුම තුළ හෝ නිල නාලිකාවල දැනුම් දෙනු ලැබේ. සහාය: $supportEmail.

                    9. සම්බන්ධ වීම
                    මෙම නියමයන් පිළිබඳ ප්‍රශ්න සඳහා ඉහත සහාය විද්‍යුත් තැපෑල භාවිතා කරන්න.
                """.trimIndent()
                ta -> """
                    $appName — பயன்பாட்டு விதிமுறைகள்
                    கடைசியாகப் புதுப்பிக்கப்பட்டது: $lastUpdated

                    1. சேவை
                    $appName என்பது வணிக ஆவணங்கள் மற்றும் வணிக மேலாண்மைக்கு உதவும் மென்பொருள். பயன்பாட்டைப் பயன்படுத்துவதன் மூலம் இந்த விதிமுறைகளை ஏற்கிறீர்கள்.

                    2. கணக்கு மற்றும் பாதுகாப்பு
                    உங்கள் கணக்கு விவரங்கள், கடவுச்சொல் மற்றும் PIN-ஐ பாதுகாப்பாக வைத்திருப்பது உங்கள் பொறுப்பு. உங்கள் கணக்கின் மூலம் நடைபெறும் செயல்களுக்கு நீங்களே பொறுப்பு.

                    3. ஆவணங்கள் மற்றும் தரவு
                    விலைப்பட்டியல், மேற்கோள், வாடிக்கையாளர், வழங்குநர், பணியாளர், ஊதியம் மற்றும் நிதித் தகவல்களைச் சரியாக உள்ளிடுவதும் சட்டபூர்வமாகப் பயன்படுத்துவதும் உங்கள் பொறுப்பு. வரி அல்லது கணக்கியல் ஆலோசனைக்குப் பதிலாக இந்தப் பயன்பாட்டைப் பயன்படுத்த வேண்டாம். முக்கியத் தரவுகளுக்கு வழக்கமான காப்புப்பிரதி எடுக்கவும்.

                    4. இலவச மற்றும் Premium திட்டங்கள்
                    $planTermsTa

                    5. கட்டணம் மற்றும் சோதனை
                    $paymentTermsTa

                    6. சேவை வரம்புகள்
                    நெட்வொர்க், சாதனம், மூன்றாம் தரப்பு சேவை அல்லது பராமரிப்பு காரணமாக சேவை தற்காலிகமாக கிடைக்காமல் போகலாம். உங்கள் தரவுகளுக்கான காப்புப்பிரதிகளை வைத்திருங்கள். வணிக முடிவுகளுக்கான இறுதி பொறுப்பு உங்களுடையது.

                    7. ஏற்றுக்கொள்ள முடியாத பயன்பாடு
                    சட்டவிரோத செயல்கள், மோசடி, அனுமதியற்ற அணுகல் அல்லது பிறரின் உரிமைகளை மீற இந்தப் பயன்பாட்டைப் பயன்படுத்த வேண்டாம்.

                    8. மாற்றங்கள் மற்றும் ஆதரவு
                    இந்த விதிமுறைகள் அல்லது பயன்பாடு மாற்றப்படலாம். முக்கிய மாற்றங்கள் பயன்பாட்டில் அல்லது அதிகாரப்பூர்வ வழிகளில் அறிவிக்கப்படும். ஆதரவு: $supportEmail.

                    9. தொடர்பு
                    கேள்விகளுக்கு மேலே உள்ள ஆதரவு மின்னஞ்சலைப் பயன்படுத்தவும்.
                """.trimIndent()
                else -> """
                    $appName — Terms & Conditions
                    Last updated: $lastUpdated

                    1. Service
                    $appName is software that supports business documents and business management. By using the app, you agree to these terms.

                    2. Account and security
                    You are responsible for safeguarding your account credentials, password and PIN, and for activity performed through your account. Contact support if you suspect unauthorized access.

                    3. Documents and data
                    You are responsible for the accuracy and lawful use of invoices, quotations, customer, supplier, employee, payroll and financial information entered into the app. The app is not a substitute for professional tax, legal or accounting advice. Keep regular backups of important information.

                    4. Free and Premium plans
                    $planTermsEn

                    5. Payments and trial
                    $paymentTermsEn

                    6. Service limitations
                    The service may be temporarily unavailable due to network, device, third-party service or maintenance issues. Keep your own backups. To the extent permitted by law, you remain responsible for business decisions and outcomes based on information in the app.

                    7. Acceptable use
                    Do not use the app for unlawful activity, fraud, unauthorized access or infringement of another person's rights.

                    8. Changes and support
                    These terms or the app may change. Material changes will be communicated in the app or through official channels. Support: $supportEmail.

                    9. Contact
                    For questions about these terms, use the support email above.
                """.trimIndent()
            }
            LegalDocument.PRIVACY -> when {
                si -> """
                    $appName — පෞද්ගලිකත්ව ප්‍රතිපත්තිය
                    අවසන් යාවත්කාලීන කිරීම: $lastUpdated

                    1. අප භාවිතා කරන දත්ත
                    ඔබ ඇතුළත් කරන ව්‍යාපාර නම, ලිපිනය, දුරකථන සහ විද්‍යුත් තැපැල් විස්තර; පාරිභෝගික සහ සැපයුම්කරු විස්තර; ඉන්වොයිස්, මිල ගණන්, ගෙවීම්, වියදම්, සේවක, පැමිණීම සහ වැටුප් වාර්තා; ගිණුම් නාමය සහ සත්‍යාපන/සැසි තොරතුරු; සහ ඔබ ඉදිරිපත් කරන Premium ගෙවීම් ඉල්ලීම්වල ගෙවන්නාගේ නම, බැංකු යොමු අංකය සහ දිනය සැකසිය හැක.

                    2. දත්ත භාවිතය
                    යෙදුමේ කාර්යයන් සැපයීමට, ලේඛන සහ වාර්තා සෑදීමට, උපස්ථ/සමමුහුර්තකරණය කිරීමට, ගිණුම් ආරක්ෂා කිරීමට, සහ ඔබ ඉල්ලූ සහාය හෝ ගෙවීම් තහවුරු කිරීම් සැපයීමට දත්ත භාවිතා කරයි.

                    3. දත්ත ගබඩා කිරීම සහ සේවා සපයන්නන්
                    දත්ත උපාංගයේ දේශීයව ගබඩා විය හැක. ඔබ cloud ගිණුමට සම්බන්ධ වී සමමුහුර්තකරණය හෝ cloud backup භාවිතා කළහොත්, තෝරාගත් දත්ත Cloudflare-hosted සේවාදායකයට යවනු ලැබේ. ඔබ email backup හෝ සත්‍යාපන email භාවිතා කළහොත්, email බෙදාහැරීම සඳහා යෙදුමේ සකසා ඇති email සේවා සපයන්නා භාවිතා විය හැක. මෙම සේවා සපයන්නන් තම සේවාව සැපයීමට අවශ්‍ය තොරතුරු පමණක් සකසනු ඇත.

                    4. දත්ත බෙදාගැනීම
                    ඔබගේ ව්‍යාපාර දත්ත විකිණීම අපගේ අරමුණ නොවේ. සේවාව පවත්වාගෙන යාමට අවශ්‍ය hosting සහ email සැපයුම්කරුවන්ට, නීතියෙන් අවශ්‍ය විට බලධාරීන්ට, හෝ ඔබ විසින් තෝරාගත් බෙදාගැනීමේ ක්‍රියාවලියකදී දත්ත හෙළි විය හැක.

                    5. ආරක්ෂාව
                    ජාලය හරහා යවන දත්ත ආරක්ෂා කිරීමට HTTPS වැනි ආරක්ෂිත සම්බන්ධතා භාවිතා කළ හැක. ඔබගේ උපාංගය, මුරපදය සහ උපස්ථ ආරක්ෂා කිරීමද වැදගත්ය. කිසිදු ක්‍රමයක් සම්පූර්ණ ආරක්ෂාව සහතික නොකරයි.

                    6. රඳවා තබාගැනීම සහ මකාදැමීම
                    දේශීය දත්ත ඔබ උපාංගයේ තබාගන්නා තුරු පවතී. Cloud දත්ත සේවාව සැපයීමට, ආරක්ෂාවට හෝ නීතිමය අවශ්‍යතා සඳහා අවශ්‍ය කාලය පමණක් තබාගැනීමට අදහස් කරයි. දත්ත වෙත ප්‍රවේශය, නිවැරදි කිරීම හෝ මකාදැමීම ඉල්ලීමට $supportEmail අමතන්න. නීතියෙන් රඳවා තබාගැනීම අවශ්‍ය විය හැකි වාර්තා ඒ අනුව තබාගත හැක.

                    7. ළමුන්
                    මෙම යෙදුම ව්‍යාපාරික භාවිතය සඳහාය; ළමුන් ඉලක්ක කර නිර්මාණය කර නොමැත.

                    8. ප්‍රතිපත්ති වෙනස්කම් සහ සම්බන්ධතා
                    දත්ත භාවිතය වෙනස් වූ විට මෙම ප්‍රතිපත්තිය යාවත්කාලීන කරනු ලැබේ. ප්‍රශ්න සඳහා: $supportEmail.
                """.trimIndent()
                ta -> """
                    $appName — தனியுரிமைக் கொள்கை
                    கடைசியாகப் புதுப்பிக்கப்பட்டது: $lastUpdated

                    1. கையாளப்படும் தரவு
                    நீங்கள் வழங்கும் வணிகப் பெயர், முகவரி, தொலைபேசி மற்றும் மின்னஞ்சல்; வாடிக்கையாளர் மற்றும் வழங்குநர் விவரங்கள்; விலைப்பட்டியல், மேற்கோள், பணம், செலவு, பணியாளர், வருகை மற்றும் ஊதியப் பதிவுகள்; கணக்கு பெயர், அங்கீகாரம்/அமர்வு தகவல்; Premium கட்டணக் கோரிக்கைகளில் செலுத்துபவர் பெயர், வங்கி குறிப்பு மற்றும் தேதி ஆகியவை செயலாக்கப்படலாம்.

                    2. பயன்பாடு
                    பயன்பாட்டு அம்சங்கள், ஆவணங்கள் மற்றும் அறிக்கைகள், காப்புப்பிரதி/ஒத்திசைவு, கணக்கு பாதுகாப்பு, நீங்கள் கோரும் ஆதரவு மற்றும் கட்டணச் சரிபார்ப்பு ஆகியவற்றிற்காக தரவு பயன்படுத்தப்படுகிறது.

                    3. சேமிப்பு மற்றும் சேவை வழங்குநர்கள்
                    தரவு சாதனத்தில் உள்ளூராகச் சேமிக்கப்படலாம். Cloud கணக்குடன் இணைந்து ஒத்திசைவு அல்லது cloud backup பயன்படுத்தினால், தேர்ந்தெடுக்கப்பட்ட தரவு Cloudflare-hosted சேவையகத்திற்கு அனுப்பப்படும். Email backup அல்லது சரிபார்ப்பு மின்னஞ்சலுக்கு செயலியில் அமைக்கப்பட்ட மின்னஞ்சல் வழங்குநர் பயன்படுத்தப்படலாம்.

                    4. பகிர்வு
                    உங்கள் வணிகத் தரவை விற்பது எங்கள் நோக்கம் அல்ல. சேவையை வழங்க hosting மற்றும் email வழங்குநர்களுடன், சட்டப்படி தேவைப்படும் அதிகாரிகளுடன் அல்லது நீங்கள் தேர்ந்தெடுக்கும் பகிர்வு செயல்முறையில் தரவு பகிரப்படலாம்.

                    5. பாதுகாப்பு
                    HTTPS போன்ற பாதுகாப்பான இணைப்புகள் பயன்படுத்தப்படலாம். உங்கள் சாதனம், கடவுச்சொல் மற்றும் காப்புப்பிரதிகளைப் பாதுகாப்பதும் முக்கியம். எந்த முறையும் முழுமையான பாதுகாப்பை உறுதி செய்யாது.

                    6. சேமிப்பு காலம் மற்றும் நீக்கம்
                    உள்ளூர் தரவு சாதனத்தில் நீங்கள் வைத்திருக்கும் வரை இருக்கும். Cloud தரவு சேவை, பாதுகாப்பு அல்லது சட்டத் தேவைகளுக்குத் தேவையான காலம் வரை வைத்திருக்கப்படும். தரவை அணுக, திருத்த அல்லது நீக்கக் கோர $supportEmail-ஐத் தொடர்புகொள்ளவும். சட்டப்படி சில பதிவுகள் தொடர்ந்து வைத்திருக்கப்படலாம்.

                    7. குழந்தைகள்
                    இந்தப் பயன்பாடு வணிகப் பயன்பாட்டிற்கானது; குழந்தைகளை நோக்கமாகக் கொண்டதல்ல.

                    8. மாற்றங்கள் மற்றும் தொடர்பு
                    தரவு நடைமுறைகள் மாறும்போது இந்தக் கொள்கை புதுப்பிக்கப்படும். தொடர்பு: $supportEmail.
                """.trimIndent()
                else -> """
                    $appName — Privacy Policy
                    Last updated: $lastUpdated

                    1. Information we handle
                    The app may process the business name, address, phone and email you enter; customer and supplier details; invoices, quotations, payments, expenses, employee, attendance and payroll records; account username and authentication/session information; and payer name, bank transfer reference and date submitted with Premium payment requests.

                    2. How information is used
                    Information is used to provide app features, create documents and reports, perform backup/synchronization, protect accounts, and provide support or payment verification that you request.

                    3. Storage and service providers
                    Data may be stored locally on your device. If you connect a cloud account and use synchronization or cloud backup, selected data is transmitted to a Cloudflare-hosted service. If you use email backup or email verification, the configured email delivery provider may process the information needed to send that email.

                    4. Sharing
                    We do not intend to sell your business data. Data may be shared with hosting and email providers needed to operate the service, with authorities where legally required, or through sharing actions that you initiate.

                    5. Security
                    Secure connections such as HTTPS may be used to protect data in transit. You are also responsible for securing your device, credentials and backups. No method can guarantee absolute security.

                    6. Retention and deletion
                    Local data remains on your device while you keep it there. Cloud data is intended to be retained only as long as needed to provide the service, protect it or meet legal requirements. To request access, correction or deletion, contact $supportEmail. Some records may need to be retained where required by law.

                    7. Children
                    $appName is intended for business use and is not designed for children.

                    8. Changes and contact
                    This policy will be updated when data practices materially change. Contact: $supportEmail.
                """.trimIndent()
            }
        }

        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(title, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(body, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text(if (si) "වසන්න" else if (ta) "மூடு" else "Close") } }
        )
    }
}
