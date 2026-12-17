package com.yemekhane.uruntakip.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yemekhane.uruntakip.data.Kullanici
import com.yemekhane.uruntakip.data.Oturum
import com.yemekhane.uruntakip.data.sadele
import com.yemekhane.uruntakip.ui.theme.Turuncu
import com.yemekhane.uruntakip.ui.theme.Yesil
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KullanicilarEkrani(
    oturum: Oturum,
    kullanicilar: List<Kullanici>,
    geri: () -> Unit,
    yoneticiKodunuGetir: suspend () -> String?,
    rolDegistir: (Kullanici, Boolean) -> Unit,
    cikar: (Kullanici) -> Unit,
    koduDegistir: () -> Unit,
) {
    val ctx = LocalContext.current
    val kapsam = rememberCoroutineScope()
    var yoneticiKodu by remember { mutableStateOf<String?>(null) }
    var cikarilacak by remember { mutableStateOf<Kullanici?>(null) }
    var kodOnay by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kullanıcılar ve Yetkiler") },
                navigationIcon = { IconButton(onClick = geri) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Geri") } },
            )
        },
    ) { ic ->
        LazyColumn(
            Modifier.fillMaxSize().padding(ic),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("İşletme kodu", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(oturum.katilmaKodu, fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                val i = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT,
                                        "Ürün Takip uygulamasında \"${oturum.isletmeAdi}\" işletmesine katılmak için işletme kodu: ${oturum.katilmaKodu}")
                                }
                                ctx.startActivity(Intent.createChooser(i, "Kodu paylaş"))
                            }) { Icon(Icons.Outlined.Share, "Paylaş", tint = MaterialTheme.colorScheme.primary) }
                        }
                        Text("Çalışanlar bu kodla katılır ve kullanıcı olur: ürünleri görür, stok girişi ve stoktan düşme yapar.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        TextButton(onClick = { kodOnay = true }, contentPadding = PaddingValues(0.dp)) {
                            Icon(Icons.Outlined.Autorenew, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("İşletme kodunu değiştir")
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Yönetici kodu", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(yoneticiKodu ?: "••••••", fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
                                modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onPrimaryContainer)
                            TextButton(onClick = {
                                if (yoneticiKodu != null) yoneticiKodu = null
                                else kapsam.launch { yoneticiKodu = yoneticiKodunuGetir() ?: "alınamadı" }
                            }) { Text(if (yoneticiKodu == null) "Göster" else "Gizle") }
                        }
                        Text("Telefonu değiştirirseniz ya da uygulamayı silip kurarsanız yönetici olarak geri dönmek için gerekir. Kimseyle paylaşmayın.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                BolumBasligi("Kullanıcılar (${kullanicilar.size})")
                Text("Anahtarı açtığınız kişi yönetici olur: depo ve ürün ekleme, düzenleme, silme, Excel'den aktarma ve yedek yükleme yapabilir.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
            }
            items(kullanicilar.sortedWith(compareBy({ !it.yonetici }, { sadele(it.ad) })), key = { it.uid }) { k ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = CardDefaults.outlinedCardBorder()) {
                    Row(Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(k.ad + if (k.uid == oturum.uid) " (siz)" else "", fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            if (k.yonetici) Rozet("Yönetici", Turuncu) else Rozet("Kullanıcı", Yesil)
                        }
                        Switch(checked = k.yonetici, onCheckedChange = { rolDegistir(k, it) })
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = { cikarilacak = k }, enabled = k.uid != oturum.uid) {
                            Icon(Icons.Outlined.PersonRemove, "Çıkar",
                                tint = if (k.uid != oturum.uid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }
    }
    cikarilacak?.let { k ->
        OnayDialog("Kullanıcıyı çıkar",
            "${k.ad} işletmeden çıkarılacak ve listeyi göremeyecek. Kodu bildiği için yeniden katılmasını istemiyorsanız ardından işletme kodunu değiştirin.",
            "Çıkar", iptal = { cikarilacak = null }) { cikar(k); cikarilacak = null }
    }
    if (kodOnay) {
        OnayDialog("İşletme kodunu değiştir",
            "Yeni bir kod üretilecek ve ${oturum.katilmaKodu} kodu artık çalışmayacak. Şu an kayıtlı telefonlar etkilenmez; " +
                "yeni katılacaklara yeni kodu vermeniz gerekir. İnternet bağlantısı gerekir.",
            "Değiştir", tehlikeli = false, iptal = { kodOnay = false }) { kodOnay = false; koduDegistir() }
    }
}
