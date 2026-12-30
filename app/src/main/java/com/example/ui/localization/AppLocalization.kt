package com.example.ui.localization

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalAppLanguage = staticCompositionLocalOf { "en" }

private val sinhala = mapOf(
    "Dashboard" to "උපකරණ පුවරුව", "Docs" to "ලේඛන", "Documents" to "ලේඛන", "Clients" to "පාරිභෝගිකයින්",
    "Customers" to "පාරිභෝගිකයින්", "Payroll" to "වැටුප්", "Finance" to "මූල්‍ය", "Work" to "මෙහෙයුම්",
    "Settings" to "සැකසුම්", "Reports" to "වාර්තා", "Financial Statements" to "මූල්‍ය ප්‍රකාශන",
    "Assets" to "වත්කම්", "Accounts" to "ගිණුම්", "Backup & Restore" to "උපස්ථ සහ ප්‍රතිස්ථාපනය",
    "BUSINESS MANAGEMENT" to "ව්‍යාපාර කළමනාකරණය", "OVERVIEW" to "සාරාංශය",
    "SALES & CUSTOMERS" to "විකුණුම් සහ පාරිභෝගිකයින්", "OPERATIONS & FINANCE" to "මෙහෙයුම් සහ මූල්‍ය",
    "INSIGHTS" to "විශ්ලේෂණ", "ADMINISTRATION" to "පරිපාලනය", "Workspace" to "වැඩ අවකාශය",
    "Create Invoice" to "ඉන්වොයිසියක් සාදන්න", "Create Quotation" to "මිල ගණන් ඉදිරිපත් කිරීමක් සාදන්න",
    "Add Customer" to "පාරිභෝගිකයෙකු එක් කරන්න", "Add Employee" to "සේවකයෙකු එක් කරන්න",
    "Daily Attendance" to "දෛනික පැමිණීම", "Record Advance" to "අත්තිකාරම සටහන් කරන්න",
    "View Reports" to "වාර්තා බලන්න", "BIZFLOW  /  WORKSPACE" to "BIZFLOW  /  වැඩ අවකාශය",
    "BUSINESS OVERVIEW" to "ව්‍යාපාර සාරාංශය", "Enterprise" to "ව්‍යවසාය",
    "Quick Actions" to "ඉක්මන් ක්‍රියාමාර්ග", "Financial & Document Summary" to "මූල්‍ය සහ ලේඛන සාරාංශය",
    "Total Revenue" to "මුළු ආදායම", "Pending Payments" to "ගෙවීමට ඇති මුදල්",
    "Monthly Income" to "මාසික ආදායම", "Monthly Expenses" to "මාසික වියදම්",
    "Total Invoices" to "මුළු ඉන්වොයිසි", "Total Quotations" to "මුළු මිල ගණන්",
    "Business Performance" to "ව්‍යාපාර කාර්යසාධනය", "Income vs Expenses" to "ආදායම සහ වියදම්",
    "Income" to "ආදායම", "Expenses" to "වියදම්", "Net for month" to "මාසයේ ශුද්ධ මුදල",
    "Documents Overview" to "ලේඛන සාරාංශය", "Invoices" to "ඉන්වොයිසි", "Quotations" to "මිල ගණන්",
    "Document totals for this business" to "මෙම ව්‍යාපාරයේ ලේඛන එකතුව",
    "Employee Payroll Summary" to "සේවක වැටුප් සාරාංශය", "Open Payroll" to "වැටුප් විවෘත කරන්න",
    "Gross Earned" to "මුළු උපයාගත් මුදල", "Advances" to "අත්තිකාරම්", "Balance Due" to "ගෙවීමට ඇති ශේෂය",
    "Recent Documents" to "මෑත ලේඛන", "View All" to "සියල්ල බලන්න", "No Documents Yet" to "තවම ලේඛන නැත",
    "Create your first invoice or quotation to start tracking jobs and payments." to "වැඩ සහ ගෙවීම් නිරීක්ෂණය ආරම්භ කිරීමට ඔබගේ පළමු ඉන්වොයිසිය හෝ මිල ගණන් ලේඛනය සාදන්න.",
    "App Locked" to "යෙදුම අගුළු දමා ඇත", "Enter your PIN to access business records" to "ව්‍යාපාර වාර්තා බැලීමට PIN අංකය ඇතුළත් කරන්න",
    "Application PIN" to "යෙදුමේ PIN අංකය", "Unlock Application" to "යෙදුම අගුළු හරින්න",
    "Save" to "සුරකින්න", "Cancel" to "අවලංගු කරන්න", "Delete" to "මකන්න", "Edit" to "සංස්කරණය කරන්න",
    "Search" to "සොයන්න", "Add" to "එක් කරන්න", "Close" to "වසන්න", "Back" to "ආපසු",
    "Customer" to "පාරිභෝගිකයා", "Employee" to "සේවකයා", "Supplier" to "සැපයුම්කරු",
    "Name" to "නම", "Phone" to "දුරකථනය", "Address" to "ලිපිනය", "Email" to "විද්‍යුත් තැපෑල",
    "Amount" to "මුදල", "Date" to "දිනය", "Status" to "තත්ත්වය", "Description" to "විස්තරය",
    "Total" to "එකතුව", "Subtotal" to "උප එකතුව", "Discount" to "වට්ටම", "Paid" to "ගෙවා ඇත",
    "Unpaid" to "නොගෙවූ", "Pending" to "බලාපොරොත්තුවෙන්", "Paid Amount" to "ගෙවූ මුදල",
    "Outstanding" to "හිඟ මුදල", "Profit & Loss" to "ලාභ සහ අලාභ", "Expenses" to "වියදම්",
    "Stock" to "තොග", "Inventory" to "ගබඩා තොග", "Projects" to "ව්‍යාපෘති",
    "Language" to "භාෂාව", "Currency" to "මුදල් ඒකකය", "Sinhala" to "සිංහල", "English" to "ඉංග්‍රීසි", "Tamil" to "දෙමළ"
)
private val tamil = mapOf(
    "Dashboard" to "முகப்புப் பலகை", "Docs" to "ஆவணங்கள்", "Documents" to "ஆவணங்கள்", "Clients" to "வாடிக்கையாளர்கள்",
    "Customers" to "வாடிக்கையாளர்கள்", "Payroll" to "ஊதியம்", "Finance" to "நிதி", "Work" to "செயல்பாடுகள்",
    "Settings" to "அமைப்புகள்", "Reports" to "அறிக்கைகள்", "Financial Statements" to "நிதி அறிக்கைகள்",
    "Assets" to "சொத்துகள்", "Accounts" to "கணக்குகள்", "Backup & Restore" to "காப்புப்பிரதி மற்றும் மீட்டமைப்பு",
    "BUSINESS MANAGEMENT" to "வணிக மேலாண்மை", "OVERVIEW" to "கண்ணோட்டம்",
    "SALES & CUSTOMERS" to "விற்பனை மற்றும் வாடிக்கையாளர்கள்", "OPERATIONS & FINANCE" to "செயல்பாடுகள் மற்றும் நிதி",
    "INSIGHTS" to "பகுப்பாய்வு", "ADMINISTRATION" to "நிர்வாகம்", "Workspace" to "பணியிடம்",
    "Create Invoice" to "விலைப்பட்டியல் உருவாக்கு", "Create Quotation" to "விலைமதிப்பீடு உருவாக்கு",
    "Add Customer" to "வாடிக்கையாளரைச் சேர்", "Add Employee" to "பணியாளரைச் சேர்",
    "Daily Attendance" to "தினசரி வருகை", "Record Advance" to "முன்பணத்தைப் பதிவு செய்",
    "View Reports" to "அறிக்கைகளைப் பார்", "BIZFLOW  /  WORKSPACE" to "BIZFLOW  /  பணியிடம்",
    "BUSINESS OVERVIEW" to "வணிகக் கண்ணோட்டம்", "Enterprise" to "நிறுவனம்",
    "Quick Actions" to "விரைவு செயல்கள்", "Financial & Document Summary" to "நிதி மற்றும் ஆவணச் சுருக்கம்",
    "Total Revenue" to "மொத்த வருவாய்", "Pending Payments" to "நிலுவைக் கொடுப்பனவுகள்",
    "Monthly Income" to "மாத வருமானம்", "Monthly Expenses" to "மாதச் செலவுகள்",
    "Total Invoices" to "மொத்த விலைப்பட்டியல்கள்", "Total Quotations" to "மொத்த விலைமதிப்பீடுகள்",
    "Business Performance" to "வணிக செயல்திறன்", "Income vs Expenses" to "வருமானம் மற்றும் செலவுகள்",
    "Income" to "வருமானம்", "Expenses" to "செலவுகள்", "Net for month" to "மாத நிகரத் தொகை",
    "Documents Overview" to "ஆவணக் கண்ணோட்டம்", "Invoices" to "விலைப்பட்டியல்கள்", "Quotations" to "விலைமதிப்பீடுகள்",
    "Document totals for this business" to "இந்த வணிகத்தின் ஆவண மொத்தங்கள்",
    "Employee Payroll Summary" to "பணியாளர் ஊதியச் சுருக்கம்", "Open Payroll" to "ஊதியத்தைத் திற",
    "Gross Earned" to "மொத்தமாக ஈட்டியது", "Advances" to "முன்பணங்கள்", "Balance Due" to "செலுத்த வேண்டிய இருப்பு",
    "Recent Documents" to "சமீபத்திய ஆவணங்கள்", "View All" to "அனைத்தையும் பார்", "No Documents Yet" to "இன்னும் ஆவணங்கள் இல்லை",
    "Create your first invoice or quotation to start tracking jobs and payments." to "வேலைகள் மற்றும் கொடுப்பனவுகளைக் கண்காணிக்க உங்கள் முதல் விலைப்பட்டியல் அல்லது விலைமதிப்பீட்டை உருவாக்கவும்.",
    "App Locked" to "செயலி பூட்டப்பட்டுள்ளது", "Enter your PIN to access business records" to "வணிகப் பதிவுகளை அணுக PIN ஐ உள்ளிடவும்",
    "Application PIN" to "செயலி PIN", "Unlock Application" to "செயலியைத் திற",
    "Save" to "சேமி", "Cancel" to "ரத்து செய்", "Delete" to "நீக்கு", "Edit" to "திருத்து",
    "Search" to "தேடு", "Add" to "சேர்", "Close" to "மூடு", "Back" to "பின்னால்",
    "Customer" to "வாடிக்கையாளர்", "Employee" to "பணியாளர்", "Supplier" to "வழங்குநர்",
    "Name" to "பெயர்", "Phone" to "தொலைபேசி", "Address" to "முகவரி", "Email" to "மின்னஞ்சல்",
    "Amount" to "தொகை", "Date" to "தேதி", "Status" to "நிலை", "Description" to "விளக்கம்",
    "Total" to "மொத்தம்", "Subtotal" to "கூட்டுத்தொகை", "Discount" to "தள்ளுபடி", "Paid" to "செலுத்தப்பட்டது",
    "Unpaid" to "செலுத்தப்படவில்லை", "Pending" to "நிலுவையில்", "Paid Amount" to "செலுத்திய தொகை",
    "Outstanding" to "நிலுவைத் தொகை", "Profit & Loss" to "லாபம் மற்றும் நட்டம்",
    "Stock" to "சரக்கு", "Inventory" to "சரக்கு இருப்பு", "Projects" to "திட்டங்கள்",
    "Language" to "மொழி", "Currency" to "நாணயம்", "Sinhala" to "சிங்களம்", "English" to "ஆங்கிலம்", "Tamil" to "தமிழ்"
)

