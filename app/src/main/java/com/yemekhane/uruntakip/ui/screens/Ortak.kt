package com.yemekhane.uruntakip.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yemekhane.uruntakip.data.Durum
import com.yemekhane.uruntakip.data.tarihYaz
import com.yemekhane.uruntakip.ui.theme.durumRengi

@Composable
fun DurumEtiketi(d: Durum, modifier: Modifier = Modifier, metin: String = d.etiket) {
    val renk = durumRengi(d)
    Row(
        modifier
            .background(renk.copy(alpha = 0.14f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).background(renk, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(metin, style = MaterialTheme.typography.labelMedium, color = renk, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun BolumBasligi(metin: String, modifier: Modifier = Modifier, sag: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(metin, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        sag?.invoke()
    }
}

@Composable
fun Rozet(metin: String, renk: Color, modifier: Modifier = Modifier) {
    Text(
        metin,
        modifier.background(renk.copy(alpha = 0.12f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
        color = renk, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
    )
}

@Composable
fun OnayDialog(baslik: String, metin: String, onayMetni: String, tehlikeli: Boolean = true, iptal: () -> Unit, onay: () -> Unit) {
    AlertDialog(
        onDismissRequest = iptal,
        title = { Text(baslik) },
        text = { Text(metin) },
        confirmButton = {
            TextButton(onClick = onay) {
                Text(onayMetni, color = if (tehlikeli) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = iptal) { Text("Vazgeç") } },
    )
}

/** Tarih alanı: dokununca takvim açılır, çarpıyla temizlenir. gun: 1970'ten gün sayısı. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TarihAlani(etiket: String, gun: Long?, degisti: (Long?) -> Unit, modifier: Modifier = Modifier) {
    var acik by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = if (gun == null) "" else tarihYaz(gun),
            onValueChange = {},
            readOnly = true,
            label = { Text(etiket) },
            placeholder = { Text("Miat yok") },
            leadingIcon = { Icon(Icons.Outlined.CalendarMonth, null) },
            trailingIcon = {
                if (gun != null) IconButton(onClick = { degisti(null) }) { Icon(Icons.Outlined.Close, "Temizle") }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        // Metin alanının üstüne tıklanabilir katman (çarp düğmesi hariç).
        Box(Modifier.matchParentSize().padding(end = if (gun != null) 52.dp else 0.dp).clickable { acik = true })
    }
    if (acik) {
        val durum = rememberDatePickerState(initialSelectedDateMillis = (gun ?: com.yemekhane.uruntakip.data.bugunGun()) * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { acik = false },
            confirmButton = {
                TextButton(onClick = {
                    durum.selectedDateMillis?.let { degisti(it / 86_400_000L) }
                    acik = false
                }) { Text("Tamam") }
            },
            dismissButton = { TextButton(onClick = { acik = false }) { Text("Vazgeç") } },
        ) { DatePicker(state = durum, showModeToggle = true) }
    }
}

@Composable
fun MiktarAlani(etiket: String, deger: String, degisti: (String) -> Unit, modifier: Modifier = Modifier, sonEk: String? = null) {
    OutlinedTextField(
        value = deger,
        onValueChange = { y -> degisti(y.filter { it.isDigit() || it == ',' || it == '.' }) },
        label = { Text(etiket) },
        suffix = sonEk?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
    )
}

/** Listeden seçim (isteğe bağlı olarak elle de yazılabilir). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecimAlani(
    etiket: String,
    deger: String,
    secenekler: List<String>,
    secildi: (String) -> Unit,
    modifier: Modifier = Modifier,
    yazilabilir: Boolean = false,
    leading: @Composable (() -> Unit)? = null,
) {
    var acik by remember { mutableStateOf(false) }
    val gosterilen = if (yazilabilir && deger.isNotBlank())
        secenekler.filter { it.contains(deger, ignoreCase = true) && !it.equals(deger, ignoreCase = true) }
    else secenekler
    ExposedDropdownMenuBox(expanded = acik, onExpandedChange = { acik = it }, modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = deger,
            onValueChange = { if (yazilabilir) { secildi(it); acik = true } },
            readOnly = !yazilabilir,
            label = { Text(etiket) },
            leadingIcon = leading,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = acik) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(if (yazilabilir) MenuAnchorType.PrimaryEditable else MenuAnchorType.PrimaryNotEditable),
        )
        if (gosterilen.isNotEmpty()) {
            ExposedDropdownMenu(expanded = acik, onDismissRequest = { acik = false }) {
                gosterilen.forEach { s ->
                    DropdownMenuItem(text = { Text(s) }, onClick = { secildi(s); acik = false })
                }
            }
        }
    }
}

@Composable
fun BosDurum(baslik: String, metin: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(baslik, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(metin, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

val BIRIMLER = listOf("ADET", "KG", "LİTRE", "TEK", "PAKET", "KOLİ", "KASA", "GRAM", "ML")
