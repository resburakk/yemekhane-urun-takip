package com.yemekhane.uruntakip.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yemekhane.uruntakip.data.AktarmaModu
import com.yemekhane.uruntakip.data.AppDatabase
import com.yemekhane.uruntakip.data.Ayarlar
import com.yemekhane.uruntakip.data.Depo
import com.yemekhane.uruntakip.data.Durum
import com.yemekhane.uruntakip.data.Excel
import com.yemekhane.uruntakip.data.ExcelPlan
import com.yemekhane.uruntakip.data.Parti
import com.yemekhane.uruntakip.data.Prefs
import com.yemekhane.uruntakip.data.Repository
import com.yemekhane.uruntakip.data.Urun
import com.yemekhane.uruntakip.data.bugunGun
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val repo = Repository(AppDatabase.al(app), prefs)

    val depolar = repo.depolar.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val urunler = repo.urunler.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val partiler = repo.partiler.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val hareketler = repo.hareketler.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _ayarlar = MutableStateFlow(prefs.oku())
    val ayarlar: StateFlow<Ayarlar> = _ayarlar.asStateFlow()

    private val _bugun = MutableStateFlow(bugunGun())
    val bugun: StateFlow<Long> = _bugun.asStateFlow()

    /** Ürünler ekranındaki süzgeçler (Ana Sayfa ve Depolar'dan da ayarlanır). */
    val depoSuzgeci = MutableStateFlow<Long?>(null)
    val durumSuzgeci = MutableStateFlow<Set<Durum>?>(null)

    private val _excelPlan = MutableStateFlow<ExcelPlan?>(null)
    val excelPlan: StateFlow<ExcelPlan?> = _excelPlan.asStateFlow()

    private val _hazir = MutableStateFlow(false)
    val hazir: StateFlow<Boolean> = _hazir.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { repo.ilkKurulum() }
            _hazir.value = true
        }
    }

    private val ctx get() = getApplication<Application>()

    fun gunuYenile() { _bugun.value = bugunGun() }

    private fun calistir(mesaj: (String) -> Unit, basarili: String? = null, blok: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { blok() }
                .onSuccess { if (basarili != null) mesaj(basarili) }
                .onFailure { mesaj(it.message ?: "İşlem yapılamadı") }
        }
    }

    // ---------- Ayarlar ----------
    fun ayarKaydet(a: Ayarlar) { prefs.kaydet(a); _ayarlar.value = a }

    // ---------- Depolar ----------
    fun depoEkle(ad: String, mesaj: (String) -> Unit, sonra: (Long) -> Unit = {}) = viewModelScope.launch {
        if (ad.isBlank()) return@launch
        if (depolar.value.any { it.ad.equals(ad.trim(), ignoreCase = true) }) { mesaj("Bu isimde bir depo zaten var"); return@launch }
        sonra(repo.depoEkle(ad))
    }

    fun depoGuncelle(d: Depo, ad: String, mesaj: (String) -> Unit) =
        calistir(mesaj) { if (ad.isNotBlank()) repo.depoGuncelle(d, ad) }

    fun depoSil(id: Long, tasi: Long?, mesaj: (String) -> Unit) = calistir(mesaj, "Depo silindi") {
        repo.depoSil(id, tasi)
        if (depoSuzgeci.value == id) depoSuzgeci.value = null
    }

    // ---------- Ürünler ----------
    fun urunEkle(ad: String, grup: String, birim: String, depoId: Long, miktar: Double, miat: Long?, mesaj: (String) -> Unit, sonra: (Long) -> Unit) =
        viewModelScope.launch {
            runCatching { repo.urunEkle(ad, grup, birim, depoId, miktar, miat) }
                .onSuccess(sonra).onFailure { mesaj(it.message ?: "Ürün eklenemedi") }
        }

    fun urunGuncelle(u: Urun, mesaj: (String) -> Unit) = calistir(mesaj, "Ürün güncellendi") { repo.urunGuncelle(u) }
    fun urunSil(id: Long, mesaj: (String) -> Unit) = calistir(mesaj, "Ürün silindi") { repo.urunSil(id) }

    fun stokGirisi(urunId: Long, miktar: Double, miat: Long?, aciklama: String, mesaj: (String) -> Unit) =
        calistir(mesaj, "Stok girişi yapıldı") { repo.stokGirisi(urunId, miktar, miat, aciklama) }

    fun stokDus(urunId: Long, partiId: Long?, miktar: Double, aciklama: String, mesaj: (String) -> Unit) =
        calistir(mesaj, "Stoktan düşüldü") { repo.stokDus(urunId, partiId, miktar, aciklama) }

    fun partiDuzenle(p: Parti, miktar: Double, miat: Long?, mesaj: (String) -> Unit) =
        calistir(mesaj, "Parti güncellendi") { repo.partiDuzenle(p, miktar, miat) }

    fun partiSil(p: Parti, mesaj: (String) -> Unit) = calistir(mesaj, "Parti silindi") { repo.partiSil(p) }

    // ---------- Excel ----------
    fun dosyaAdi(uzanti: String): String = "Urun_Takip_${LocalDate.now()}.$uzanti"

    private fun uriAdi(uri: Uri): String = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: "Excel dosyası"

    fun excelOku(uri: Uri, mesaj: (String) -> Unit) = viewModelScope.launch {
        runCatching {
            withContext(Dispatchers.IO) {
                ctx.contentResolver.openInputStream(uri)!!.use { Excel.oku(it) }
            }
        }.onSuccess { _excelPlan.value = ExcelPlan(uriAdi(uri), it) }
            .onFailure { mesaj("Excel okunamadı: ${it.message ?: "bilinmeyen hata"}") }
    }

    fun excelIptal() { _excelPlan.value = null }

    fun excelUygula(mod: AktarmaModu, varsayilanDepo: Long?, mesaj: (String) -> Unit) {
        val plan = _excelPlan.value ?: return
        _excelPlan.value = null
        calistir(mesaj) {
            val n = repo.excelUygula(plan, mod, varsayilanDepo)
            mesaj("Excel aktarıldı: $n satır stok eklendi")
        }
    }

    private suspend fun excelBaytlari(): ByteArray = withContext(Dispatchers.IO) {
        repo.excelYaz(_bugun.value, _ayarlar.value.uyariGun)
    }

    fun excelKaydet(uri: Uri, mesaj: (String) -> Unit) = calistir(mesaj, "Excel dosyası kaydedildi") {
        val b = excelBaytlari()
        withContext(Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(b) } }
    }

    fun excelPaylas(mesaj: (String) -> Unit) = calistir(mesaj) {
        val b = excelBaytlari()
        paylas(dosyaAdi("xlsx"), b, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Ürün Takip listesi")
    }

    // ---------- Yedek ----------
    fun yedekAl(uri: Uri, mesaj: (String) -> Unit) = calistir(mesaj, "Yedek telefona kaydedildi") {
        val json = repo.yedekJson(_ayarlar.value)
        withContext(Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) } }
    }

    fun yedekPaylas(mesaj: (String) -> Unit) = calistir(mesaj) {
        val json = repo.yedekJson(_ayarlar.value)
        paylas("Urun_Takip_Yedek_${LocalDate.now()}.json", json.toByteArray(), "application/json", "Ürün Takip yedeği")
    }

    fun yedektenYukle(uri: Uri, mesaj: (String) -> Unit) = calistir(mesaj) {
        val json = withContext(Dispatchers.IO) {
            ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
        }
        val n = repo.yedektenYukle(json)
        _ayarlar.value = prefs.oku()
        depoSuzgeci.value = null; durumSuzgeci.value = null
        mesaj("Yedek yüklendi: $n ürün")
    }

    private suspend fun paylas(ad: String, veri: ByteArray, tip: String, baslik: String) {
        val dosya = withContext(Dispatchers.IO) {
            val klasor = File(ctx.cacheDir, "paylasim").apply { mkdirs() }
            klasor.listFiles()?.forEach { it.delete() }
            File(klasor, ad).apply { writeBytes(veri) }
        }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".dosyalar", dosya)
        val gonder = Intent(Intent.ACTION_SEND).apply {
            type = tip
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, baslik)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(gonder, "Paylaş").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
