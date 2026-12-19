package com.yemekhane.uruntakip.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.WriteBatch
import com.yemekhane.uruntakip.yerel.AppDatabase
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

/** Ekranlara bildirilecek yazma hataları için. */
fun interface HataBildir { fun bildir(mesaj: String) }

/** Başlangıçta buluta ne yüklenecek. */
enum class BaslangicKaynak { YEREL, BASLANGIC_LISTESI, BOS }

/**
 * Firebase Firestore üzerinde ortak veri.
 * Yapı: isletmeler/{kod}/{depolar|urunler|partiler|hareketler|kullanicilar}
 * Yazmalar beklenmez: internet yokken de telefonda hemen görünür, bağlantı gelince gönderilir.
 */
class Bulut(private val ctx: Context, private val prefs: Prefs) {

    /** google-services.json ile derlenmediyse false olur. */
    val ayarli: Boolean = FirebaseApp.getApps(ctx).isNotEmpty() || runCatching { FirebaseApp.initializeApp(ctx) != null }.getOrDefault(false)

    private val db by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    var hataBildir: HataBildir = HataBildir { }

    private fun isletme(kod: String) = db.collection("isletmeler").document(kod)
    private fun kodlar() = db.collection("kodlar")
    private fun koleksiyon(kod: String, ad: String): CollectionReference = isletme(kod).collection(ad)

    private fun simdi() = System.currentTimeMillis()

    private suspend fun girisYap(): String {
        auth.currentUser?.let { return it.uid }
        return withTimeout(20_000) { auth.signInAnonymously().await() }.user!!.uid
    }

    private fun hataMetni(e: Exception?): String {
        val m = e?.message ?: return "Bilinmeyen hata"
        return when {
            m.contains("PERMISSION_DENIED") -> "Bu işlem için yetkiniz yok"
            m.contains("UNAVAILABLE") || m.contains("offline", true) -> "İnternet bağlantısı yok"
            else -> m
        }
    }

    private fun gonder(b: WriteBatch) {
        b.commit().addOnFailureListener { hataBildir.bildir(hataMetni(it)) }
    }

    // ---------- Oturum ----------

    /** Kayıtlı işletmeye yeniden bağlanır. Üyelik silinmişse null döner. */
    suspend fun oturumYukle(): Oturum? {
        val kod = prefs.kod ?: return null
        val uid = girisYap()
        val uye = isletme(kod).collection("kullanicilar").document(uid).get().await()
        if (!uye.exists()) { prefs.kod = null; return null }
        val isl = runCatching { isletme(kod).get().await() }.getOrNull()
        return Oturum(kod, isl?.getString("ad") ?: kod, uid, uye.getString("ad") ?: prefs.ad,
            uye.getString("rol") ?: Rol.KULLANICI, isl?.getString("katilmaKodu") ?: kod)
    }

    fun cikis() { prefs.kod = null }

    private fun rastgeleKod(): String {
        val harfler = "ABCDEFGHJKLMNPRSTUVYZ23456789"
        return (1..6).map { harfler.random() }.joinToString("")
    }

    /** Yeni işletme açar; açan kişi yönetici olur. Yönetici kodunu da döndürür. */
    suspend fun isletmeKur(isletmeAdi: String, kisiAdi: String, kaynak: BaslangicKaynak): Pair<Oturum, String> {
        val uid = girisYap()
        var kod = rastgeleKod()
        repeat(5) {
            if (!isletme(kod).get().await().exists() && !kodlar().document(kod).get().await().exists()) return@repeat
            kod = rastgeleKod()
        }
        val yoneticiKodu = (100000..999999).random().toString()
        val b = db.batch()
        b.set(isletme(kod), mapOf("ad" to isletmeAdi.trim(), "kuranUid" to uid, "kurulus" to simdi(), "katilmaKodu" to kod))
        b.set(kodlar().document(kod), mapOf("isletme" to kod))
        b.set(isletme(kod).collection("gizli").document("ayar"), mapOf("yoneticiKodu" to yoneticiKodu))
        b.set(isletme(kod).collection("kullanicilar").document(uid),
            mapOf("ad" to kisiAdi.trim(), "rol" to Rol.YONETICI, "katilma" to simdi(), "katilmaKodu" to kod))
        withTimeout(30_000) { b.commit().await() }
        prefs.kod = kod; prefs.ad = kisiAdi.trim()
        val oturum = Oturum(kod, isletmeAdi.trim(), uid, kisiAdi.trim(), Rol.YONETICI)
        baslangicYukle(oturum, kaynak)
        return oturum to yoneticiKodu
    }

