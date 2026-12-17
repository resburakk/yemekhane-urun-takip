package com.yemekhane.uruntakip.ui

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.yemekhane.uruntakip.data.ozetle
import com.yemekhane.uruntakip.data.sadele
import com.yemekhane.uruntakip.ui.screens.AnaSayfa
import com.yemekhane.uruntakip.ui.screens.AyarlarEkrani
import com.yemekhane.uruntakip.ui.screens.DepolarEkrani
import com.yemekhane.uruntakip.ui.screens.ExcelOnayDialog
import com.yemekhane.uruntakip.ui.screens.UrunDetay
import com.yemekhane.uruntakip.ui.screens.UrunFormDialog
import com.yemekhane.uruntakip.ui.screens.UrunlerEkrani
import com.yemekhane.uruntakip.ui.theme.UrunTakipTheme

private data class Sekme(val rota: String, val ad: String, val dolu: ImageVector, val bos: ImageVector)

private val sekmeler = listOf(
    Sekme("ana", "Ana Sayfa", Icons.Filled.Home, Icons.Outlined.Home),
    Sekme("urunler", "Ürünler", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    Sekme("depolar", "Depolar", Icons.Filled.Warehouse, Icons.Outlined.Warehouse),
    Sekme("ayarlar", "Ayarlar", Icons.Filled.Settings, Icons.Outlined.Settings),
)

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val ayarlar by vm.ayarlar.collectAsStateWithLifecycle()
            UrunTakipTheme(tema = ayarlar.tema) { Uygulama(vm) }
        }
    }
}

private fun NavHostController.sekmeyeGit(rota: String) = navigate(rota) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun Uygulama(vm: MainViewModel) {
    val ctx = LocalContext.current
    val ayarlar by vm.ayarlar.collectAsStateWithLifecycle()
    val depolar by vm.depolar.collectAsStateWithLifecycle()
    val urunler by vm.urunler.collectAsStateWithLifecycle()
    val partiler by vm.partiler.collectAsStateWithLifecycle()
    val hareketler by vm.hareketler.collectAsStateWithLifecycle()
    val bugun by vm.bugun.collectAsStateWithLifecycle()
    val depoSuzgeci by vm.depoSuzgeci.collectAsStateWithLifecycle()
    val durumSuzgeci by vm.durumSuzgeci.collectAsStateWithLifecycle()
    val excelPlan by vm.excelPlan.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.gunuYenile() }

    val mesaj: (String) -> Unit = { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() }
    val ozetler = remember(urunler, depolar, partiler, bugun, ayarlar.uyariGun) {
        ozetle(urunler, depolar, partiler, bugun, ayarlar.uyariGun)
    }
    val gruplar = remember(urunler) { urunler.map { it.grup }.distinctBy { sadele(it) }.sortedBy { sadele(it) } }
    val surum = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""
    }

    val nav = rememberNavController()
    val girdi by nav.currentBackStackEntryAsState()
    val rota = girdi?.destination?.route
    val altMenuGorunur = rota == null || sekmeler.any { it.rota == rota }
    var yeniUrun by remember { mutableStateOf(false) }

    fun urunAc(id: Long) = nav.navigate("urun/$id")

    excelPlan?.let { plan ->
        ExcelOnayDialog(plan, depolar, iptal = { vm.excelIptal() }) { mod, depo -> vm.excelUygula(mod, depo, mesaj) }
    }
    if (yeniUrun) {
        UrunFormDialog(null, depolar, gruplar, depoSuzgeci, iptal = { yeniUrun = false }) { ad, grup, birim, depoId, miktar, miat ->
            yeniUrun = false
            vm.urunEkle(ad, grup, birim, depoId, miktar, miat, mesaj) { urunAc(it) }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (altMenuGorunur) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    sekmeler.forEach { s ->
                        val secili = rota == s.rota
                        NavigationBarItem(
                            selected = secili,
                            onClick = { nav.sekmeyeGit(s.rota) },
                            icon = { Icon(if (secili) s.dolu else s.bos, contentDescription = null) },
                            label = { Text(s.ad) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    }
                }
            }
        },
    ) { ic ->
        NavHost(nav, startDestination = "ana", modifier = Modifier.padding(ic)) {
            composable("ana") {
                AnaSayfa(
                    ozetler = ozetler, depolar = depolar, bugun = bugun, uyariGun = ayarlar.uyariGun,
                    urunAc = ::urunAc,
                    durumListesi = { set ->
                        vm.durumSuzgeci.value = set.ifEmpty { null }
                        vm.depoSuzgeci.value = null
                        nav.sekmeyeGit("urunler")
                    },
                    depoAc = { id ->
                        vm.depoSuzgeci.value = id; vm.durumSuzgeci.value = null
                        nav.sekmeyeGit("urunler")
                    },
                )
            }
            composable("urunler") {
                UrunlerEkrani(
                    ozetler = ozetler, depolar = depolar, bugun = bugun,
                    depoSuzgeci = depoSuzgeci, depoSec = { vm.depoSuzgeci.value = it },
                    durumSuzgeci = durumSuzgeci, durumTemizle = { vm.durumSuzgeci.value = null },
                    urunAc = ::urunAc,
                    yeniUrun = {
                        if (depolar.isEmpty()) mesaj("Önce Depolar sekmesinden bir depo ekleyin") else yeniUrun = true
                    },
                )
            }
            composable("depolar") {
                DepolarEkrani(
                    depolar = depolar, ozetler = ozetler,
                    depoAc = { id ->
                        vm.depoSuzgeci.value = id; vm.durumSuzgeci.value = null
                        nav.sekmeyeGit("urunler")
                    },
                    ekle = { vm.depoEkle(it, mesaj) },
                    adDegistir = { d, ad -> vm.depoGuncelle(d, ad, mesaj) },
                    sil = { d, hedef -> vm.depoSil(d.id, hedef, mesaj) },
                )
            }
            composable("ayarlar") {
                AyarlarEkrani(
                    ayarlar = ayarlar, surum = surum,
                    kaydet = { vm.ayarKaydet(it) },
                    dosyaAdi = { vm.dosyaAdi(it) },
                    excelOku = { vm.excelOku(it, mesaj) },
                    excelKaydet = { vm.excelKaydet(it, mesaj) },
                    excelPaylas = { vm.excelPaylas(mesaj) },
                    yedekAl = { vm.yedekAl(it, mesaj) },
                    yedekPaylas = { vm.yedekPaylas(mesaj) },
                    yedekYukle = { vm.yedektenYukle(it, mesaj) },
                )
            }
            composable("urun/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                val id = e.arguments?.getLong("id") ?: 0L
                val ozet = ozetler.firstOrNull { it.urun.id == id }
                UrunDetay(
                    ozet = ozet, depolar = depolar, gruplar = gruplar,
                    hareketler = hareketler.filter { it.urunId == id },
                    bugun = bugun, uyariGun = ayarlar.uyariGun,
                    geri = { nav.popBackStack() },
                    urunGuncelle = { vm.urunGuncelle(it, mesaj) },
                    urunSil = { nav.popBackStack(); vm.urunSil(id, mesaj) },
                    stokGirisi = { m, miat, a -> vm.stokGirisi(id, m, miat, a, mesaj) },
                    stokDus = { pid, m, a -> vm.stokDus(id, pid, m, a, mesaj) },
                    partiDuzenle = { p, m, miat -> vm.partiDuzenle(p, m, miat, mesaj) },
                    partiSil = { vm.partiSil(it, mesaj) },
                )
            }
        }
    }
}