@Composable
fun localizedUiText(text: String): String {
    val language = LocalAppLanguage.current
    val exact = when (language) {
        "si" -> sinhala[text]
        "ta" -> tamil[text]
        else -> null
    }
    if (exact != null || language == "en") return exact ?: text

    val replacements = when (language) {
        "si" -> listOf(
            "Total: " to "එකතුව: ", "Balance: " to "ශේෂය: ", "Phone: " to "දුරකථනය: ",
            "Notes: " to "සටහන්: ", "Invoice #" to "ඉන්වොයිසි #", "Quotation #" to "මිල ගණන් #",
            "Location: " to "ස්ථානය: ", "Qty: " to "ප්‍රමාණය: ", "Condition: " to "තත්ත්වය: ",
            "Purchase price" to "මිලදී ගැනීමේ මිල", "Current value" to "වත්මන් වටිනාකම",
            "Tel: " to "දුරකථන: ", "Reg: " to "ලියාපදිංචි: ", "Earned: " to "උපයාගත්: ",
            "Advance: " to "අත්තිකාරම්: ", "Paid: " to "ගෙවූ: ", "Gross: " to "මුළු: "
        )
        "ta" -> listOf(
            "Total: " to "மொத்தம்: ", "Balance: " to "இருப்பு: ", "Phone: " to "தொலைபேசி: ",
            "Notes: " to "குறிப்புகள்: ", "Invoice #" to "விலைப்பட்டியல் #", "Quotation #" to "விலைமதிப்பீடு #",
            "Location: " to "இடம்: ", "Qty: " to "அளவு: ", "Condition: " to "நிலை: ",
            "Purchase price" to "கொள்முதல் விலை", "Current value" to "தற்போதைய மதிப்பு",
            "Tel: " to "தொலைபேசி: ", "Reg: " to "பதிவு: ", "Earned: " to "ஈட்டியது: ",
            "Advance: " to "முன்பணம்: ", "Paid: " to "செலுத்தியது: ", "Gross: " to "மொத்தம்: "
        )
        else -> emptyList()
    }
    var result = text
    replacements.forEach { (from, to) -> result = result.replace(from, to) }
    val count = Regex("^(\\d+) saved client profiles$").find(result)?.groupValues?.get(1)
    if (count != null) result = if (language == "si") "$count සුරැකි පාරිභෝගික පැතිකඩ" else "$count சேமிக்கப்பட்ட வாடிக்கையாளர் சுயவிவரங்கள்"
    return result
}
