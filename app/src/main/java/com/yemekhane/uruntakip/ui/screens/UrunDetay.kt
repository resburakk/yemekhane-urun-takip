package com.yemekhane.uruntakip.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yemekhane.uruntakip.data.Depo
import com.yemekhane.uruntakip.data.Hareket
import com.yemekhane.uruntakip.data.HareketTip
import com.yemekhane.uruntakip.data.Parti
import com.yemekhane.uruntakip.data.Urun
import com.yemekhane.uruntakip.data.UrunOzet
import com.yemekhane.uruntakip.data.durumHesapla
import com.yemekhane.uruntakip.data.kalanYaz
import com.yemekhane.uruntakip.data.miktarYaz
import com.yemekhane.uruntakip.data.tarihYaz
import com.yemekhane.uruntakip.ui.theme.Gri
import com.yemekhane.uruntakip.ui.theme.Kirmizi
import com.yemekhane.uruntakip.ui.theme.Turuncu
import com.yemekhane.uruntakip.ui.theme.Yesil
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val ZAMAN = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UrunDetay(
    ozet: UrunOzet?,
    depolar: List<Depo>,
    gruplar: List<String>,
    hareketler: List<Hareket>,
    bugun: Long,
    uyariGun: Int,
    geri: () -> Unit,
    urunGuncelle: (Urun) -> Unit,
    urunSil: () -> Unit,
    stokGirisi: (Double, Long?, String) -> Unit,
    stokDus: (String?, Double, String) -> Unit,
    partiDuzenle: (Parti, Double, Long?) -> Unit,
    partiSil: (Parti) -> Unit,
    transfer: (hedefDepoId: String, partiId: String?, miktar: Double, aciklama: String) -> Unit,
    yonetici: Boolean,
) {
    var duzenle by remember { mutableStateOf(false) }
    var silOnay by remember { mutableStateOf(false) }
    var giris by remember { mutableStateOf(false) }
    var dus by remember { mutableStateOf<String?>(null) }
    var dusAcik by remember { mutableStateOf(false) }
    var partiDuz by remember { mutableStateOf<Parti?>(null) }
    var partiSilOnay by remember { mutableStateOf<Parti?>(null) }
    var menu by remember { mutableStateOf(false) }
    var transferAcik by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ürün Detayı") },
                navigationIcon = { IconButton(onClick = geri) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Geri") } },
                actions = {
                    if (ozet != null && yonetici) {
                        IconButton(onClick = { duzenle = true }) { Icon(Icons.Outlined.Edit, "Düzenle") }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "Diğer") }
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Ürünü sil", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = { menu = false; silOnay = true },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { ic ->
        if (ozet == null) {
            BosDurum("Ürün bulunamadı", "Bu ürün silinmiş olabilir.", Modifier.padding(ic))
            return@Scaffold
        }
        val u = ozet.urun
        LazyColumn(
            Modifier.fillMaxSize().padding(ic),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        ) {
            item {
                Text(u.ad, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(u.grup, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                // Depo bilgisi belirgin dursun.
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Warehouse, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Depo", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(ozet.depo?.ad ?: "Depo seçilmemiş", style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BilgiKutusu("Toplam stok", "${miktarYaz(ozet.toplam)} ${u.birim}", Modifier.weight(1f))
                    BilgiKutusu("En yakın miat", tarihYaz(ozet.enYakinMiat), Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { giris = true }, modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Yesil, contentColor = Color.White),
                    ) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(6.dp)); Text("Stok Girişi") }
                    Button(
                        onClick = { dus = null; dusAcik = true }, enabled = ozet.partiler.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Turuncu, contentColor = Color.White),
                    ) { Icon(Icons.Outlined.Remove, null); Spacer(Modifier.width(6.dp)); Text("Stoktan Düş") }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { transferAcik = true }, enabled = ozet.partiler.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Icon(Icons.Outlined.SwapHoriz, null); Spacer(Modifier.width(6.dp)); Text("Depo Transferi") }
                BolumBasligi("Partiler (miat tarihine göre)")
                if (ozet.partiler.isEmpty()) {
                    Text("Stokta bu üründen yok. Stok Girişi ile ekleyebilirsiniz.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            }
            items(ozet.partiler, key = { it.id }) { p ->
                PartiKarti(p, u, bugun, uyariGun, yonetici,
                    dus = { dus = p.id; dusAcik = true },
                    duzenle = { partiDuz = p },
                    sil = { partiSilOnay = p })
                Spacer(Modifier.height(8.dp))
            }
            item { BolumBasligi("Hareket Geçmişi") }
            if (hareketler.isEmpty()) {
                item { Text("Henüz hareket yok.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(hareketler.take(100), key = { "h" + it.id }) { h ->
                HareketSatiri(h, u.birim)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        if (duzenle) {
            UrunFormDialog(u, depolar, gruplar, u.depoId, iptal = { duzenle = false }) { ad, grup, birim, depoId, _, _ ->
                urunGuncelle(u.copy(ad = ad, grup = grup, birim = birim, depoId = depoId)); duzenle = false
            }
        }
        if (silOnay) {
            OnayDialog("Ürünü sil", "\"${u.ad}\" ürünü, tüm partileri ve hareket geçmişiyle birlikte silinecek.", "Sil",
                iptal = { silOnay = false }) { silOnay = false; urunSil() }
        }
        if (giris) {
            StokGirisDialog(u, iptal = { giris = false }) { m, miat, a -> stokGirisi(m, miat, a); giris = false }
        }
        if (dusAcik) {
            StokDusDialog(u, ozet.partiler, bugun, uyariGun, dus, iptal = { dusAcik = false }) { pid, m, a ->
                stokDus(pid, m, a); dusAcik = false
            }
        }
        if (transferAcik) {
            TransferDialog(u, ozet.depo?.ad ?: "Depo yok", depolar, ozet.partiler, bugun, uyariGun,
                iptal = { transferAcik = false }) { hedef, pid, m, a -> transfer(hedef, pid, m, a); transferAcik = false }
        }
        partiDuz?.let { p ->
            PartiDuzenleDialog(u, p, iptal = { partiDuz = null }) { m, miat -> partiDuzenle(p, m, miat); partiDuz = null }
        }
        partiSilOnay?.let { p ->
            OnayDialog("Partiyi sil", "${miktarYaz(p.miktar)} ${u.birim} (miat ${tarihYaz(p.miat)}) stoktan kaldırılacak.", "Sil",
                iptal = { partiSilOnay = null }) { partiSil(p); partiSilOnay = null }
        }
    }
}

@Composable
private fun BilgiKutusu(baslik: String, deger: String, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(12.dp)) {
            Text(baslik, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(deger, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PartiKarti(p: Parti, u: Urun, bugun: Long, uyariGun: Int, yonetici: Boolean, dus: () -> Unit, duzenle: () -> Unit, sil: () -> Unit) {
    val d = durumHesapla(p.miat, bugun, uyariGun)
    var menu by remember { mutableStateOf(false) }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${miktarYaz(p.miktar)} ${u.birim}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Miat: ${tarihYaz(p.miat)}", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                DurumEtiketi(d, metin = if (p.miat == null) d.etiket else "${d.etiket} · ${kalanYaz(p.miat, bugun)}")
            }
            TextButton(onClick = dus) { Text("Düş") }
            if (yonetici) Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "Parti işlemleri") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Düzenle (sayım/düzeltme)") }, leadingIcon = { Icon(Icons.Outlined.Tune, null) },
                        onClick = { menu = false; duzenle() })
                    DropdownMenuItem(text = { Text("Partiyi sil", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; sil() })
                }
            }
        }
    }
}

@Composable
private fun HareketSatiri(h: Hareket, birim: String) {
    val (renk, isaret, ad) = when (h.tip) {
        HareketTip.GIRIS -> Triple(Yesil, "+", "Giriş")
        HareketTip.CIKIS -> Triple(Kirmizi, "−", "Çıkış")
        HareketTip.TRANSFER -> Triple(Turuncu, if (h.miktar >= 0) "+" else "−", "Transfer")
        else -> Triple(Gri, if (h.miktar >= 0) "+" else "−", "Düzeltme")
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(renk, CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("$ad · ${h.aciklama}", style = MaterialTheme.typography.bodyMedium)
            val zaman = Instant.ofEpochMilli(h.zaman).atZone(ZoneId.systemDefault()).format(ZAMAN)
            Text(zaman + (if (h.kisi.isNotBlank()) " · ${h.kisi}" else "") + (h.miat?.let { " · Miat ${tarihYaz(it)}" } ?: ""), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("$isaret${miktarYaz(mutlak(h.miktar))} $birim", color = renk, fontWeight = FontWeight.SemiBold)
    }
}

private fun mutlak(d: Double) = if (d < 0) -d else d
