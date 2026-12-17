package com.yemekhane.uruntakip.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yemekhane.uruntakip.R
import com.yemekhane.uruntakip.data.Depo
import com.yemekhane.uruntakip.data.Durum
import com.yemekhane.uruntakip.data.Parti
import com.yemekhane.uruntakip.data.UrunOzet
import com.yemekhane.uruntakip.data.durumHesapla
import com.yemekhane.uruntakip.data.kalanYaz
import com.yemekhane.uruntakip.data.miktarYaz
import com.yemekhane.uruntakip.data.tarihUzun
import com.yemekhane.uruntakip.data.tarihYaz
import com.yemekhane.uruntakip.ui.theme.Gri
import com.yemekhane.uruntakip.ui.theme.Kirmizi
import com.yemekhane.uruntakip.ui.theme.Turuncu
import com.yemekhane.uruntakip.ui.theme.TuruncuKoyu
import com.yemekhane.uruntakip.ui.theme.Yesil

private data class UyariSatiri(val ozet: UrunOzet, val parti: Parti, val durum: Durum)

@Composable
fun AnaSayfa(
    ozetler: List<UrunOzet>,
    depolar: List<Depo>,
    bugun: Long,
    uyariGun: Int,
    urunAc: (String) -> Unit,
    durumListesi: (Set<Durum>) -> Unit,
    depoAc: (String) -> Unit,
) {
    val uyarilar = ozetler.flatMap { o ->
        o.partiler.map { p -> UyariSatiri(o, p, durumHesapla(p.miat, bugun, uyariGun)) }
    }.filter { it.durum.uyari }.sortedBy { it.parti.miat }

    val gecen = ozetler.count { it.durum == Durum.GECTI }
    val yaklasan = ozetler.count { it.durum == Durum.BUGUN || it.durum == Durum.SON3 || it.durum == Durum.YAKLASIYOR }
    val miatsiz = ozetler.count { it.durum == Durum.TARIHSIZ }

    LazyColumn(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).background(Color.White, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) { Image(painterResource(R.drawable.logo), null, Modifier.size(48.dp)) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Ürün Takip", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary)
                    Text(tarihUzun(bugun), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OzetKart("Toplam ürün", ozetler.size, Turuncu, Modifier.weight(1f)) { durumListesi(emptySet()) }
                OzetKart("Miadı geçen", gecen, Kirmizi, Modifier.weight(1f)) { durumListesi(setOf(Durum.GECTI)) }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OzetKart("$uyariGun gün içinde", yaklasan, TuruncuKoyu, Modifier.weight(1f)) {
                    durumListesi(setOf(Durum.BUGUN, Durum.SON3, Durum.YAKLASIYOR))
                }
                OzetKart("Miat girilmemiş", miatsiz, Gri, Modifier.weight(1f)) { durumListesi(setOf(Durum.TARIHSIZ)) }
            }
            BolumBasligi("Dikkat Edilecekler")
        }
        if (uyarilar.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.CheckCircle, null, tint = Yesil)
                        Spacer(Modifier.width(12.dp))
                        Text("Miadı geçen ya da $uyariGun gün içinde dolacak ürün yok.",
                            color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }
        } else {
            items(uyarilar, key = { it.parti.id }) { u ->
                UyariKarti(u, bugun) { urunAc(u.ozet.urun.id) }
                Spacer(Modifier.height(8.dp))
            }
        }
        item { BolumBasligi("Depolar") }
        items(depolar, key = { "d" + it.id }) { d ->
            val ds = ozetler.filter { it.urun.depoId == d.id }
            val uyari = ds.count { it.durum.uyari }
            Card(
                Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { depoAc(d.id) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Warehouse, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(d.ad, fontWeight = FontWeight.SemiBold)
                        Text("${ds.size} ürün", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (uyari > 0) Rozet("$uyari uyarı", TuruncuKoyu) else Rozet("Sorun yok", Yesil)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun OzetKart(baslik: String, sayi: Int, renk: Color, modifier: Modifier, tikla: () -> Unit) {
    Card(
        modifier.clickable(onClick = tikla),
        colors = CardDefaults.cardColors(containerColor = renk.copy(alpha = 0.10f)),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(sayi.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = renk)
            Text(baslik, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun UyariKarti(u: UyariSatiri, bugun: Long, tikla: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = tikla),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(u.ozet.urun.ad, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${u.ozet.depo?.ad ?: "Depo yok"} · ${miktarYaz(u.parti.miktar)} ${u.ozet.urun.birim} · ${tarihYaz(u.parti.miat)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            DurumEtiketi(u.durum, metin = kalanYaz(u.parti.miat, bugun))
        }
    }
}