    /** Var olan işletmeye katılır. Yönetici kodu doğruysa yönetici olarak katılır. */
    suspend fun katil(kodHam: String, kisiAdi: String, yoneticiKodu: String?): Oturum {
        val girilen = kodHam.trim().uppercase()
        val uid = girisYap()
        // Kod → işletme eşlemesi. Kod değiştirilince eski kayıt silinir, eski kodla girilemez.
        val eslesme = withTimeout(20_000) { kodlar().document(girilen).get().await() }
        val kod = eslesme.getString("isletme") ?: error("Bu kodla bir işletme bulunamadı. Kodu yöneticiden yeniden isteyin.")
        val isl = withTimeout(20_000) { isletme(kod).get().await() }
        require(isl.exists()) { "Bu kodla bir işletme bulunamadı" }
        val uyeRef = isletme(kod).collection("kullanicilar").document(uid)
        val rol = if (yoneticiKodu.isNullOrBlank()) Rol.KULLANICI else Rol.YONETICI
        val b = db.batch()
        if (rol == Rol.YONETICI) {
            b.set(isletme(kod).collection("yoneticiKanit").document(uid), mapOf("kod" to yoneticiKodu!!.trim()))
        }
        b.set(uyeRef, mapOf("ad" to kisiAdi.trim(), "rol" to rol, "katilma" to simdi(), "katilmaKodu" to girilen))
        try {
            withTimeout(20_000) { b.commit().await() }
        } catch (e: Exception) {
            if (rol == Rol.YONETICI && e.message?.contains("PERMISSION_DENIED") == true) error("Yönetici kodu yanlış")
            throw e
        }
        prefs.kod = kod; prefs.ad = kisiAdi.trim()
        return Oturum(kod, isl.getString("ad") ?: kod, uid, kisiAdi.trim(), rol, girilen)
    }

    /** Yeni katılma kodu üretir, eskisini geçersiz kılar. Mevcut üyeler etkilenmez. İnternet gerekir. */
    suspend fun katilmaKodunuDegistir(o: Oturum): String {
        var yeni = rastgeleKod()
        repeat(10) {
            if (!withTimeout(20_000) { kodlar().document(yeni).get().await() }.exists()) return@repeat
            yeni = rastgeleKod()
        }
        val eski = withTimeout(20_000) { isletme(o.kod).get().await() }.getString("katilmaKodu") ?: o.kod
        val b = db.batch()
        b.set(kodlar().document(yeni), mapOf("isletme" to o.kod))
        if (kodlar().document(eski).get().await().getString("isletme") == o.kod) b.delete(kodlar().document(eski))
        b.update(isletme(o.kod), "katilmaKodu", yeni)
        withTimeout(30_000) { b.commit().await() }
        return yeni
    }

    /** İşletme adı ve güncel katılma kodu (kod değişince tüm telefonlarda güncellenir). */
    fun isletmeBilgisi(kod: String): Flow<Pair<String, String>> = callbackFlow {
        val d = isletme(kod).addSnapshotListener { s, _ ->
            if (s != null && s.exists()) trySend((s.getString("ad") ?: kod) to (s.getString("katilmaKodu") ?: kod))
        }
        awaitClose { d.remove() }
    }

    suspend fun yoneticiKodu(kod: String): String? =
        runCatching { isletme(kod).collection("gizli").document("ayar").get().await().getString("yoneticiKodu") }.getOrNull()

    // ---------- Okuma akışları ----------

    private fun <T> akis(q: Query, cevir: (DocumentSnapshot) -> T?): Flow<List<T>> = callbackFlow {
        val dinleyici = q.addSnapshotListener { s, e ->
            if (e != null) { hataBildir.bildir(hataMetni(e)); return@addSnapshotListener }
            if (s != null) trySend(s.documents.mapNotNull { runCatching { cevir(it) }.getOrNull() })
        }
        awaitClose { dinleyici.remove() }
    }

    private fun DocumentSnapshot.sayi(ad: String): Double = (get(ad) as? Number)?.toDouble() ?: 0.0
    private fun DocumentSnapshot.uzun(ad: String): Long? = (get(ad) as? Number)?.toLong()

    fun depolar(kod: String) = akis(koleksiyon(kod, "depolar")) { Depo(it.id, it.getString("ad") ?: "") }

