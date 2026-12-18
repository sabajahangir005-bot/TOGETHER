package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.crypto.TotpManager
import com.example.ui.theme.TealAccent
import com.example.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CountryOption(
    val name: String,
    val dialCode: String,
    val iso: String,
    val region: String = "World"
)

fun isoToFlagEmoji(iso: String): String {
    if (iso.length != 2) return ""
    val upper = iso.uppercase()
    val first = Character.codePointAt(upper, 0) - 0x41 + 0x1F1E6
    val second = Character.codePointAt(upper, 1) - 0x41 + 0x1F1E6
    return String(Character.toChars(first)) + String(Character.toChars(second))
}

val GLOBAL_COUNTRIES: List<CountryOption> = listOf(
    // Featured / Default
    CountryOption("Pakistan", "+92", "PK", "Asia"),
    // All World Countries & Territories (Alphabetical with full Asia & Europe coverage)
    CountryOption("Afghanistan", "+93", "AF", "Asia"),
    CountryOption("Aland Islands", "+358", "AX", "Europe"),
    CountryOption("Albania", "+355", "AL", "Europe"),
    CountryOption("Algeria", "+213", "DZ", "Africa"),
    CountryOption("American Samoa", "+1684", "AS", "Oceania"),
    CountryOption("Andorra", "+376", "AD", "Europe"),
    CountryOption("Angola", "+244", "AO", "Africa"),
    CountryOption("Anguilla", "+1264", "AI", "Americas"),
    CountryOption("Antigua and Barbuda", "+1268", "AG", "Americas"),
    CountryOption("Argentina", "+54", "AR", "Americas"),
    CountryOption("Armenia", "+374", "AM", "Asia"),
    CountryOption("Aruba", "+297", "AW", "Americas"),
    CountryOption("Australia", "+61", "AU", "Oceania"),
    CountryOption("Austria", "+43", "AT", "Europe"),
    CountryOption("Azerbaijan", "+994", "AZ", "Asia"),
    CountryOption("Bahamas", "+1242", "BS", "Americas"),
    CountryOption("Bahrain", "+973", "BH", "Asia"),
    CountryOption("Bangladesh", "+880", "BD", "Asia"),
    CountryOption("Barbados", "+1246", "BB", "Americas"),
    CountryOption("Belarus", "+375", "BY", "Europe"),
    CountryOption("Belgium", "+32", "BE", "Europe"),
    CountryOption("Belize", "+501", "BZ", "Americas"),
    CountryOption("Benin", "+229", "BJ", "Africa"),
    CountryOption("Bermuda", "+1441", "BM", "Americas"),
    CountryOption("Bhutan", "+975", "BT", "Asia"),
    CountryOption("Bolivia", "+591", "BO", "Americas"),
    CountryOption("Bosnia and Herzegovina", "+387", "BA", "Europe"),
    CountryOption("Botswana", "+267", "BW", "Africa"),
    CountryOption("Brazil", "+55", "BR", "Americas"),
    CountryOption("British Indian Ocean Territory", "+246", "IO", "Asia"),
    CountryOption("British Virgin Islands", "+1284", "VG", "Americas"),
    CountryOption("Brunei", "+673", "BN", "Asia"),
    CountryOption("Bulgaria", "+359", "BG", "Europe"),
    CountryOption("Burkina Faso", "+226", "BF", "Africa"),
    CountryOption("Burundi", "+257", "BI", "Africa"),
    CountryOption("Cambodia", "+855", "KH", "Asia"),
    CountryOption("Cameroon", "+237", "CM", "Africa"),
    CountryOption("Canada", "+1", "CA", "Americas"),
    CountryOption("Cape Verde", "+238", "CV", "Africa"),
    CountryOption("Cayman Islands", "+1345", "KY", "Americas"),
    CountryOption("Central African Republic", "+236", "CF", "Africa"),
    CountryOption("Chad", "+235", "TD", "Africa"),
    CountryOption("Chile", "+56", "CL", "Americas"),
    CountryOption("China", "+86", "CN", "Asia"),
    CountryOption("Christmas Island", "+61", "CX", "Asia"),
    CountryOption("Cocos Islands", "+61", "CC", "Asia"),
    CountryOption("Colombia", "+57", "CO", "Americas"),
    CountryOption("Comoros", "+269", "KM", "Africa"),
    CountryOption("Cook Islands", "+682", "CK", "Oceania"),
    CountryOption("Costa Rica", "+506", "CR", "Americas"),
    CountryOption("Croatia", "+385", "HR", "Europe"),
    CountryOption("Cuba", "+53", "CU", "Americas"),
    CountryOption("Curacao", "+599", "CW", "Americas"),
    CountryOption("Cyprus", "+357", "CY", "Asia"),
    CountryOption("Czech Republic (Czechia)", "+420", "CZ", "Europe"),
    CountryOption("Democratic Republic of the Congo", "+243", "CD", "Africa"),
    CountryOption("Denmark", "+45", "DK", "Europe"),
    CountryOption("Djibouti", "+253", "DJ", "Africa"),
    CountryOption("Dominica", "+1767", "DM", "Americas"),
    CountryOption("Dominican Republic", "+1809", "DO", "Americas"),
    CountryOption("East Timor (Timor-Leste)", "+670", "TL", "Asia"),
    CountryOption("Ecuador", "+593", "EC", "Americas"),
    CountryOption("Egypt", "+20", "EG", "Africa"),
    CountryOption("El Salvador", "+503", "SV", "Americas"),
    CountryOption("Equatorial Guinea", "+240", "GQ", "Africa"),
    CountryOption("Eritrea", "+291", "ER", "Africa"),
    CountryOption("Estonia", "+372", "EE", "Europe"),
    CountryOption("Eswatini", "+268", "SZ", "Africa"),
    CountryOption("Ethiopia", "+251", "ET", "Africa"),
    CountryOption("Falkland Islands", "+500", "FK", "Americas"),
    CountryOption("Faroe Islands", "+298", "FO", "Europe"),
    CountryOption("Fiji", "+679", "FJ", "Oceania"),
    CountryOption("Finland", "+358", "FI", "Europe"),
    CountryOption("France", "+33", "FR", "Europe"),
    CountryOption("French Guiana", "+594", "GF", "Americas"),
    CountryOption("French Polynesia", "+689", "PF", "Oceania"),
    CountryOption("Gabon", "+241", "GA", "Africa"),
    CountryOption("Gambia", "+220", "GM", "Africa"),
    CountryOption("Georgia", "+995", "GE", "Asia"),
    CountryOption("Germany", "+49", "DE", "Europe"),
    CountryOption("Ghana", "+233", "GH", "Africa"),
    CountryOption("Gibraltar", "+350", "GI", "Europe"),
    CountryOption("Greece", "+30", "GR", "Europe"),
    CountryOption("Greenland", "+299", "GL", "Americas"),
    CountryOption("Grenada", "+1473", "GD", "Americas"),
    CountryOption("Guadeloupe", "+590", "GP", "Americas"),
    CountryOption("Guam", "+1671", "GU", "Oceania"),
    CountryOption("Guatemala", "+502", "GT", "Americas"),
    CountryOption("Guernsey", "+44", "GG", "Europe"),
    CountryOption("Guinea", "+224", "GN", "Africa"),
    CountryOption("Guinea-Bissau", "+245", "GW", "Africa"),
    CountryOption("Guyana", "+592", "GY", "Americas"),
    CountryOption("Haiti", "+509", "HT", "Americas"),
    CountryOption("Honduras", "+504", "HN", "Americas"),
    CountryOption("Hong Kong", "+852", "HK", "Asia"),
    CountryOption("Hungary", "+36", "HU", "Europe"),
    CountryOption("Iceland", "+354", "IS", "Europe"),
    CountryOption("India", "+91", "IN", "Asia"),
    CountryOption("Indonesia", "+62", "ID", "Asia"),
    CountryOption("Iran", "+98", "IR", "Asia"),
    CountryOption("Iraq", "+964", "IQ", "Asia"),
    CountryOption("Ireland", "+353", "IE", "Europe"),
    CountryOption("Isle of Man", "+44", "IM", "Europe"),
    CountryOption("Israel", "+972", "IL", "Asia"),
    CountryOption("Italy", "+39", "IT", "Europe"),
    CountryOption("Ivory Coast", "+225", "CI", "Africa"),
    CountryOption("Jamaica", "+1876", "JM", "Americas"),
    CountryOption("Japan", "+81", "JP", "Asia"),
    CountryOption("Jersey", "+44", "JE", "Europe"),
    CountryOption("Jordan", "+962", "JO", "Asia"),
    CountryOption("Kazakhstan", "+7", "KZ", "Asia"),
    CountryOption("Kenya", "+254", "KE", "Africa"),
    CountryOption("Kiribati", "+686", "KI", "Oceania"),
    CountryOption("Kosovo", "+383", "XK", "Europe"),
    CountryOption("Kuwait", "+965", "KW", "Asia"),
    CountryOption("Kyrgyzstan", "+996", "KG", "Asia"),
    CountryOption("Laos", "+856", "LA", "Asia"),
    CountryOption("Latvia", "+371", "LV", "Europe"),
    CountryOption("Lebanon", "+961", "LB", "Asia"),
    CountryOption("Lesotho", "+266", "LS", "Africa"),
    CountryOption("Liberia", "+231", "LR", "Africa"),
    CountryOption("Libya", "+218", "LY", "Africa"),
    CountryOption("Liechtenstein", "+423", "LI", "Europe"),
    CountryOption("Lithuania", "+370", "LT", "Europe"),
    CountryOption("Luxembourg", "+352", "LU", "Europe"),
    CountryOption("Macau", "+853", "MO", "Asia"),
    CountryOption("Madagascar", "+261", "MG", "Africa"),
    CountryOption("Malawi", "+265", "MW", "Africa"),
    CountryOption("Malaysia", "+60", "MY", "Asia"),
    CountryOption("Maldives", "+960", "MV", "Asia"),
    CountryOption("Mali", "+223", "ML", "Africa"),
    CountryOption("Malta", "+356", "MT", "Europe"),
    CountryOption("Marshall Islands", "+692", "MH", "Oceania"),
    CountryOption("Martinique", "+596", "MQ", "Americas"),
    CountryOption("Mauritania", "+222", "MR", "Africa"),
    CountryOption("Mauritius", "+230", "MU", "Africa"),
    CountryOption("Mayotte", "+262", "YT", "Africa"),
    CountryOption("Mexico", "+52", "MX", "Americas"),
    CountryOption("Micronesia", "+691", "FM", "Oceania"),
    CountryOption("Moldova", "+373", "MD", "Europe"),
    CountryOption("Monaco", "+377", "MC", "Europe"),
    CountryOption("Mongolia", "+976", "MN", "Asia"),
    CountryOption("Montenegro", "+382", "ME", "Europe"),
    CountryOption("Montserrat", "+1664", "MS", "Americas"),
    CountryOption("Morocco", "+212", "MA", "Africa"),
    CountryOption("Mozambique", "+258", "MZ", "Africa"),
    CountryOption("Myanmar", "+95", "MM", "Asia"),
    CountryOption("Namibia", "+264", "NA", "Africa"),
    CountryOption("Nauru", "+674", "NR", "Oceania"),
    CountryOption("Nepal", "+977", "NP", "Asia"),
    CountryOption("Netherlands", "+31", "NL", "Europe"),
    CountryOption("New Caledonia", "+687", "NC", "Oceania"),
    CountryOption("New Zealand", "+64", "NZ", "Oceania"),
    CountryOption("Nicaragua", "+505", "NI", "Americas"),
    CountryOption("Niger", "+227", "NE", "Africa"),
    CountryOption("Nigeria", "+234", "NG", "Africa"),
    CountryOption("Niue", "+683", "NU", "Oceania"),
    CountryOption("Norfolk Island", "+672", "NF", "Oceania"),
    CountryOption("North Korea", "+850", "KP", "Asia"),
    CountryOption("North Macedonia", "+389", "MK", "Europe"),
    CountryOption("Northern Mariana Islands", "+1670", "MP", "Oceania"),
    CountryOption("Norway", "+47", "NO", "Europe"),
    CountryOption("Oman", "+968", "OM", "Asia"),
    CountryOption("Palau", "+680", "PW", "Oceania"),
    CountryOption("Palestine", "+970", "PS", "Asia"),
    CountryOption("Panama", "+507", "PA", "Americas"),
    CountryOption("Papua New Guinea", "+675", "PG", "Oceania"),
    CountryOption("Paraguay", "+595", "PY", "Americas"),
    CountryOption("Peru", "+51", "PE", "Americas"),
    CountryOption("Philippines", "+63", "PH", "Asia"),
    CountryOption("Poland", "+48", "PL", "Europe"),
    CountryOption("Portugal", "+351", "PT", "Europe"),
    CountryOption("Puerto Rico", "+1787", "PR", "Americas"),
    CountryOption("Qatar", "+974", "QA", "Asia"),
    CountryOption("Republic of the Congo", "+242", "CG", "Africa"),
    CountryOption("Reunion", "+262", "RE", "Africa"),
    CountryOption("Romania", "+40", "RO", "Europe"),
    CountryOption("Russia", "+7", "RU", "Europe"),
    CountryOption("Rwanda", "+250", "RW", "Africa"),
    CountryOption("Saint Barthelemy", "+590", "BL", "Americas"),
    CountryOption("Saint Helena", "+290", "SH", "Africa"),
    CountryOption("Saint Kitts and Nevis", "+1869", "KN", "Americas"),
    CountryOption("Saint Lucia", "+1758", "LC", "Americas"),
    CountryOption("Saint Martin", "+590", "MF", "Americas"),
    CountryOption("Saint Pierre and Miquelon", "+508", "PM", "Americas"),
    CountryOption("Saint Vincent and the Grenadines", "+1784", "VC", "Americas"),
    CountryOption("Samoa", "+685", "WS", "Oceania"),
    CountryOption("San Marino", "+378", "SM", "Europe"),
    CountryOption("Sao Tome and Principe", "+239", "ST", "Africa"),
    CountryOption("Saudi Arabia", "+966", "SA", "Asia"),
    CountryOption("Senegal", "+221", "SN", "Africa"),
    CountryOption("Serbia", "+381", "RS", "Europe"),
    CountryOption("Seychelles", "+248", "SC", "Africa"),
    CountryOption("Sierra Leone", "+232", "SL", "Africa"),
    CountryOption("Singapore", "+65", "SG", "Asia"),
    CountryOption("Sint Maarten", "+1721", "SX", "Americas"),
    CountryOption("Slovakia", "+421", "SK", "Europe"),
    CountryOption("Slovenia", "+386", "SI", "Europe"),
    CountryOption("Solomon Islands", "+677", "SB", "Oceania"),
    CountryOption("Somalia", "+252", "SO", "Africa"),
    CountryOption("South Africa", "+27", "ZA", "Africa"),
    CountryOption("South Korea", "+82", "KR", "Asia"),
    CountryOption("South Sudan", "+211", "SS", "Africa"),
    CountryOption("Spain", "+34", "ES", "Europe"),
    CountryOption("Sri Lanka", "+94", "LK", "Asia"),
    CountryOption("Sudan", "+249", "SD", "Africa"),
    CountryOption("Suriname", "+597", "SR", "Americas"),
    CountryOption("Sweden", "+46", "SE", "Europe"),
    CountryOption("Switzerland", "+41", "CH", "Europe"),
    CountryOption("Syria", "+963", "SY", "Asia"),
    CountryOption("Taiwan", "+886", "TW", "Asia"),
    CountryOption("Tajikistan", "+992", "TJ", "Asia"),
    CountryOption("Tanzania", "+255", "TZ", "Africa"),
    CountryOption("Thailand", "+66", "TH", "Asia"),
    CountryOption("Togo", "+228", "TG", "Africa"),
    CountryOption("Tokelau", "+690", "TK", "Oceania"),
    CountryOption("Tonga", "+676", "TO", "Oceania"),
    CountryOption("Trinidad and Tobago", "+1868", "TT", "Americas"),
    CountryOption("Tunisia", "+216", "TN", "Africa"),
    CountryOption("Turkey", "+90", "TR", "Asia"),
    CountryOption("Turkmenistan", "+993", "TM", "Asia"),
    CountryOption("Turks and Caicos Islands", "+1649", "TC", "Americas"),
    CountryOption("Tuvalu", "+688", "TV", "Oceania"),
    CountryOption("U.S. Virgin Islands", "+1340", "VI", "Americas"),
    CountryOption("Uganda", "+256", "UG", "Africa"),
    CountryOption("Ukraine", "+380", "UA", "Europe"),
    CountryOption("United Arab Emirates", "+971", "AE", "Asia"),
    CountryOption("United Kingdom", "+44", "GB", "Europe"),
    CountryOption("United States", "+1", "US", "Americas"),
    CountryOption("Uruguay", "+598", "UY", "Americas"),
    CountryOption("Uzbekistan", "+998", "UZ", "Asia"),
    CountryOption("Vanuatu", "+678", "VU", "Oceania"),
    CountryOption("Vatican City", "+379", "VA", "Europe"),
    CountryOption("Venezuela", "+58", "VE", "Americas"),
    CountryOption("Vietnam", "+84", "VN", "Asia"),
    CountryOption("Wallis and Futuna", "+681", "WF", "Oceania"),
    CountryOption("Western Sahara", "+212", "EH", "Africa"),
    CountryOption("Yemen", "+967", "YE", "Asia"),
    CountryOption("Zambia", "+260", "ZM", "Africa"),
    CountryOption("Zimbabwe", "+263", "ZW", "Africa")
)

