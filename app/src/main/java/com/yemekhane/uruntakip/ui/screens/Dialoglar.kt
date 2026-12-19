package com.yemekhane.uruntakip.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.yemekhane.uruntakip.data.Depo
import com.yemekhane.uruntakip.data.Durum
import com.yemekhane.uruntakip.data.Parti
import com.yemekhane.uruntakip.data.Urun
import com.yemekhane.uruntakip.data.durumHesapla
import com.yemekhane.uruntakip.data.miktarOku
import com.yemekhane.uruntakip.data.miktarYaz
import com.yemekhane.uruntakip.data.tarihYaz

/** Yeni ürün ekleme ya da düzenleme. Düzenlemede stok alanları gizlenir. */
@Composable
fun UrunFormDialog(
    urun: Urun?,
    depolar: List<Depo>,
    gruplar: List<String>,
    varsayilanDepoId: String?,
    iptal: () -> Unit,
    kaydet: (ad: String, grup: String, birim: String, depoId: String, miktar: Double, miat: Long?) -> Unit,
) {
    var ad by remember { mutableStateOf(urun?.ad ?: "") }
    var grup by remember { mutableStateOf(urun?.grup ?: "") }
    var birim by remember { mutableStateOf(urun?.birim ?: "ADET") }
    var depoId by remember { mutableStateOf(urun?.depoId ?: varsayilanDepoId ?: depolar.firstOrNull()?.id) }
    var miktar by remember { mutableStateOf("") }
    var miat by remember { mutableStateOf<Long?>(null) }
    val gecerli = ad.isNotBlank() && depoId != null && birim.isNotBlank()

    AlertDialog(
        onDismissRequest = iptal,
        title = { Text(if (urun == null) "Yeni Ürün" else "Ürünü Düzenle") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (depolar.isEmpty()) {
                    Text("Önce Depolar sekmesinden bir depo ekleyin.", color = MaterialTheme.colorScheme.error)
                }
                SecimAlani(
                    etiket = "Depo",
                    deger = depolar.firstOrNull { it.id == depoId }?.ad ?: "",
                    secenekler = depolar.map { it.ad },
                    secildi = { s -> depoId = depolar.firstOrNull { it.ad == s }?.id },
                    leading = { Icon(Icons.Outlined.Warehouse, null) },
                )
                OutlinedTextField(
                    value = ad, onValueChange = { ad = it }, label = { Text("Ürün adı") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                SecimAlani(etiket = "Ürün grubu", deger = grup, secenekler = gruplar, secildi = { grup = it }, yazilabilir = true)
                SecimAlani(etiket = "Birim", deger = birim, secenekler = BIRIMLER, secildi = { birim = it.uppercase(java.util.Locale.forLanguageTag("tr-TR")) }, yazilabilir = true)
                if (urun == null) {
                    Text("İlk stok (isteğe bağlı)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
                    MiktarAlani("Miktar", miktar, { miktar = it }, sonEk = birim)
                    TarihAlani("Miat tarihi", miat, { miat = it })
                }
            }
        },
        confirmButton = {
            TextButton(enabled = gecerli, onClick = {
                kaydet(ad, grup, birim, depoId!!, miktarOku(miktar) ?: 0.0, miat)
            }) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = iptal) { Text("Vazgeç") } },
    )
}

@Composable
fun StokGirisDialog(urun: Urun, iptal: () -> Unit, kaydet: (miktar: Double, miat: Long?, aciklama: String) -> Unit) {
    var miktar by remember { mutableStateOf("") }
    var miat by remember { mutableStateOf<Long?>(null) }
    var aciklama by remember { mutableStateOf("") }
    val m = miktarOku(miktar)
    AlertDialog(
        onDismissRequest = iptal,
        title = { Text("Stok Girişi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(urun.ad, fontWeight = FontWeight.SemiBold)
                MiktarAlani("Gelen miktar", miktar, { miktar = it }, sonEk = urun.birim)
                TarihAlani("Miat tarihi", miat, { miat = it })
                OutlinedTextField(aciklama, { aciklama = it }, label = { Text("Açıklama (isteğe bağlı)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Aynı miat tarihli parti varsa miktar onun üstüne eklenir.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(enabled = m != null && m > 0, onClick = { kaydet(m!!, miat, aciklama) }) { Text("Ekle") } },
        dismissButton = { TextButton(onClick = iptal) { Text("Vazgeç") } },
    )
}

@Composable
fun StokDusDialog(
    urun: Urun,
    partiler: List<Parti>,
    bugun: Long,
    uyariGun: Int,
    baslangicParti: String? = null,
    iptal: () -> Unit,
    kaydet: (partiId: String?, miktar: Double, aciklama: String) -> Unit,
) {
    var secili by remember { mutableStateOf(baslangicParti) }
    var miktar by remember { mutableStateOf("") }
    var aciklama by remember { mutableStateOf("") }
    val sinir = if (secili == null) partiler.sumOf { it.miktar } else partiler.firstOrNull { it.id == secili }?.miktar ?: 0.0
    val m = miktarOku(miktar)
    val fazla = m != null && m > sinir + 1e-9
    AlertDialog(
        onDismissRequest = iptal,
        title = { Text("Stoktan Düş") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(urun.ad, fontWeight = FontWeight.SemiBold)
                Text("Hangi partiden?", style = MaterialTheme.typography.labelLarge)
                SecimSatiri(secili == null, { secili = null }) {
                    Column {
                        Text("Otomatik")
                        Text("Önce miadı en yakın olandan düşer · toplam ${miktarYaz(partiler.sumOf { it.miktar })} ${urun.birim}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                partiler.forEach { p ->
                    SecimSatiri(secili == p.id, { secili = p.id }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${miktarYaz(p.miktar)} ${urun.birim}")
                                Text("Miat: ${tarihYaz(p.miat)}", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val d = durumHesapla(p.miat, bugun, uyariGun)
                            if (d != Durum.UYGUN) DurumEtiketi(d)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                MiktarAlani("Düşülecek miktar", miktar, { miktar = it }, sonEk = urun.birim)
                if (fazla) Text("En fazla ${miktarYaz(sinir)} ${urun.birim} düşülebilir", color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { miktar = miktarYaz(sinir) }) { Text("Tümünü düş") }
                }
                OutlinedTextField(aciklama, { aciklama = it }, label = { Text("Açıklama (ör. mutfağa verildi)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = m != null && m > 0 && !fazla, onClick = { kaydet(secili, m!!, aciklama) }) { Text("Düş") }
        },
        dismissButton = { TextButton(onClick = iptal) { Text("Vazgeç") } },
    )
}

@Composable
private fun SecimSatiri(secili: Boolean, sec: () -> Unit, icerik: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = secili, onClick = sec).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = secili, onClick = sec)
        Column(Modifier.weight(1f)) { icerik() }
    }
}

@Composable
fun PartiDuzenleDialog(urun: Urun, parti: Parti, iptal: () -> Unit, kaydet: (miktar: Double, miat: Long?) -> Unit) {
    var miktar by remember { mutableStateOf(miktarYaz(parti.miktar)) }
    var miat by remember { mutableStateOf(parti.miat) }
    val m = miktarOku(miktar)
    AlertDialog(
        onDismissRequest = iptal,
        title = { Text("Partiyi Düzenle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(urun.ad, fontWeight = FontWeight.SemiBold)
                MiktarAlani("Miktar", miktar, { miktar = it }, sonEk = urun.birim)
                TarihAlani("Miat tarihi", miat, { miat = it })
                Text("Sayım farkı ya da yanlış girişleri düzeltmek içindir; geçmişe düzeltme olarak yazılır.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(enabled = m != null && m >= 0, onClick = { kaydet(m!!, miat) }) { Text("Kaydet") } },
        dismissButton = { TextButton(onClick = iptal) { Text("Vazgeç") } },
    )
}

@Composable
fun DepoAdDialog(depo: Depo?, iptal: () -> Unit, kaydet: (String) -> Unit) {
    var ad by remember { mutableStateOf(depo?.ad ?: "") }
    AlertDialog(
        onDismissRequest = iptal,
        title = { Text(if (depo == null) "Yeni Depo" else "Depoyu Yeniden Adlandır") },
        text = {
            OutlinedTextField(
                ad, { ad = it }, label = { Text("Depo adı") }, placeholder = { Text("ör. Bar Deposu, Soğuk Oda") },
                singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(enabled = ad.isNotBlank(), onClick = { kaydet(ad) }) { Text("Kaydet") } },
        dismissButton = { TextButton(onClick = iptal) { Text("Vazgeç") } },
    )
}

/** Depolar arası transfer: hedef depo, hangi partiden ve ne kadar. */
@Composable
fun TransferDialog(
    urun: Urun,
    kaynakDepo: String,
    depolar: List<Depo>,
    partiler: List<Parti>,
    bugun: Long,
    uyariGun: Int,
    iptal: () -> Unit,
    kaydet: (hedefDepoId: String, partiId: String?, miktar: Double, aciklama: String) -> Unit,
) {
    val hedefler = depolar.filter { it.id != urun.depoId }
    var hedef by remember { mutableStateOf<Depo?>(null) }
    var secili by remember { mutableStateOf<String?>(null) }
    var miktar by remember { mutableStateOf("") }
    var aciklama by remember { mutableStateOf("") }
    val toplam = partiler.sumOf { it.miktar }
    val sinir = if (secili == null) toplam else partiler.firstOrNull { it.id == secili }?.miktar ?: 0.0
    val m = miktarOku(miktar)
    val fazla = m != null && m > sinir + 1e-9
    AlertDialog(
        onDismissRequest = iptal,
        title = { Text("Depo Transferi") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(urun.ad, fontWeight = FontWeight.SemiBold)
                Text("Şu an: $kaynakDepo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (hedefler.isEmpty()) {
                    Text("Başka depo yok. Önce yöneticinin Depolar sekmesinden yeni depo eklemesi gerekir.",
                        color = MaterialTheme.colorScheme.error)
                } else {
                    SecimAlani(
                        etiket = "Hangi depoya?", deger = hedef?.ad ?: "", secenekler = hedefler.map { it.ad },
                        secildi = { s -> hedef = hedefler.firstOrNull { it.ad == s } },
                        leading = { Icon(Icons.Outlined.Warehouse, null) },
                    )
                }
                Text("Hangi partiden?", style = MaterialTheme.typography.labelLarge)
                SecimSatiri(secili == null, { secili = null }) {
                    Column {
                        Text("Otomatik")
                        Text("Önce miadı en yakın olandan · toplam ${miktarYaz(toplam)} ${urun.birim}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                partiler.forEach { p ->
                    SecimSatiri(secili == p.id, { secili = p.id }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${miktarYaz(p.miktar)} ${urun.birim}")
                                Text("Miat: ${tarihYaz(p.miat)}", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val d = durumHesapla(p.miat, bugun, uyariGun)
                            if (d != Durum.UYGUN) DurumEtiketi(d)
                        }
                    }
                }
                MiktarAlani("Aktarılacak miktar", miktar, { miktar = it }, sonEk = urun.birim)
                if (fazla) Text("En fazla ${miktarYaz(sinir)} ${urun.birim} aktarılabilir", color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { miktar = miktarYaz(sinir) }) { Text("Tümünü aktar") }
                OutlinedTextField(aciklama, { aciklama = it }, label = { Text("Açıklama (isteğe bağlı)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Miat tarihleri korunur. Hedef depoda bu ürün yoksa orada da açılır.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(
                enabled = hedef != null && m != null && m > 0 && !fazla,
                onClick = { kaydet(hedef!!.id, secili, m!!, aciklama) },
            ) { Text("Aktar") }
        },
        dismissButton = { TextButton(onClick = iptal) { Text("Vazgeç") } },
    )
}