    fun urunler(kod: String) = akis(koleksiyon(kod, "urunler")) {
        Urun(it.id, it.getString("ad") ?: "", it.getString("grup") ?: "Diğer", it.getString("birim") ?: "ADET", it.getString("depoId") ?: "")
    }

    fun partiler(kod: String) = akis(koleksiyon(kod, "partiler")) {
        Parti(it.id, it.getString("urunId") ?: "", it.sayi("miktar"), it.uzun("miat"), it.uzun("girisGunu") ?: 0)
    }

    private fun hareketCevir(it: DocumentSnapshot) = Hareket(
        it.id, it.getString("urunId") ?: "", it.getString("tip") ?: HareketTip.DUZELTME, it.sayi("miktar"), it.uzun("miat"),
        it.uzun("zaman") ?: 0, it.getString("aciklama") ?: "", it.getString("kisi") ?: "", it.getString("uid") ?: "",
    )

    fun urunHareketleri(kod: String, urunId: String) =
        akis(koleksiyon(kod, "hareketler").whereEqualTo("urunId", urunId), ::hareketCevir)

    suspend fun tumHareketler(kod: String): List<Hareket> =
        koleksiyon(kod, "hareketler").get().await().documents.map(::hareketCevir).sortedByDescending { it.zaman }

    fun kullanicilar(kod: String) = akis(koleksiyon(kod, "kullanicilar")) {
        Kullanici(it.id, it.getString("ad") ?: "", it.getString("rol") ?: Rol.KULLANICI, it.uzun("katilma") ?: 0)
    }

    /** Kendi üyelik kaydım: yetki değişince ya da çıkarılınca ekran güncellenir. */
    fun benim(kod: String, uid: String): Flow<Kullanici?> = callbackFlow {
        val d = isletme(kod).collection("kullanicilar").document(uid).addSnapshotListener { s, e ->
            if (e != null || s == null) return@addSnapshotListener
            when {
                s.exists() -> trySend(Kullanici(s.id, s.getString("ad") ?: "", s.getString("rol") ?: Rol.KULLANICI, 0))
                !s.metadata.isFromCache -> trySend(null) // sunucuda kaydı yok: çıkarılmış
            }
        }
        awaitClose { d.remove() }
    }

    // ---------- Yazma yardımcıları ----------

    private fun hareket(o: Oturum, urunId: String, tip: String, miktar: Double, miat: Long?, aciklama: String) = mapOf(
        "urunId" to urunId, "tip" to tip, "miktar" to miktar, "miat" to miat, "zaman" to simdi(),
        "aciklama" to aciklama, "kisi" to o.ad, "uid" to o.uid,
    )

    private fun yeniId(o: Oturum, ad: String) = koleksiyon(o.kod, ad).document()

    /** Çok sayıda yazmayı 400'lük paketlere bölerek gönderir. */
    private inner class Paketci(private val bekle: Boolean) {
        private var b = db.batch()
        private var n = 0
        private val bekleyenler = ArrayList<com.google.android.gms.tasks.Task<Void>>()
        fun set(ref: com.google.firebase.firestore.DocumentReference, v: Map<String, Any?>) { b.set(ref, v); say() }
        fun sil(ref: com.google.firebase.firestore.DocumentReference) { b.delete(ref); say() }
        private fun say() { if (++n >= 400) bosalt() }
        private fun bosalt() {
            if (n == 0) return
            val t = b.commit()
            if (bekle) bekleyenler += t else t.addOnFailureListener { hataBildir.bildir(hataMetni(it)) }
            b = db.batch(); n = 0
        }
        suspend fun bitir() {
            bosalt()
            bekleyenler.forEach { withTimeout(60_000) { it.await() } }
        }
    }

    // ---------- Başlangıç verisi ----------