@Composable
fun rememberTogetherGradient(): Brush = Brush.linearGradient(
    colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary
    )
)

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTagName: String = "gradient_button"
) {
    val gradient = rememberTogetherGradient()
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 50.dp)
            .testTag(testTagName),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .background(
                    brush = if (enabled) gradient else Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.surfaceVariant
                        )
                    ),
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val baseMod = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    } else {
        modifier.fillMaxWidth()
    }
    Card(
        modifier = baseMod.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
            shape = RoundedCornerShape(20.dp)
        ),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun SectionHeader(title: String, subtitle: String? = null) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TogetherAvatar(
    avatarUrl: String,
    displayName: String,
    size: Dp = 48.dp,
    showOnlineBadge: Boolean = false
) {
    val decodedBitmap: Bitmap? = remember(avatarUrl) {
        if (avatarUrl.startsWith("data:image") && avatarUrl.contains(",")) {
            runCatching {
                val b64 = avatarUrl.substringAfter(",")
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        } else null
    }
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "T"
    Box(modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(VioletPrimary, TealAccent))),
            contentAlignment = Alignment.Center
        ) {
            when {
                decodedBitmap != null -> {
                    Image(
                        bitmap = decodedBitmap.asImageBitmap(),
                        contentDescription = "$displayName avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                avatarUrl.startsWith("http") || avatarUrl.startsWith("content") -> {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = "$displayName avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
        if (showOnlineBadge) {
            Box(
                modifier = Modifier
                    .size(13.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(Color(0xFF22C55E))
                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
            )
        }
    }
}

@Composable
fun QrCodeImage(content: String, size: Dp = 200.dp, contentDesc: String = "QR Verification Code") {
    val bmp = remember(content) { TotpManager.generateQrBitmap(content, 512) }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        modifier = Modifier.size(size)
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = contentDesc,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            )
        } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text("QR unavailable", color = Color.Black)
            }
        }
    }
}

