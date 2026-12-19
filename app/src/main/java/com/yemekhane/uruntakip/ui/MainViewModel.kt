package com.yemekhane.uruntakip.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yemekhane.uruntakip.data.AktarmaModu
import com.yemekhane.uruntakip.data.Ayarlar
import com.yemekhane.uruntakip.data.BaslangicKaynak
import com.yemekhane.uruntakip.data.Bulut
import com.yemekhane.uruntakip.data.Depo
import com.yemekhane.uruntakip.data.Durum
import com.yemekhane.uruntakip.data.Excel
import com.yemekhane.uruntakip.data.ExcelPlan
import com.yemekhane.uruntakip.data.Hareket
import com.yemekhane.uruntakip.data.Kullanici
import com.yemekhane.uruntakip.data.Oturum
import com.yemekhane.uruntakip.data.Parti
import com.yemekhane.uruntakip.data.Prefs
import com.yemekhane.uruntakip.data.Rol
import com.yemekhane.uruntakip.data.Urun
import com.yemekhane.uruntakip.data.bugunGun
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

sealed interface Ekran {
    data object Yukleniyor : Ekran
    data object AyarYok : Ekran
    data class Giris(val hata: String? = null) : Ekran
    data class Hazir(val oturum: Oturum) : Ekran
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val bulut = Bulut(app, prefs)

    private val _ekran = MutableStateFlow<Ekran>(Ekran.Yukleniyor)
    val ekran: StateFlow<Ekran> = _ekran.asStateFlow()

    private val _mesajlar = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val mesajlar = _mesajlar.asSharedFlow()
    private fun mesaj(m: String) { _mesajlar.tryEmit(m) }

    private val _islemde = MutableStateFlow(false)
    val islemde: StateFlow<Boolean> = _islemde.asStateFlow()

    /** Yeni işletme kurulunca yöneticiye bir kez gösterilir. */
    val yeniYoneticiKodu = MutableStateFlow<String?>(null)

    private val oturumAkisi = MutableStateFlow<Oturum?>(null)
    val oturum: StateFlow<Oturum?> = oturumAkisi.asStateFlow()

