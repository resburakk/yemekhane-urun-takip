package com.yemekhane.uruntakip.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yemekhane.uruntakip.R
import com.yemekhane.uruntakip.data.BaslangicKaynak

@Composable
private fun Ust(alt: String) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(84.dp).background(Color.White, RoundedCornerShape(22.dp)), contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.logo), null, Modifier.size(78.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text("Ürün Takip", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary)
        Text(alt, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center)
    }
}

@Composable
fun YukleniyorEkrani() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Ust("Bağlanıyor…")
            Spacer(Modifier.height(20.dp))
            CircularProgressIndicator()
        }
    }
}

@Composable
fun AyarYokEkrani() {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).padding(24.dp),
        verticalArrangement = Arrangement.Center) {
        Ust("Bulut bağlantısı ayarlanmamış")
        Spacer(Modifier.height(20.dp))
        Text("Bu sürüm Firebase ayar dosyası (google-services.json) olmadan derlenmiş. Dosyayı GitHub deposundaki " +
            "app klasörüne yükleyip yeni APK'yı kurun.", textAlign = TextAlign.Center)
    }
}

@Composable
fun GirisEkrani(
    hata: String?,
    islemde: Boolean,
    kayitliAd: String,
    yerelUrun: Int,
    kur: (isletmeAdi: String, ad: String, kaynak: BaslangicKaynak) -> Unit,
    katil: (kod: String, ad: String, yoneticiKodu: String?) -> Unit,
) {
    var sekme by rememberSaveable { mutableIntStateOf(0) }
    var ad by rememberSaveable { mutableStateOf(kayitliAd) }
    var kod by rememberSaveable { mutableStateOf("") }
    var yoneticiMi by rememberSaveable { mutableStateOf(false) }
    var yoneticiKodu by rememberSaveable { mutableStateOf("") }
    var isletmeAdi by rememberSaveable { mutableStateOf("") }
    var kaynak by rememberSaveable { mutableStateOf(if (yerelUrun > 0) BaslangicKaynak.YEREL else BaslangicKaynak.BASLANGIC_LISTESI) }

    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).imePadding()
            .verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Ust("Depo ürünlerinin miat ve stok takibi.\nAynı işletmedeki tüm telefonlar ortak listeyi görür.")
        Spacer(Modifier.height(8.dp))
        val secenekler = listOf("İşletmeye katıl", "Yeni işletme kur")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            secenekler.forEachIndexed { i, s ->
                SegmentedButton(selected = sekme == i, onClick = { sekme = i },
                    shape = SegmentedButtonDefaults.itemShape(i, secenekler.size)) { Text(s) }
            }
        }
        OutlinedTextField(
            ad, { ad = it }, label = { Text("Adınız soyadınız") }, singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            supportingText = { Text("Stok hareketlerinde bu ad görünür") },
            modifier = Modifier.fillMaxWidth(),
        )
        if (sekme == 0) {
            OutlinedTextField(
                kod, { y -> kod = y.uppercase().filter { it.isLetterOrDigit() }.take(6) },
                label = { Text("İşletme kodu") }, placeholder = { Text("ör. K7M2PA") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                supportingText = { Text("Kodu yöneticiden alın") },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Yönetici olarak katıl", fontWeight = FontWeight.SemiBold)
                    Text("Yönetici kodunu biliyorsanız", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(yoneticiMi, { yoneticiMi = it })
            }
            if (yoneticiMi) {
                OutlinedTextField(
                    yoneticiKodu, { y -> yoneticiKodu = y.filter { it.isDigit() }.take(6) },
                    label = { Text("Yönetici kodu (6 rakam)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Button(
                onClick = { katil(kod, ad, if (yoneticiMi) yoneticiKodu else null) },
                enabled = !islemde && ad.isNotBlank() && kod.length == 6 && (!yoneticiMi || yoneticiKodu.length == 6),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) { Text("Katıl") }
        } else {
            OutlinedTextField(
                isletmeAdi, { isletmeAdi = it }, label = { Text("İşletme / tesis adı") },
                placeholder = { Text("ör. İzmir Yemekhane") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Başlangıç listesi", style = MaterialTheme.typography.labelLarge)
            if (yerelUrun > 0) {
                KaynakSatiri(kaynak == BaslangicKaynak.YEREL, "Bu telefondaki listeyi aktar",
                    "$yerelUrun ürün, partileri ve geçmişiyle buluta yüklenir") { kaynak = BaslangicKaynak.YEREL }
            }
            KaynakSatiri(kaynak == BaslangicKaynak.BASLANGIC_LISTESI, "Excel'deki hazır liste",
                "GRUPLU TAKİP listesindeki ürünler \"Ana Depo\"ya yüklenir") { kaynak = BaslangicKaynak.BASLANGIC_LISTESI }
            KaynakSatiri(kaynak == BaslangicKaynak.BOS, "Boş başla", "Sadece \"Ana Depo\" açılır") { kaynak = BaslangicKaynak.BOS }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Text("Kurduğunuz işletmenin yöneticisi siz olursunuz. Size bir işletme kodu ve bir yönetici kodu verilir; " +
                    "işletme kodunu çalışanlarla paylaşın, yönetici kodunu saklayın.",
                    Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Button(
                onClick = { kur(isletmeAdi, ad, kaynak) },
                enabled = !islemde && ad.isNotBlank() && isletmeAdi.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) { Text("İşletmeyi kur") }
        }
        if (islemde) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator() }
        hata?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        Text("İnternet bağlantısı gerekir. Sonrasında internet kesilse de uygulama çalışır, değişiklikler bağlantı gelince gönderilir.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun KaynakSatiri(secili: Boolean, baslik: String, alt: String, sec: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(secili, onClick = sec), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(secili, onClick = sec)
        Column(Modifier.weight(1f)) {
            Text(baslik, fontWeight = FontWeight.SemiBold)
            Text(alt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