    private suspend fun baslangicYukle(o: Oturum, kaynak: BaslangicKaynak) {
        val p = Paketci(bekle = false)
        val bugun = bugunGun()
        when (kaynak) {
            BaslangicKaynak.BOS -> p.set(yeniId(o, "depolar"), mapOf("ad" to SeedData.VARSAYILAN_DEPO))
            BaslangicKaynak.BASLANGIC_LISTESI -> {
                val depo = yeniId(o, "depolar")
                p.set(depo, mapOf("ad" to SeedData.VARSAYILAN_DEPO))
                val urunler = HashMap<String, String>()
                for (s in SeedData.satirlar) {
                    val k = sadele(s.grup) + "|" + sadele(s.ad) + "|" + sadele(s.birim)
                    val uid = urunler.getOrPut(k) {
                        val r = yeniId(o, "urunler")
                        p.set(r, mapOf("ad" to s.ad, "grup" to s.grup, "birim" to s.birim, "depoId" to depo.id)); r.id
                    }
                    if (s.miktar > 0) p.set(yeniId(o, "partiler"),
                        mapOf("urunId" to uid, "miktar" to s.miktar, "miat" to s.miat, "girisGunu" to bugun))
                }
            }
            BaslangicKaynak.YEREL -> {
                val dao = AppDatabase.al(ctx).dao()
                val depoMap = HashMap<Long, String>()
                dao.depolar().forEach { d ->
                    val r = yeniId(o, "depolar"); p.set(r, mapOf("ad" to d.ad)); depoMap[d.id] = r.id
                }
                if (depoMap.isEmpty()) {
                    val r = yeniId(o, "depolar"); p.set(r, mapOf("ad" to SeedData.VARSAYILAN_DEPO)); depoMap[0] = r.id
                }
                val urunMap = HashMap<Long, String>()
                dao.urunler().forEach { u ->
                    val r = yeniId(o, "urunler")
                    p.set(r, mapOf("ad" to u.ad, "grup" to u.grup, "birim" to u.birim,
                        "depoId" to (depoMap[u.depoId] ?: depoMap.values.first())))
                    urunMap[u.id] = r.id
                }
                dao.partiler().forEach { pt ->
                    val uid = urunMap[pt.urunId] ?: return@forEach
                    p.set(yeniId(o, "partiler"), mapOf("urunId" to uid, "miktar" to pt.miktar, "miat" to pt.miat, "girisGunu" to pt.girisGunu))
                }
                dao.hareketler().forEach { h ->
                    val uid = urunMap[h.urunId] ?: return@forEach
                    p.set(yeniId(o, "hareketler"), mapOf("urunId" to uid, "tip" to h.tip, "miktar" to h.miktar, "miat" to h.miat,
                        "zaman" to h.zaman, "aciklama" to h.aciklama, "kisi" to o.ad, "uid" to o.uid))
                }
            }
        }
        p.bitir()
    }

    /** Bu telefonda daha önce tek kişilik sürümle girilmiş ürün sayısı. */
    suspend fun yerelUrunSayisi(): Int = runCatching { AppDatabase.al(ctx).dao().urunler().size }.getOrDefault(0)

    // ---------- Depolar ----------

    fun depoEkle(o: Oturum, ad: String) {
        val b = db.batch(); b.set(yeniId(o, "depolar"), mapOf("ad" to ad.trim())); gonder(b)
    }

    fun depoGuncelle(o: Oturum, d: Depo, ad: String) {
        val b = db.batch(); b.update(koleksiyon(o.kod, "depolar").document(d.id), "ad", ad.trim()); gonder(b)
    }

    suspend fun depoSil(o: Oturum, id: String, tasinacak: String?, urunler: List<Urun>, partiler: List<Parti>) {
        val p = Paketci(bekle = false)
        val icindekiler = urunler.filter { it.depoId == id }
        if (tasinacak != null) {
            val b = db.batch()
            icindekiler.forEach { b.update(koleksiyon(o.kod, "urunler").document(it.id), "depoId", tasinacak) }
            b.delete(koleksiyon(o.kod, "depolar").document(id))
            gonder(b)
            return
        }
        icindekiler.forEach { u ->
            partiler.filter { it.urunId == u.id }.forEach { p.sil(koleksiyon(o.kod, "partiler").document(it.id)) }
            p.sil(koleksiyon(o.kod, "urunler").document(u.id))
        }
        p.sil(koleksiyon(o.kod, "depolar").document(id))
        p.bitir()
    }

    // ---------- Ürünler ----------

    fun urunEkle(o: Oturum, ad: String, grup: String, birim: String, depoId: String, miktar: Double, miat: Long?): String {
        val b = db.batch()
        val r = yeniId(o, "urunler")
        b.set(r, mapOf("ad" to ad.trim(), "grup" to grup.trim().ifBlank { "Diğer" }, "birim" to birim.trim(), "depoId" to depoId))
        if (miktar > 0) {
            b.set(yeniId(o, "partiler"), mapOf("urunId" to r.id, "miktar" to miktar, "miat" to miat, "girisGunu" to bugunGun()))
            b.set(yeniId(o, "hareketler"), hareket(o, r.id, HareketTip.GIRIS, miktar, miat, "İlk stok"))
        }
        gonder(b)
        return r.id
    }

