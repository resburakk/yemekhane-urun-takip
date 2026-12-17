package com.yemekhane.uruntakip.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yemekhane.uruntakip.data.Depo
import com.yemekhane.uruntakip.data.UrunOzet
import com.yemekhane.uruntakip.ui.theme.TuruncuKoyu
import com.yemekhane.uruntakip.ui.theme.Yesil

@Composable
fun DepolarEkrani(
    depolar: List<Depo>,
    ozetler: List<UrunOzet>,
    depoAc: (String) -> Unit,
    ekle: (String) -> Unit,
    adDegistir: (Depo, String) -> Unit,
    sil: (Depo, String?) -> Unit,
    yonetici: Boolean,
) {
    var yeni by remember { mutableStateOf(false) }
    var duzenlenen by remember { mutableStateOf<Depo?>(null) }
    var silinecek by remember { mutableStateOf<Depo?>(null) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text("Depolar", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(if (yonetici) "Ürün eklerken bu depolardan birini seçersiniz. Depoya dokununca içindeki ürünler açılır." else "Depoya dokununca içindeki ürünler açılır.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            }
            if (depolar.isEmpty()) item { BosDurum("Depo yok", "Sağ alttaki düğmeyle ilk deponuzu ekleyin.") }
            items(depolar, key = { it.id }) { d ->
                val ds = ozetler.filter { it.urun.depoId == d.id }
                val uyari = ds.count { it.durum.uyari }
                val stoklu = ds.count { it.partiler.isNotEmpty() }
                var menu by remember { mutableStateOf(false) }
                Card(
                    Modifier.fillMaxWidth().clickable { depoAc(d.id) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = CardDefaults.outlinedCardBorder(),
                ) {
                    Row(Modifier.padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Warehouse, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d.ad, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("${ds.size} ürün · $stoklu stokta", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            if (uyari > 0) Rozet("$uyari ürün dikkat istiyor", TuruncuKoyu) else Rozet("Sorun yok", Yesil)
                        }
                        if (yonetici) Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "Depo işlemleri") }
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem(text = { Text("Yeniden adlandır") }, leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                    onClick = { menu = false; duzenlenen = d })
                                DropdownMenuItem(text = { Text("Depoyu sil", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = { menu = false; silinecek = d })
                            }
                        }
                    }
                }
            }
        }
        if (yonetici) ExtendedFloatingActionButton(
            onClick = { yeni = true },
            icon = { Icon(Icons.Outlined.Add, null) },
            text = { Text("Depo Ekle") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }

    if (yeni) DepoAdDialog(null, iptal = { yeni = false }) { ekle(it); yeni = false }
    duzenlenen?.let { d -> DepoAdDialog(d, iptal = { duzenlenen = null }) { adDegistir(d, it); duzenlenen = null } }
    silinecek?.let { d ->
        val sayi = ozetler.count { it.urun.depoId == d.id }
        if (sayi == 0) {
            OnayDialog("Depoyu sil", "\"${d.ad}\" deposu silinecek.", "Sil", iptal = { silinecek = null }) {
                sil(d, null); silinecek = null
            }
        } else {
            DepoSilDialog(d, sayi, depolar.filter { it.id != d.id }, iptal = { silinecek = null }) { hedef ->
                sil(d, hedef); silinecek = null
            }
        }
    }
}

/** İçinde ürün olan depo silinirken ürünler başka depoya taşınır ya da ürünlerle birlikte silinir. */
@Composable
private fun DepoSilDialog(depo: Depo, sayi: Int, digerleri: List<Depo>, iptal: () -> Unit, sil: (String?) -> Unit) {
    var hedef by remember { mutableStateOf(digerleri.firstOrNull()) }
    var hepsiniSil by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = iptal,
        title = { Text("Depoyu sil") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("\"${depo.ad}\" deposunda $sayi ürün var.")
                if (digerleri.isNotEmpty() && !hepsiniSil) {
                    SecimAlani("Ürünleri şu depoya taşı", hedef?.ad ?: "", digerleri.map { it.ad },
                        { s -> hedef = digerleri.firstOrNull { it.ad == s } })
                }
                if (hepsiniSil || digerleri.isEmpty()) {
                    Text("Ürünler de partileri ve geçmişiyle birlikte silinecek.", color = MaterialTheme.colorScheme.error)
                }
                if (digerleri.isNotEmpty()) {
                    TextButton(onClick = { hepsiniSil = !hepsiniSil }) {
                        Text(if (hepsiniSil) "Taşımayı seç" else "Taşımadan ürünlerle birlikte sil")
                    }
                }
            }
        },
        confirmButton = {
            val tasi = !hepsiniSil && hedef != null
            TextButton(onClick = { sil(if (tasi) hedef!!.id else null) }) {
                Text(if (tasi) "Taşı ve sil" else "Hepsini sil", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = iptal) { Text("Vazgeç") } },
    )
}