    private fun <T> oturumla(blok: (Oturum) -> Flow<List<T>>): StateFlow<List<T>> =
        oturumAkisi.flatMapLatest { o -> if (o == null) flowOf(emptyList()) else blok(o) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val depolar = oturumla { bulut.depolar(it.kod) }
    val urunler = oturumla { bulut.urunler(it.kod) }
    val partiler = oturumla { bulut.partiler(it.kod) }
    val kullanicilar = oturumla { bulut.kullanicilar(it.kod) }

    private val _ayarlar = MutableStateFlow(prefs.oku())
    val ayarlar: StateFlow<Ayarlar> = _ayarlar.asStateFlow()

    private val _bugun = MutableStateFlow(bugunGun())
    val bugun: StateFlow<Long> = _bugun.asStateFlow()

    val depoSuzgeci = MutableStateFlow<String?>(null)
    val durumSuzgeci = MutableStateFlow<Set<Durum>?>(null)

    private val _excelPlan = MutableStateFlow<ExcelPlan?>(null)
    val excelPlan: StateFlow<ExcelPlan?> = _excelPlan.asStateFlow()

    private val _yerelUrun = MutableStateFlow(0)
    val yerelUrun: StateFlow<Int> = _yerelUrun.asStateFlow()

    private val ctx get() = getApplication<Application>()

    init {
        bulut.hataBildir = com.yemekhane.uruntakip.data.HataBildir { mesaj(it) }
        if (!bulut.ayarli) {
            _ekran.value = Ekran.AyarYok
        } else {
            viewModelScope.launch {
                _yerelUrun.value = bulut.yerelUrunSayisi()
                if (prefs.kod == null) { _ekran.value = Ekran.Giris(); return@launch }
                runCatching { bulut.oturumYukle() }
                    .onSuccess { o -> if (o != null) oturumAc(o) else _ekran.value = Ekran.Giris("Bu telefonun işletmeden kaydı silinmiş. Yeniden katılın.") }
                    .onFailure {
                        // İnternet yoksa son bilinen oturumla açılır; veriler telefondaki önbellekten gelir.
                        val kod = prefs.kod
                        val uid = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
                        if (kod != null && uid != null) oturumAc(Oturum(kod, kod, uid, prefs.ad, Rol.KULLANICI))
                        else _ekran.value = Ekran.Giris("Bağlanılamadı: ${it.message ?: "internet bağlantısını kontrol edin"}")
                    }
            }
        }
        // Boşalan partileri temizle (yalnızca yöneticiler değil, herkes silebilir).
        viewModelScope.launch {
            partiler.collectLatest { ps -> oturumAkisi.value?.let { bulut.bosPartileriTemizle(it, ps) } }
        }
    }

    private fun oturumAc(o: Oturum) {
        oturumAkisi.value = o
        _ekran.value = Ekran.Hazir(o)
        viewModelScope.launch {
            bulut.isletmeBilgisi(o.kod).collectLatest { (ad, katilma) ->
                val simdiki = oturumAkisi.value ?: return@collectLatest
                if (simdiki.isletmeAdi != ad || simdiki.katilmaKodu != katilma) {
                    val yeni = simdiki.copy(isletmeAdi = ad, katilmaKodu = katilma)
                    oturumAkisi.value = yeni; _ekran.value = Ekran.Hazir(yeni)
                }
            }
        }
        viewModelScope.launch {
            bulut.benim(o.kod, o.uid).collectLatest { k ->
                val simdiki = oturumAkisi.value ?: return@collectLatest
                if (k == null) {
                    bulut.cikis(); oturumAkisi.value = null
                    _ekran.value = Ekran.Giris("Yönetici sizi işletmeden çıkardı.")
                } else if (k.rol != simdiki.rol || k.ad != simdiki.ad) {
                    val yeni = simdiki.copy(rol = k.rol, ad = k.ad)
                    oturumAkisi.value = yeni; _ekran.value = Ekran.Hazir(yeni)
                }
            }
        }
    }

    fun gunuYenile() { _bugun.value = bugunGun() }

    private fun o(): Oturum? = oturumAkisi.value

    private fun yonetimGerekli(): Oturum? {
        val o = o() ?: return null
        if (!o.yonetici) { mesaj("Bu işlem yalnızca yöneticiler içindir"); return null }
        return o
    }

    private fun calistir(basarili: String? = null, blok: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { blok() }
                .onSuccess { if (basarili != null) mesaj(basarili) }
                .onFailure { mesaj(it.message ?: "İşlem yapılamadı") }
        }
    }

    // ---------- Giriş ----------
    fun isletmeKur(isletmeAdi: String, ad: String, kaynak: BaslangicKaynak) = viewModelScope.launch {
        _islemde.value = true
        runCatching { bulut.isletmeKur(isletmeAdi, ad, kaynak) }
            .onSuccess { (o, kod) -> yeniYoneticiKodu.value = kod; oturumAc(o) }
            .onFailure { _ekran.value = Ekran.Giris("İşletme kurulamadı: ${it.message ?: "internet bağlantısını kontrol edin"}") }
        _islemde.value = false
    }

    fun katil(kod: String, ad: String, yoneticiKodu: String?) = viewModelScope.launch {
        _islemde.value = true
        runCatching { bulut.katil(kod, ad, yoneticiKodu) }
            .onSuccess { oturumAc(it) }
            .onFailure { _ekran.value = Ekran.Giris(it.message ?: "Katılınamadı") }
        _islemde.value = false
    }

    fun cikisYap() {
        bulut.cikis(); oturumAkisi.value = null
        depoSuzgeci.value = null; durumSuzgeci.value = null
        _ekran.value = Ekran.Giris()
    }

    fun kayitliAd() = prefs.ad

    fun katilmaKodunuDegistir() {
        val o = yonetimGerekli() ?: return
        viewModelScope.launch {
            _islemde.value = true
            runCatching { bulut.katilmaKodunuDegistir(o) }
                .onSuccess { yeni ->
                    oturumAkisi.value?.let { val g = it.copy(katilmaKodu = yeni); oturumAkisi.value = g; _ekran.value = Ekran.Hazir(g) }
                    mesaj("Yeni işletme kodu: $yeni. Eski kod artık çalışmaz.")
                }
                .onFailure { mesaj("Kod değiştirilemedi: ${it.message ?: "internet bağlantısını kontrol edin"}") }
            _islemde.value = false
        }
    }