    fun urunGuncelle(o: Oturum, u: Urun) {
        val b = db.batch()
        b.set(koleksiyon(o.kod, "urunler").document(u.id), mapOf(
            "ad" to u.ad.trim(), "grup" to u.grup.trim().ifBlank { "Diğer" }, "birim" to u.birim.trim(), "depoId" to u.depoId))
        gonder(b)
    }

    suspend fun urunSil(o: Oturum, id: String, partiler: List<Parti>) {
        val p = Paketci(bekle = false)
        partiler.filter { it.urunId == id }.forEach { p.sil(koleksiyon(o.kod, "partiler").document(it.id)) }
        runCatching {
            koleksiyon(o.kod, "hareketler").whereEqualTo("urunId", id).get().await().documents.forEach { p.sil(it.reference) }
        }
        p.sil(koleksiyon(o.kod, "urunler").document(id))
        p.bitir()
    }

    // ---------- Stok ----------

    /** Aynı miat tarihli parti varsa üstüne ekler (sayaç olarak, aynı anda yapılan işlemler kaybolmaz). */
    fun stokGirisi(o: Oturum, urunId: String, miktar: Double, miat: Long?, aciklama: String, partiler: List<Parti>) {
        val b = db.batch()
        val mevcut = partiler.firstOrNull { it.urunId == urunId && it.miat == miat && it.miktar > 1e-9 }
        if (mevcut != null) b.update(koleksiyon(o.kod, "partiler").document(mevcut.id), "miktar", FieldValue.increment(miktar))
        else b.set(yeniId(o, "partiler"), mapOf("urunId" to urunId, "miktar" to miktar, "miat" to miat, "girisGunu" to bugunGun()))
        b.set(yeniId(o, "hareketler"), hareket(o, urunId, HareketTip.GIRIS, miktar, miat, aciklama.ifBlank { "Stok girişi" }))
        gonder(b)
    }

    /** partiId null ise miadı en yakın partiden başlayarak düşer. Biten partiler silinir. */
    fun stokDus(o: Oturum, urunId: String, partiId: String?, miktar: Double, aciklama: String, partiler: List<Parti>) {
        val urununkiler = partiler.filter { it.urunId == urunId && it.miktar > 1e-9 }
        val sirali = if (partiId != null) urununkiler.filter { it.id == partiId }
        else urununkiler.sortedWith(compareBy(nullsLast()) { it.miat })
        val mevcut = sirali.sumOf { it.miktar }
        require(miktar <= mevcut + 1e-9) { "Stokta yalnızca ${miktarYaz(mevcut)} var" }
        val b = db.batch()
        var kalan = miktar
        for (p in sirali) {
            if (kalan <= 1e-9) break
            val dus = minOf(kalan, p.miktar)
            val ref = koleksiyon(o.kod, "partiler").document(p.id)
            if (p.miktar - dus <= 1e-9) b.update(ref, "miktar", 0.0) else b.update(ref, "miktar", FieldValue.increment(-dus))
            b.set(yeniId(o, "hareketler"), hareket(o, urunId, HareketTip.CIKIS, dus, p.miat, aciklama.ifBlank { "Stoktan düşüldü" }))
            kalan -= dus
        }
        gonder(b)
    }

