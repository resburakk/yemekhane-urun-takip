package com.yemekhane.uruntakip.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yemekhane.uruntakip.data.AktarmaModu
import com.yemekhane.uruntakip.data.Ayarlar
import com.yemekhane.uruntakip.data.Depo
import com.yemekhane.uruntakip.data.ExcelPlan
import com.yemekhane.uruntakip.data.Oturum
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.OutlinedTextField
import com.yemekhane.uruntakip.ui.theme.Turuncu
import com.yemekhane.uruntakip.ui.theme.Yesil

@Composable
fun AyarlarEkrani(
    oturum: Oturum,
    kullaniciSayisi: Int,
    kullanicilarAc: () -> Unit,
    adDegistir: (String) -> Unit,
    cikisYap: () -> Unit,
    ayarlar: Ayarlar,
    surum: String,
    kaydet: (Ayarlar) -> Unit,
    dosyaAdi: (String) -> String,
    excelOku: (Uri) -> Unit,
    excelKaydet: (Uri) -> Unit,
    excelPaylas: () -> Unit,
    yedekAl: (Uri) -> Unit,
    yedekPaylas: () -> Unit,
    yedekYukle: (Uri) -> Unit,
) {
    val excelSec = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(excelOku) }
    val excelOlustur = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { it?.let(excelKaydet) }
    val yedekOlustur = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(yedekAl) }
    val yedekSec = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(yedekYukle) }
    var geriYukleOnay by remember { mutableStateOf(false) }
    var cikisOnay by remember { mutableStateOf(false) }
    var adDuzenle by remember { mutableStateOf(false) }
    val yonetici = oturum.yonetici

    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text("Ayarlar", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        BolumBasligi("İşletme")
        Grup {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text(oturum.isletmeAdi, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("İşletme kodu: ${oturum.katilmaKodu}", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(oturum.ad, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    if (yonetici) Rozet("Yönetici", Turuncu) else Rozet("Kullanıcı", Yesil)
                }
            }
            Ayrac()
            Satir(Icons.Outlined.Badge, "Adımı değiştir", "Hareketlerde görünen ad", Turuncu) { adDuzenle = true }
            if (yonetici) {
                Ayrac()
                Satir(Icons.Outlined.Group, "Kullanıcılar ve yetkiler", "$kullaniciSayisi kişi · kod paylaş, yönetici yap, çıkar", Turuncu, kullanicilarAc)
            }
            Ayrac()
            Satir(Icons.AutoMirrored.Outlined.Logout, "Bu telefonda çıkış yap", "Başka bir işletme koduyla girmek için", MaterialTheme.colorScheme.error) {
                cikisOnay = true
            }
        }

        BolumBasligi("Excel")
        Grup {
            if (yonetici) {
                Satir(Icons.Outlined.FileUpload, "Excel'den içe aktar", "Ürün listesini .xlsx dosyasından yükle", Yesil) {
                    excelSec.launch(arrayOf(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/vnd.ms-excel", "application/octet-stream",
                    ))
                }
                Ayrac()
            }
            Satir(Icons.Outlined.FileDownload, "Excel olarak kaydet", "Telefona .xlsx dosyası kaydeder", Turuncu) {
                excelOlustur.launch(dosyaAdi("xlsx"))
            }
            Ayrac()
            Satir(Icons.Outlined.Share, "Excel'i paylaş", "WhatsApp, e-posta ya da Drive ile gönder", Turuncu, excelPaylas)
        }

        BolumBasligi("Yedekleme")
        Grup {
            Satir(Icons.Outlined.Backup, "Telefona yedek al", "Depolar, ürünler, partiler ve geçmiş tek dosyada", Yesil) {
                yedekOlustur.launch("Urun_Takip_Yedek_${java.time.LocalDate.now()}.json")
            }
            Ayrac()
            Satir(Icons.Outlined.Share, "Yedeği paylaş", "Yedeği Drive'a ya da başka bir yere gönder", Turuncu, yedekPaylas)
            if (yonetici) {
                Ayrac()
                Satir(Icons.Outlined.Restore, "Yedekten geri yükle", "Ortak listenin yerine yedektekini koyar", MaterialTheme.colorScheme.error) {
                    geriYukleOnay = true
                }
            }
        }

        BolumBasligi("Miat uyarısı")
        Grup {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Notifications, null, tint = Turuncu)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Yaklaşıyor sayılsın", fontWeight = FontWeight.SemiBold)
                    Text("Miadına ${ayarlar.uyariGun} gün ya da daha az kalanlar", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { if (ayarlar.uyariGun > 4) kaydet(ayarlar.copy(uyariGun = ayarlar.uyariGun - 1)) }) {
                    Text("−", style = MaterialTheme.typography.titleLarge)
                }
                Text("${ayarlar.uyariGun}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = { if (ayarlar.uyariGun < 90) kaydet(ayarlar.copy(uyariGun = ayarlar.uyariGun + 1)) }) {
                    Text("+", style = MaterialTheme.typography.titleLarge)
                }
            }
        }

        BolumBasligi("Görünüm")
        Grup {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Palette, null, tint = Turuncu)
                    Spacer(Modifier.width(14.dp))
                    Text("Tema", fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(10.dp))
                val secenekler = listOf("Telefona göre", "Açık", "Koyu")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    secenekler.forEachIndexed { i, s ->
                        SegmentedButton(
                            selected = ayarlar.tema == i, onClick = { kaydet(ayarlar.copy(tema = i)) },
                            shape = SegmentedButtonDefaults.itemShape(i, secenekler.size),
                        ) { Text(s) }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Ürün Takip · sürüm $surum", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(24.dp))
    }

    if (geriYukleOnay) {
        OnayDialog(
            "Yedekten geri yükle",
            "Tüm telefonlardaki ortak depolar, ürünler ve geçmiş silinip seçeceğiniz yedekteki veriler yüklenecek. Emin değilseniz önce yedek alın.",
            "Yedek seç", iptal = { geriYukleOnay = false },
        ) {
            geriYukleOnay = false
            yedekSec.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
        }
    }
    if (cikisOnay) {
        OnayDialog("Çıkış yap", "Bu telefon işletmeden çıkış yapacak. Veriler silinmez; işletme koduyla yeniden girebilirsiniz." +
            if (yonetici) " Yönetici olarak dönmek için yönetici kodu gerekir." else "", "Çıkış yap",
            iptal = { cikisOnay = false }) { cikisOnay = false; cikisYap() }
    }
    if (adDuzenle) AdDialog(oturum.ad, iptal = { adDuzenle = false }) { adDegistir(it); adDuzenle = false }
}