    suspend fun yoneticiKodunuGetir(): String? = o()?.let { bulut.yoneticiKodu(it.kod) }

    // ---------- Ayarlar ----------
    fun ayarKaydet(a: Ayarlar) { prefs.kaydet(a); _ayarlar.value = a }

    fun adDegistir(ad: String) { val o = o() ?: return; if (ad.isNotBlank()) bulut.adDegistir(o, ad) }

    // ---------- Kullanıcılar ----------
    fun rolDegistir(k: Kullanici, yonetici: Boolean) {
        val o = yonetimGerekli() ?: return
        if (!yonetici && k.uid == o.uid && kullanicilar.value.count { it.yonetici } <= 1) {
            mesaj("En az bir yönetici kalmalı"); return
        }
        bulut.rolDegistir(o, k, if (yonetici) Rol.YONETICI else Rol.KULLANICI)
        mesaj(if (yonetici) "${k.ad} artık yönetici" else "${k.ad} artık kullanıcı")
    }

    fun kullaniciCikar(k: Kullanici) {
        val o = yonetimGerekli() ?: return
        if (k.uid == o.uid) { mesaj("Kendinizi çıkaramazsınız; Ayarlar'dan çıkış yapın"); return }
        bulut.kullaniciCikar(o, k); mesaj("${k.ad} çıkarıldı")
    }

    // ---------- Depolar ----------
    fun depoEkle(ad: String) {
        val o = yonetimGerekli() ?: return
        if (ad.isBlank()) return
        if (depolar.value.any { it.ad.equals(ad.trim(), ignoreCase = true) }) { mesaj("Bu isimde bir depo zaten var"); return }
        bulut.depoEkle(o, ad)
    }

    fun depoGuncelle(d: Depo, ad: String) { val o = yonetimGerekli() ?: return; if (ad.isNotBlank()) bulut.depoGuncelle(o, d, ad) }

    fun depoSil(id: String, tasi: String?) {
        val o = yonetimGerekli() ?: return
        if (depoSuzgeci.value == id) depoSuzgeci.value = null
        calistir("Depo silindi") { bulut.depoSil(o, id, tasi, urunler.value, partiler.value) }
    }

    // ---------- Ürünler ----------
    fun urunEkle(ad: String, grup: String, birim: String, depoId: String, miktar: Double, miat: Long?, sonra: (String) -> Unit) {
        val o = yonetimGerekli() ?: return
        runCatching { bulut.urunEkle(o, ad, grup, birim, depoId, miktar, miat) }
            .onSuccess(sonra).onFailure { mesaj(it.message ?: "Ürün eklenemedi") }
    }

    fun urunGuncelle(u: Urun) { val o = yonetimGerekli() ?: return; bulut.urunGuncelle(o, u); mesaj("Ürün güncellendi") }

    fun urunSil(id: String) {
        val o = yonetimGerekli() ?: return
        calistir("Ürün silindi") { bulut.urunSil(o, id, partiler.value) }
    }

    fun urunHareketleri(urunId: String): Flow<List<Hareket>> = o()?.let { bulut.urunHareketleri(it.kod, urunId) } ?: emptyFlow()

    fun stokGirisi(urunId: String, miktar: Double, miat: Long?, aciklama: String) {
        val o = o() ?: return
        runCatching { bulut.stokGirisi(o, urunId, miktar, miat, aciklama, partiler.value) }
            .onSuccess { mesaj("Stok girişi yapıldı") }.onFailure { mesaj(it.message ?: "İşlem yapılamadı") }
    }

    fun stokDus(urunId: String, partiId: String?, miktar: Double, aciklama: String) {
        val o = o() ?: return
        runCatching { bulut.stokDus(o, urunId, partiId, miktar, aciklama, partiler.value) }
            .onSuccess { mesaj("Stoktan düşüldü") }.onFailure { mesaj(it.message ?: "İşlem yapılamadı") }
    }