    /**
     * Depolar arası transfer.
     * - Ürünün tüm stoğu taşınıyor ve hedef depoda aynı ürün yoksa ürün olduğu gibi taşınır (geçmişiyle birlikte).
     * - Aksi hâlde miktar kaynaktan düşülür, hedef depodaki aynı ürünün aynı miatlı partisine eklenir
     *   (hedefte ürün yoksa aynı ad/grup/birimle açılır).
     * partiId null ise miadı en yakın partiden başlanır. Hedef depo adını döndürür.
     */
    fun transfer(
        o: Oturum, urun: Urun, hedefDepo: Depo, kaynakDepoAdi: String, partiId: String?, miktar: Double, aciklama: String,
        urunler: List<Urun>, partiler: List<Parti>,
    ) {
        require(hedefDepo.id != urun.depoId) { "Ürün zaten bu depoda" }
        val urununkiler = partiler.filter { it.urunId == urun.id && it.miktar > 1e-9 }
        val sirali = if (partiId != null) urununkiler.filter { it.id == partiId }
        else urununkiler.sortedWith(compareBy(nullsLast()) { it.miat })
        val mevcut = sirali.sumOf { it.miktar }
        require(miktar > 0 && miktar <= mevcut + 1e-9) { "Stokta yalnızca ${miktarYaz(mevcut)} ${urun.birim} var" }
        val not = aciklama.trim().let { if (it.isBlank()) "" else " · $it" }
        val hedefUrun = urunler.firstOrNull {
            it.depoId == hedefDepo.id && sadele(it.ad) == sadele(urun.ad) && sadele(it.birim) == sadele(urun.birim)
        }
        val toplam = urununkiler.sumOf { it.miktar }
        val b = db.batch()

        if (hedefUrun == null && miktar >= toplam - 1e-9) {
            // Tüm stok taşınıyor: ürünü hedef depoya al.
            b.update(koleksiyon(o.kod, "urunler").document(urun.id), "depoId", hedefDepo.id)
            b.set(yeniId(o, "hareketler"), hareket(o, urun.id, HareketTip.TRANSFER, toplam, urununkiler.mapNotNull { it.miat }.minOrNull(),
                "Tüm stok: $kaynakDepoAdi → ${hedefDepo.ad}$not"))
            gonder(b)
            return
        }

        val hedefId = hedefUrun?.id ?: yeniId(o, "urunler").also {
            b.set(it, mapOf("ad" to urun.ad, "grup" to urun.grup, "birim" to urun.birim, "depoId" to hedefDepo.id))
        }.id
        // Hedefteki miat → parti (aynı işlemde açılan yeni partiler de burada tutulur).
        val hedefPartiler = HashMap<Long?, String>()
        partiler.filter { it.urunId == hedefId && it.miktar > 1e-9 }.forEach { hedefPartiler[it.miat] = it.id }
        val yeniPartiMiktar = HashMap<String, Double>()

        var kalan = miktar
        for (p in sirali) {
            if (kalan <= 1e-9) break
            val tasi = minOf(kalan, p.miktar)
            val kaynakRef = koleksiyon(o.kod, "partiler").document(p.id)
            if (p.miktar - tasi <= 1e-9) b.update(kaynakRef, "miktar", 0.0) else b.update(kaynakRef, "miktar", FieldValue.increment(-tasi))

            val varOlan = hedefPartiler[p.miat]
            when {
                varOlan != null && varOlan in yeniPartiMiktar -> {
                    val m = yeniPartiMiktar[varOlan]!! + tasi
                    yeniPartiMiktar[varOlan] = m
                    b.set(koleksiyon(o.kod, "partiler").document(varOlan),
                        mapOf("urunId" to hedefId, "miktar" to m, "miat" to p.miat, "girisGunu" to bugunGun()))
                }
                varOlan != null -> b.update(koleksiyon(o.kod, "partiler").document(varOlan), "miktar", FieldValue.increment(tasi))
                else -> {
                    val r = yeniId(o, "partiler")
                    b.set(r, mapOf("urunId" to hedefId, "miktar" to tasi, "miat" to p.miat, "girisGunu" to bugunGun()))
                    hedefPartiler[p.miat] = r.id; yeniPartiMiktar[r.id] = tasi
                }
            }
            b.set(yeniId(o, "hareketler"), hareket(o, urun.id, HareketTip.TRANSFER, -tasi, p.miat, "→ ${hedefDepo.ad}$not"))
            b.set(yeniId(o, "hareketler"), hareket(o, hedefId, HareketTip.TRANSFER, tasi, p.miat, "← $kaynakDepoAdi$not"))
            kalan -= tasi
        }
        gonder(b)
    }

    /** Miktarı sıfıra inmiş partileri temizler. */
    fun bosPartileriTemizle(o: Oturum, partiler: List<Parti>) {
        val bos = partiler.filter { it.miktar <= 1e-9 }
        if (bos.isEmpty()) return
        val b = db.batch()
        bos.take(400).forEach { b.delete(koleksiyon(o.kod, "partiler").document(it.id)) }
        b.commit()
    }

    fun partiDuzenle(o: Oturum, p: Parti, miktar: Double, miat: Long?) {
        val b = db.batch()
        val ref = koleksiyon(o.kod, "partiler").document(p.id)
        b.set(ref, mapOf("urunId" to p.urunId, "miktar" to miktar, "miat" to miat, "girisGunu" to p.girisGunu))
        val notlar = buildList {
            if (miktar != p.miktar) add("miktar ${miktarYaz(p.miktar)} → ${miktarYaz(miktar)}")
            if (miat != p.miat) add("miat ${tarihYaz(p.miat)} → ${tarihYaz(miat)}")
        }
        if (notlar.isNotEmpty()) b.set(yeniId(o, "hareketler"),
            hareket(o, p.urunId, HareketTip.DUZELTME, miktar - p.miktar, miat, "Düzeltme: " + notlar.joinToString(", ")))
        gonder(b)
    }