@Composable
fun CountryCodePickerDialog(
    onDismiss: () -> Unit,
    onSelect: (CountryOption) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedRegion by remember { mutableStateOf("All") }
    val regions = remember { listOf("All", "Asia", "Europe", "Americas", "Africa", "Oceania") }
    val filtered = remember(query, selectedRegion) {
        val q = query.trim().lowercase()
        GLOBAL_COUNTRIES.filter { c ->
            val regionOk = selectedRegion == "All" || c.region.equals(selectedRegion, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                c.name.lowercase().contains(q) ||
                c.dialCode.contains(q) ||
                c.dialCode.removePrefix("+").contains(q) ||
                c.iso.lowercase().contains(q)
            regionOk && queryOk
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Country & Dialing Code") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search e.g. Pakistan, +92, PK") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search country") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("country_search_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    regions.forEach { reg ->
                        FilterChip(
                            selected = selectedRegion == reg,
                            onClick = { selectedRegion = reg },
                            label = { Text(reg) },
                            modifier = Modifier.testTag("country_region_${reg.lowercase()}")
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.height(290.dp)) {
                    items(filtered, key = { "${it.iso}_${it.dialCode}" }) { c ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { onSelect(c) }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${isoToFlagEmoji(c.iso)}  ${c.name}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                            )
                            Text(
                                text = c.dialCode,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun PinEntryDialog(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onSubmitPin: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Lock, contentDescription = "Security PIN") },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin = it },
                    label = { Text("4–8 Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_entry_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmitPin(pin) },
                enabled = pin.length >= 4,
                modifier = Modifier.testTag("pin_confirm_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Unlock")
            }
        },
        dismissButton = {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Cancel PIN entry")
            }
        }
    )
}

fun formatTimeShort(millis: Long?): String {
    if (millis == null || millis <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))
}

fun formatDateTimeShort(millis: Long?): String {
    if (millis == null || millis <= 0L) return ""
    return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(millis))
}