    fun transfer(urun: Urun, hedefDepoId: String, partiId: String?, miktar: Double, aciklama: String) {
        val o = o() ?: return
        val hedef = depolar.value.firstOrNull { it.id == hedefDepoId } ?: return
        val kaynakAdi = depolar.value.firstOrNull { it.id == urun.depoId }?.ad ?: "?"
        runCatching { bulut.transfer(o, urun, hedef, kaynakAdi, partiId, miktar, aciklama, urunler.value, partiler.value) }
            .onSuccess { mesaj("${miktarYazV(miktar)} ${urun.birim} → ${hedef.ad} deposuna aktarıldı") }
            .onFailure { mesaj(it.message ?: "Transfer yapılamadı") }
    }

    private fun miktarYazV(d: Double) = com.yemekhane.uruntakip.data.miktarYaz(d)

    fun partiDuzenle(p: Parti, miktar: Double, miat: Long?) { val o = yonetimGerekli() ?: return; bulut.partiDuzenle(o, p, miktar, miat) }
    fun partiSil(p: Parti) { val o = yonetimGerekli() ?: return; bulut.partiSil(o, p) }

    // ---------- Excel ----------
    fun dosyaAdi(uzanti: String): String = "Urun_Takip_${LocalDate.now()}.$uzanti"

    private fun uriAdi(uri: Uri): String = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: "Excel dosyası"

    fun excelOku(uri: Uri) {
        yonetimGerekli() ?: return
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)!!.use { Excel.oku(it) } } }
                .onSuccess { _excelPlan.value = ExcelPlan(uriAdi(uri), it) }
                .onFailure { mesaj("Excel okunamadı: ${it.message ?: "bilinmeyen hata"}") }
        }
    }

    fun excelIptal() { _excelPlan.value = null }

    fun excelUygula(mod: AktarmaModu, varsayilanDepo: String?) {
        val plan = _excelPlan.value ?: return
        val o = yonetimGerekli() ?: return
        _excelPlan.value = null
        viewModelScope.launch {
            _islemde.value = true
            runCatching { bulut.excelUygula(o, plan, mod, varsayilanDepo, depolar.value, urunler.value, partiler.value) }
                .onSuccess { mesaj("Excel aktarıldı: $it satır stok eklendi") }
                .onFailure { mesaj("Aktarılamadı: ${it.message}") }
            _islemde.value = false
        }
    }

    private suspend fun excelBaytlari(): ByteArray {
        val o = o() ?: error("Oturum yok")
        val hareketler = runCatching { bulut.tumHareketler(o.kod) }.getOrDefault(emptyList())
        return withContext(Dispatchers.Default) {
            Excel.yaz(depolar.value, urunler.value, partiler.value.filter { it.miktar > 1e-9 }, hareketler, _bugun.value, _ayarlar.value.uyariGun)
        }
    }

    fun excelKaydet(uri: Uri) = calistir("Excel dosyası kaydedildi") {
        val b = excelBaytlari()
        withContext(Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(b) } }
    }

    fun excelPaylas() = calistir {
        paylas(dosyaAdi("xlsx"), excelBaytlari(), "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Ürün Takip listesi")
    }

    // ---------- Yedek ----------
    private suspend fun yedek(): String {
        val o = o() ?: error("Oturum yok")
        return bulut.yedekJson(o, depolar.value, urunler.value, partiler.value, _ayarlar.value)
    }

    fun yedekAl(uri: Uri) = calistir("Yedek telefona kaydedildi") {
        val json = yedek()
        withContext(Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) } }
    }

    fun yedekPaylas() = calistir {
        paylas("Urun_Takip_Yedek_${LocalDate.now()}.json", yedek().toByteArray(), "application/json", "Ürün Takip yedeği")
    }

    fun yedektenYukle(uri: Uri) {
        val o = yonetimGerekli() ?: return
        viewModelScope.launch {
            _islemde.value = true
            runCatching {
                val json = withContext(Dispatchers.IO) {
                    ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                }
                bulut.yedektenYukle(o, json, depolar.value, urunler.value, partiler.value)
            }.onSuccess {
                depoSuzgeci.value = null; durumSuzgeci.value = null
                mesaj("Yedek yüklendi: $it ürün")
            }.onFailure { mesaj("Yedek yüklenemedi: ${it.message}") }
            _islemde.value = false
        }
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