    fun partiSil(o: Oturum, p: Parti) {
        val b = db.batch()
        b.delete(koleksiyon(o.kod, "partiler").document(p.id))
        b.set(yeniId(o, "hareketler"), hareket(o, p.urunId, HareketTip.DUZELTME, -p.miktar, p.miat, "Parti silindi"))
        gonder(b)
    }

    // ---------- Kullanıcılar ----------

    fun rolDegistir(o: Oturum, k: Kullanici, rol: String) {
        val b = db.batch(); b.update(koleksiyon(o.kod, "kullanicilar").document(k.uid), "rol", rol); gonder(b)
    }

    fun kullaniciCikar(o: Oturum, k: Kullanici) {
        val b = db.batch(); b.delete(koleksiyon(o.kod, "kullanicilar").document(k.uid)); gonder(b)
    }

    fun adDegistir(o: Oturum, ad: String) {
        prefs.ad = ad.trim()
        val b = db.batch(); b.update(koleksiyon(o.kod, "kullanicilar").document(o.uid), "ad", ad.trim()); gonder(b)
    }

    // ---------- Excel ----------

    suspend fun excelUygula(
        o: Oturum, plan: ExcelPlan, mod: AktarmaModu, varsayilanDepoId: String?,
        depolar: List<Depo>, urunler: List<Urun>, partiler: List<Parti>,
    ): Int {
        val p = Paketci(bekle = true)
        val urunHaritasi = HashMap<Triple<String, String, String>, String>()
        val partiHaritasi = HashMap<Pair<String, Long?>, Pair<String, Double>>()
        if (mod == AktarmaModu.DEGISTIR) {
            partiler.forEach { p.sil(koleksiyon(o.kod, "partiler").document(it.id)) }
            urunler.forEach { p.sil(koleksiyon(o.kod, "urunler").document(it.id)) }
            koleksiyon(o.kod, "hareketler").get().await().documents.forEach { p.sil(it.reference) }
        } else {
            urunler.forEach { urunHaritasi[Triple(it.depoId, sadele(it.ad), sadele(it.birim))] = it.id }
            partiler.filter { it.miktar > 1e-9 }.forEach { partiHaritasi[it.urunId to it.miat] = it.id to it.miktar }
        }
        val depoHaritasi = depolar.associate { sadele(it.ad) to it.id }.toMutableMap()
        val bugun = bugunGun()
        var eklenen = 0
        for (s in plan.satirlar) {
            val depoId = s.depo?.let { ad ->
                depoHaritasi.getOrPut(sadele(ad)) { yeniId(o, "depolar").also { p.set(it, mapOf("ad" to ad.trim())) }.id }
            } ?: varsayilanDepoId ?: depoHaritasi.values.firstOrNull()
                ?: yeniId(o, "depolar").also { p.set(it, mapOf("ad" to SeedData.VARSAYILAN_DEPO)) }.id
                    .also { depoHaritasi[sadele(SeedData.VARSAYILAN_DEPO)] = it }
            val k = Triple(depoId, sadele(s.ad), sadele(s.birim))
            val urunId = urunHaritasi.getOrPut(k) {
                yeniId(o, "urunler").also {
                    p.set(it, mapOf("ad" to s.ad, "grup" to s.grup, "birim" to s.birim, "depoId" to depoId))
                }.id
            }
            if (s.miktar > 0) {
                val pk = urunId to s.miat
                val var_ = partiHaritasi[pk]
                val ref = if (var_ != null) koleksiyon(o.kod, "partiler").document(var_.first) else yeniId(o, "partiler")
                val yeniMiktar = (var_?.second ?: 0.0) + s.miktar
                p.set(ref, mapOf("urunId" to urunId, "miktar" to yeniMiktar, "miat" to s.miat, "girisGunu" to bugun))
                partiHaritasi[pk] = ref.id to yeniMiktar
                p.set(yeniId(o, "hareketler"), hareket(o, urunId, HareketTip.GIRIS, s.miktar, s.miat, "Excel'den aktarıldı (${plan.dosyaAdi})"))
                eklenen++
            }
        }
        p.bitir()
        return eklenen
    }

    // ---------- Yedekleme ----------

