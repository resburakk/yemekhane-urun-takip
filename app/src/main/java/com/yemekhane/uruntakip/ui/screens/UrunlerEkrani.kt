package com.yemekhane.uruntakip.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yemekhane.uruntakip.data.Depo
import com.yemekhane.uruntakip.data.Durum
import com.yemekhane.uruntakip.data.UrunOzet
import com.yemekhane.uruntakip.data.kalanYaz
import com.yemekhane.uruntakip.data.miktarYaz
import com.yemekhane.uruntakip.data.sadele
import com.yemekhane.uruntakip.data.tarihYaz

@Composable
fun UrunlerEkrani(
    ozetler: List<UrunOzet>,
    depolar: List<Depo>,
    bugun: Long,
    depoSuzgeci: String?,
    depoSec: (String?) -> Unit,
    durumSuzgeci: Set<Durum>?,
    durumTemizle: () -> Unit,
    urunAc: (String) -> Unit,
    yeniUrun: () -> Unit,
    yonetici: Boolean,
) {
    var arama by rememberSaveable { mutableStateOf("") }
    val q = sadele(arama)
    val liste = ozetler.filter { o ->
        (depoSuzgeci == null || o.urun.depoId == depoSuzgeci) &&
            (durumSuzgeci == null || o.durum in durumSuzgeci) &&
            (q.isEmpty() || sadele(o.urun.ad).contains(q) || sadele(o.urun.grup).contains(q))
    }
    val gruplu = liste.groupBy { it.urun.grup }.toSortedMap(compareBy { sadele(it) })

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        ) {
            item {
                Text("Ürünler", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = arama, onValueChange = { arama = it },
                    placeholder = { Text("Ürün ya da grup ara") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = { if (arama.isNotEmpty()) IconButton(onClick = { arama = "" }) { Icon(Icons.Outlined.Close, "Temizle") } },
                    singleLine = true, shape = RoundedCornerShape(50),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedBorderColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = depoSuzgeci == null, onClick = { depoSec(null) }, label = { Text("Tüm depolar") })
                    depolar.forEach { d ->
                        FilterChip(
                            selected = depoSuzgeci == d.id, onClick = { depoSec(d.id) }, label = { Text(d.ad) },
                            leadingIcon = { Icon(Icons.Outlined.Warehouse, null, Modifier.size(FilterChipDefaults.IconSize)) },
                        )
                    }
                }
                if (durumSuzgeci != null) {
                    InputChip(
                        selected = true, onClick = durumTemizle,
                        label = { Text(durumSuzgeci.joinToString(", ") { it.etiket }) },
                        trailingIcon = { Icon(Icons.Outlined.Close, "Kaldır", Modifier.size(18.dp)) },
                    )
                }
                Text("${liste.size} ürün", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
            if (liste.isEmpty()) {
                item { BosDurum("Ürün bulunamadı", "Arama ya da süzgeçleri değiştirin veya yeni ürün ekleyin.") }
            }
            gruplu.forEach { (grup, urunler) ->
                item(key = "g_$grup") {
                    Text(grup, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                }
                items(urunler, key = { it.urun.id }) { o ->
                    UrunKarti(o, bugun, depoGoster = depoSuzgeci == null) { urunAc(o.urun.id) }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        if (yonetici) ExtendedFloatingActionButton(
            onClick = yeniUrun,
            icon = { Icon(Icons.Outlined.Add, null) },
            text = { Text("Yeni Ürün") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
fun UrunKarti(o: UrunOzet, bugun: Long, depoGoster: Boolean, tikla: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = tikla),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(o.urun.ad, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val parca = buildList {
                    if (depoGoster) add(o.depo?.ad ?: "Depo yok")
                    add("${miktarYaz(o.toplam)} ${o.urun.birim}")
                    if (o.partiler.size > 1) add("${o.partiler.size} parti")
                }
                Text(parca.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (o.enYakinMiat != null) {
                    Text("En yakın miat: ${tarihYaz(o.enYakinMiat)}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(8.dp))
            when {
                o.partiler.isEmpty() -> Rozet("Stok yok", MaterialTheme.colorScheme.onSurfaceVariant)
                o.durum == Durum.UYGUN || o.durum == Durum.TARIHSIZ -> DurumEtiketi(o.durum)
                else -> DurumEtiketi(o.durum, metin = kalanYaz(o.enYakinMiat, bugun))
            }
        }
    }
}