@Composable
private fun AdDialog(ad: String, iptal: () -> Unit, kaydet: (String) -> Unit) {
    var yeni by remember { mutableStateOf(ad) }
    AlertDialog(
        onDismissRequest = iptal,
        title = { Text("Adınız") },
        text = { OutlinedTextField(yeni, { yeni = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(enabled = yeni.isNotBlank(), onClick = { kaydet(yeni) }) { Text("Kaydet") } },
        dismissButton = { TextButton(onClick = iptal) { Text("Vazgeç") } },
    )
}

@Composable
private fun Grup(icerik: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = CardDefaults.outlinedCardBorder()) { Column { icerik() } }
}

@Composable
private fun Ayrac() = HorizontalDivider(Modifier.padding(start = 52.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun Satir(ikon: ImageVector, baslik: String, alt: String, renk: Color, tikla: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = tikla).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(ikon, null, tint = renk)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(baslik, fontWeight = FontWeight.SemiBold)
            Text(alt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Excel okunduktan sonra özet gösterir ve nasıl aktarılacağını sorar. */
@Composable
fun ExcelOnayDialog(plan: ExcelPlan, depolar: List<Depo>, iptal: () -> Unit, uygula: (AktarmaModu, String?) -> Unit) {
    var mod by remember { mutableStateOf(AktarmaModu.EKLE) }
    var depo by remember { mutableStateOf(depolar.firstOrNull()) }
    AlertDialog(
        onDismissRequest = iptal,
        title = { Text("Excel'den aktar") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(plan.dosyaAdi, fontWeight = FontWeight.SemiBold)
                Text("${plan.satirlar.size} satır · ${plan.urunSayisi} farklı ürün" +
                    (if (plan.miatsiz > 0) " · ${plan.miatsiz} satırda miat yok" else ""))
                if (plan.depoAdlari.isNotEmpty()) {
                    Text("Dosyadaki depolar: ${plan.depoAdlari.joinToString(", ")}. Olmayanlar otomatik eklenir.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (plan.deposuzVar && depolar.isNotEmpty()) {
                    SecimAlani(
                        etiket = if (plan.depoAdlari.isEmpty()) "Ürünler hangi depoya?" else "Deposu yazmayanlar hangi depoya?",
                        deger = depo?.ad ?: "", secenekler = depolar.map { it.ad },
                        secildi = { s -> depo = depolar.firstOrNull { it.ad == s } },
                        leading = { Icon(Icons.Outlined.Warehouse, null) },
                    )
                }
                ModSatiri(mod == AktarmaModu.EKLE, "Mevcut listeye ekle", "Aynı ürün varsa miktarlar üstüne eklenir") { mod = AktarmaModu.EKLE }
                ModSatiri(mod == AktarmaModu.DEGISTIR, "Listeyi Excel ile değiştir",
                    "Tüm telefonlarda ürünler ve geçmiş silinir, Excel'deki liste yüklenir. Depolar kalır.") { mod = AktarmaModu.DEGISTIR }
            }
        },
        confirmButton = {
            TextButton(onClick = { uygula(mod, depo?.id) }) {
                Text("Aktar", color = if (mod == AktarmaModu.DEGISTIR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = iptal) { Text("Vazgeç") } },
    )
}

@Composable
private fun ModSatiri(secili: Boolean, baslik: String, alt: String, sec: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(secili, onClick = sec), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(secili, onClick = sec)
        Column(Modifier.weight(1f)) {
            Text(baslik, fontWeight = FontWeight.SemiBold)
            Text(alt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