    suspend fun yedekJson(o: Oturum, depolar: List<Depo>, urunler: List<Urun>, partiler: List<Parti>, ayarlar: Ayarlar): String {
        val hareketler = tumHareketler(o.kod)
        val j = JSONObject()
        j.put("uygulama", "Ürün Takip").put("surum", 2).put("tarih", simdi()).put("isletme", o.isletmeAdi)
        j.put("depolar", JSONArray().apply { depolar.forEach { put(JSONObject().put("id", it.id).put("ad", it.ad)) } })
        j.put("urunler", JSONArray().apply {
            urunler.forEach { put(JSONObject().put("id", it.id).put("ad", it.ad).put("grup", it.grup).put("birim", it.birim).put("depoId", it.depoId)) }
        })
        j.put("partiler", JSONArray().apply {
            partiler.filter { it.miktar > 1e-9 }.forEach {
                put(JSONObject().put("id", it.id).put("urunId", it.urunId).put("miktar", it.miktar)
                    .put("miat", it.miat ?: JSONObject.NULL).put("girisGunu", it.girisGunu))
            }
        })
        j.put("hareketler", JSONArray().apply {
            hareketler.forEach {
                put(JSONObject().put("id", it.id).put("urunId", it.urunId).put("tip", it.tip).put("miktar", it.miktar)
                    .put("miat", it.miat ?: JSONObject.NULL).put("zaman", it.zaman).put("aciklama", it.aciklama)
                    .put("kisi", it.kisi).put("uid", it.uid))
            }
        })
        j.put("ayarlar", JSONObject().put("tema", ayarlar.tema).put("uyariGun", ayarlar.uyariGun))
        return j.toString(1)
    }

    /** Yedeği buluta yükler; mevcut ortak verinin yerine geçer. */
    suspend fun yedektenYukle(o: Oturum, json: String, depolar: List<Depo>, urunler: List<Urun>, partiler: List<Parti>): Int {
        val j = JSONObject(json)
        require(j.has("urunler") && j.has("depolar")) { "Bu dosya bir Ürün Takip yedeği değil" }
        fun JSONObject.miat(): Long? = if (isNull("miat")) null else getLong("miat")
        fun JSONObject.kimlik(ad: String) = get(ad).toString()
        val p = Paketci(bekle = true)
        partiler.forEach { p.sil(koleksiyon(o.kod, "partiler").document(it.id)) }
        urunler.forEach { p.sil(koleksiyon(o.kod, "urunler").document(it.id)) }
        depolar.forEach { p.sil(koleksiyon(o.kod, "depolar").document(it.id)) }
        koleksiyon(o.kod, "hareketler").get().await().documents.forEach { p.sil(it.reference) }
        // Eski yedeklerdeki sayı kimlikler metne çevrilir.
        val dj = j.getJSONArray("depolar")
        for (i in 0 until dj.length()) dj.getJSONObject(i).let {
            p.set(koleksiyon(o.kod, "depolar").document("d" + it.kimlik("id")), mapOf("ad" to it.getString("ad")))
        }
        val uj = j.getJSONArray("urunler")
        for (i in 0 until uj.length()) uj.getJSONObject(i).let {
            p.set(koleksiyon(o.kod, "urunler").document("u" + it.kimlik("id")), mapOf(
                "ad" to it.getString("ad"), "grup" to it.optString("grup", "Diğer"), "birim" to it.optString("birim", "ADET"),
                "depoId" to "d" + it.kimlik("depoId")))
        }
        val pj = j.optJSONArray("partiler") ?: JSONArray()
        for (i in 0 until pj.length()) pj.getJSONObject(i).let {
            p.set(koleksiyon(o.kod, "partiler").document("p" + it.kimlik("id")), mapOf(
                "urunId" to "u" + it.kimlik("urunId"), "miktar" to it.getDouble("miktar"), "miat" to it.miat(),
                "girisGunu" to it.optLong("girisGunu", bugunGun())))
        }
        val hj = j.optJSONArray("hareketler") ?: JSONArray()
        for (i in 0 until hj.length()) hj.getJSONObject(i).let {
            p.set(koleksiyon(o.kod, "hareketler").document("h" + it.kimlik("id")), mapOf(
                "urunId" to "u" + it.kimlik("urunId"), "tip" to it.getString("tip"), "miktar" to it.getDouble("miktar"),
                "miat" to it.miat(), "zaman" to it.getLong("zaman"), "aciklama" to it.optString("aciklama", ""),
                "kisi" to it.optString("kisi", ""), "uid" to it.optString("uid", o.uid).ifBlank { o.uid }))
        }
        p.bitir()
        return uj.length()
    }
}
