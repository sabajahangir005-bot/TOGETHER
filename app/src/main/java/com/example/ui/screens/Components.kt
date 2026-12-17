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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
    val iso: String
)

fun isoToFlagEmoji(iso: String): String {
    if (iso.length != 2) return ""
    val upper = iso.uppercase()
    val first = Character.codePointAt(upper, 0) - 0x41 + 0x1F1E6
    val second = Character.codePointAt(upper, 1) - 0x41 + 0x1F1E6
    return String(Character.toChars(first)) + String(Character.toChars(second))
}

val GLOBAL_COUNTRIES: List<CountryOption> = listOf(
    // Featured / Quick Access
    CountryOption("Pakistan", "+92", "PK"),
    // All World Countries & Territories (Alphabetical)
    CountryOption("Afghanistan", "+93", "AF"),
    CountryOption("Albania", "+355", "AL"),
    CountryOption("Algeria", "+213", "DZ"),
    CountryOption("American Samoa", "+1684", "AS"),
    CountryOption("Andorra", "+376", "AD"),
    CountryOption("Angola", "+244", "AO"),
    CountryOption("Anguilla", "+1264", "AI"),
    CountryOption("Antigua and Barbuda", "+1268", "AG"),
    CountryOption("Argentina", "+54", "AR"),
    CountryOption("Armenia", "+374", "AM"),
    CountryOption("Aruba", "+297", "AW"),
    CountryOption("Australia", "+61", "AU"),
    CountryOption("Austria", "+43", "AT"),
    CountryOption("Azerbaijan", "+994", "AZ"),
    CountryOption("Bahamas", "+1242", "BS"),
    CountryOption("Bahrain", "+973", "BH"),
    CountryOption("Bangladesh", "+880", "BD"),
    CountryOption("Barbados", "+1246", "BB"),
    CountryOption("Belarus", "+375", "BY"),
    CountryOption("Belgium", "+32", "BE"),
    CountryOption("Belize", "+501", "BZ"),
    CountryOption("Benin", "+229", "BJ"),
    CountryOption("Bermuda", "+1441", "BM"),
    CountryOption("Bhutan", "+975", "BT"),
    CountryOption("Bolivia", "+591", "BO"),
    CountryOption("Bosnia and Herzegovina", "+387", "BA"),
    CountryOption("Botswana", "+267", "BW"),
    CountryOption("Brazil", "+55", "BR"),
    CountryOption("British Indian Ocean Territory", "+246", "IO"),
    CountryOption("British Virgin Islands", "+1284", "VG"),
    CountryOption("Brunei", "+673", "BN"),
    CountryOption("Bulgaria", "+359", "BG"),
    CountryOption("Burkina Faso", "+226", "BF"),
    CountryOption("Burundi", "+257", "BI"),
    CountryOption("Cambodia", "+855", "KH"),
    CountryOption("Cameroon", "+237", "CM"),
    CountryOption("Canada", "+1", "CA"),
    CountryOption("Cape Verde", "+238", "CV"),
    CountryOption("Cayman Islands", "+1345", "KY"),
    CountryOption("Central African Republic", "+236", "CF"),
    CountryOption("Chad", "+235", "TD"),
    CountryOption("Chile", "+56", "CL"),
    CountryOption("China", "+86", "CN"),
    CountryOption("Christmas Island", "+61", "CX"),
    CountryOption("Cocos Islands", "+61", "CC"),
    CountryOption("Colombia", "+57", "CO"),
    CountryOption("Comoros", "+269", "KM"),
    CountryOption("Cook Islands", "+682", "CK"),
    CountryOption("Costa Rica", "+506", "CR"),
    CountryOption("Croatia", "+385", "HR"),
    CountryOption("Cuba", "+53", "CU"),
    CountryOption("Curacao", "+599", "CW"),
    CountryOption("Cyprus", "+357", "CY"),
    CountryOption("Czech Republic", "+420", "CZ"),
    CountryOption("Democratic Republic of the Congo", "+243", "CD"),
    CountryOption("Denmark", "+45", "DK"),
    CountryOption("Djibouti", "+253", "DJ"),
    CountryOption("Dominica", "+1767", "DM"),
    CountryOption("Dominican Republic", "+1809", "DO"),
    CountryOption("East Timor", "+670", "TL"),
    CountryOption("Ecuador", "+593", "EC"),
    CountryOption("Egypt", "+20", "EG"),
    CountryOption("El Salvador", "+503", "SV"),
    CountryOption("Equatorial Guinea", "+240", "GQ"),
    CountryOption("Eritrea", "+291", "ER"),
    CountryOption("Estonia", "+372", "EE"),
    CountryOption("Eswatini", "+268", "SZ"),
    CountryOption("Ethiopia", "+251", "ET"),
    CountryOption("Falkland Islands", "+500", "FK"),
    CountryOption("Faroe Islands", "+298", "FO"),
    CountryOption("Fiji", "+679", "FJ"),
    CountryOption("Finland", "+358", "FI"),
    CountryOption("France", "+33", "FR"),
    CountryOption("French Guiana", "+594", "GF"),
    CountryOption("French Polynesia", "+689", "PF"),
    CountryOption("Gabon", "+241", "GA"),
    CountryOption("Gambia", "+220", "GM"),
    CountryOption("Georgia", "+995", "GE"),
    CountryOption("Germany", "+49", "DE"),
    CountryOption("Ghana", "+233", "GH"),
    CountryOption("Gibraltar", "+350", "GI"),
    CountryOption("Greece", "+30", "GR"),
    CountryOption("Greenland", "+299", "GL"),
    CountryOption("Grenada", "+1473", "GD"),
    CountryOption("Guadeloupe", "+590", "GP"),
    CountryOption("Guam", "+1671", "GU"),
    CountryOption("Guatemala", "+502", "GT"),
    CountryOption("Guernsey", "+44", "GG"),
    CountryOption("Guinea", "+224", "GN"),
    CountryOption("Guinea-Bissau", "+245", "GW"),
    CountryOption("Guyana", "+592", "GY"),
    CountryOption("Haiti", "+509", "HT"),
    CountryOption("Honduras", "+504", "HN"),
    CountryOption("Hong Kong", "+852", "HK"),
    CountryOption("Hungary", "+36", "HU"),
    CountryOption("Iceland", "+354", "IS"),
    CountryOption("India", "+91", "IN"),
    CountryOption("Indonesia", "+62", "ID"),
    CountryOption("Iran", "+98", "IR"),
    CountryOption("Iraq", "+964", "IQ"),
    CountryOption("Ireland", "+353", "IE"),
    CountryOption("Isle of Man", "+44", "IM"),
    CountryOption("Israel", "+972", "IL"),
    CountryOption("Italy", "+39", "IT"),
    CountryOption("Ivory Coast", "+225", "CI"),
    CountryOption("Jamaica", "+1876", "JM"),
    CountryOption("Japan", "+81", "JP"),
    CountryOption("Jersey", "+44", "JE"),
    CountryOption("Jordan", "+962", "JO"),
    CountryOption("Kazakhstan", "+7", "KZ"),
    CountryOption("Kenya", "+254", "KE"),
    CountryOption("Kiribati", "+686", "KI"),
    CountryOption("Kosovo", "+383", "XK"),
    CountryOption("Kuwait", "+965", "KW"),
    CountryOption("Kyrgyzstan", "+996", "KG"),
    CountryOption("Laos", "+856", "LA"),
    CountryOption("Latvia", "+371", "LV"),
    CountryOption("Lebanon", "+961", "LB"),
    CountryOption("Lesotho", "+266", "LS"),
    CountryOption("Liberia", "+231", "LR"),
    CountryOption("Libya", "+218", "LY"),
    CountryOption("Liechtenstein", "+423", "LI"),
    CountryOption("Lithuania", "+370", "LT"),
    CountryOption("Luxembourg", "+352", "LU"),
    CountryOption("Macau", "+853", "MO"),
    CountryOption("Madagascar", "+261", "MG"),
    CountryOption("Malawi", "+265", "MW"),
    CountryOption("Malaysia", "+60", "MY"),
    CountryOption("Maldives", "+960", "MV"),
    CountryOption("Mali", "+223", "ML"),
    CountryOption("Malta", "+356", "MT"),
    CountryOption("Marshall Islands", "+692", "MH"),
    CountryOption("Martinique", "+596", "MQ"),
    CountryOption("Mauritania", "+222", "MR"),
    CountryOption("Mauritius", "+230", "MU"),
    CountryOption("Mayotte", "+262", "YT"),
    CountryOption("Mexico", "+52", "MX"),
    CountryOption("Micronesia", "+691", "FM"),
    CountryOption("Moldova", "+373", "MD"),
    CountryOption("Monaco", "+377", "MC"),
    CountryOption("Mongolia", "+976", "MN"),
    CountryOption("Montenegro", "+382", "ME"),
    CountryOption("Montserrat", "+1664", "MS"),
    CountryOption("Morocco", "+212", "MA"),
    CountryOption("Mozambique", "+258", "MZ"),
    CountryOption("Myanmar", "+95", "MM"),
    CountryOption("Namibia", "+264", "NA"),
    CountryOption("Nauru", "+674", "NR"),
    CountryOption("Nepal", "+977", "NP"),
    CountryOption("Netherlands", "+31", "NL"),
    CountryOption("New Caledonia", "+687", "NC"),
    CountryOption("New Zealand", "+64", "NZ"),
    CountryOption("Nicaragua", "+505", "NI"),
    CountryOption("Niger", "+227", "NE"),
    CountryOption("Nigeria", "+234", "NG"),
    CountryOption("Niue", "+683", "NU"),
    CountryOption("Norfolk Island", "+672", "NF"),
    CountryOption("North Korea", "+850", "KP"),
    CountryOption("North Macedonia", "+389", "MK"),
    CountryOption("Northern Mariana Islands", "+1670", "MP"),
    CountryOption("Norway", "+47", "NO"),
    CountryOption("Oman", "+968", "OM"),
    CountryOption("Palau", "+680", "PW"),
    CountryOption("Palestine", "+970", "PS"),
    CountryOption("Panama", "+507", "PA"),
    CountryOption("Papua New Guinea", "+675", "PG"),
    CountryOption("Paraguay", "+595", "PY"),
    CountryOption("Peru", "+51", "PE"),
    CountryOption("Philippines", "+63", "PH"),
    CountryOption("Poland", "+48", "PL"),
    CountryOption("Portugal", "+351", "PT"),
    CountryOption("Puerto Rico", "+1787", "PR"),
    CountryOption("Qatar", "+974", "QA"),
    CountryOption("Republic of the Congo", "+242", "CG"),
    CountryOption("Reunion", "+262", "RE"),
    CountryOption("Romania", "+40", "RO"),
    CountryOption("Russia", "+7", "RU"),
    CountryOption("Rwanda", "+250", "RW"),
    CountryOption("Saint Barthelemy", "+590", "BL"),
    CountryOption("Saint Helena", "+290", "SH"),
    CountryOption("Saint Kitts and Nevis", "+1869", "KN"),
    CountryOption("Saint Lucia", "+1758", "LC"),
    CountryOption("Saint Martin", "+590", "MF"),
    CountryOption("Saint Pierre and Miquelon", "+508", "PM"),
    CountryOption("Saint Vincent and the Grenadines", "+1784", "VC"),
    CountryOption("Samoa", "+685", "WS"),
    CountryOption("San Marino", "+378", "SM"),
    CountryOption("Sao Tome and Principe", "+239", "ST"),
    CountryOption("Saudi Arabia", "+966", "SA"),
    CountryOption("Senegal", "+221", "SN"),
    CountryOption("Serbia", "+381", "RS"),
    CountryOption("Seychelles", "+248", "SC"),
    CountryOption("Sierra Leone", "+232", "SL"),
    CountryOption("Singapore", "+65", "SG"),
    CountryOption("Sint Maarten", "+1721", "SX"),
    CountryOption("Slovakia", "+421", "SK"),
    CountryOption("Slovenia", "+386", "SI"),
    CountryOption("Solomon Islands", "+677", "SB"),
    CountryOption("Somalia", "+252", "SO"),
    CountryOption("South Africa", "+27", "ZA"),
    CountryOption("South Korea", "+82", "KR"),
    CountryOption("South Sudan", "+211", "SS"),
    CountryOption("Spain", "+34", "ES"),
    CountryOption("Sri Lanka", "+94", "LK"),
    CountryOption("Sudan", "+249", "SD"),
    CountryOption("Suriname", "+597", "SR"),
    CountryOption("Sweden", "+46", "SE"),
    CountryOption("Switzerland", "+41", "CH"),
    CountryOption("Syria", "+963", "SY"),
    CountryOption("Taiwan", "+886", "TW"),
    CountryOption("Tajikistan", "+992", "TJ"),
    CountryOption("Tanzania", "+255", "TZ"),
    CountryOption("Thailand", "+66", "TH"),
    CountryOption("Togo", "+228", "TG"),
    CountryOption("Tokelau", "+690", "TK"),
    CountryOption("Tonga", "+676", "TO"),
    CountryOption("Trinidad and Tobago", "+1868", "TT"),
    CountryOption("Tunisia", "+216", "TN"),
    CountryOption("Turkey", "+90", "TR"),
    CountryOption("Turkmenistan", "+993", "TM"),
    CountryOption("Turks and Caicos Islands", "+1649", "TC"),
    CountryOption("Tuvalu", "+688", "TV"),
    CountryOption("U.S. Virgin Islands", "+1340", "VI"),
    CountryOption("Uganda", "+256", "UG"),
    CountryOption("Ukraine", "+380", "UA"),
    CountryOption("United Arab Emirates", "+971", "AE"),
    CountryOption("United Kingdom", "+44", "GB"),
    CountryOption("United States", "+1", "US"),
    CountryOption("Uruguay", "+598", "UY"),
    CountryOption("Uzbekistan", "+998", "UZ"),
    CountryOption("Vanuatu", "+678", "VU"),
    CountryOption("Vatican City", "+379", "VA"),
    CountryOption("Venezuela", "+58", "VE"),
    CountryOption("Vietnam", "+84", "VN"),
    CountryOption("Wallis and Futuna", "+681", "WF"),
    CountryOption("Western Sahara", "+212", "EH"),
    CountryOption("Yemen", "+967", "YE"),
    CountryOption("Zambia", "+260", "ZM"),
    CountryOption("Zimbabwe", "+263", "ZW")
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
    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) GLOBAL_COUNTRIES
        else GLOBAL_COUNTRIES.filter {
            it.name.lowercase().contains(q) ||
                it.dialCode.contains(q) ||
                it.dialCode.removePrefix("+").contains(q) ||
                it.iso.lowercase().contains(q)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Country & Phone Code") },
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
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.height(300.dp)) {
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
                                text = "${isoToFlagEmoji(c.iso)} ${c.name} (${c.iso})",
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
