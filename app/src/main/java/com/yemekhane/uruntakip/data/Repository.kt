package com.yemekhane.uruntakip.data

import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject

class Repository(private val db: AppDatabase, private val prefs: Prefs) {
    private val dao = db.dao()

    val depolar = dao.depolarAkis()
    val urunler = dao.urunlerAkis()
    val partiler = dao.partilerAkis()
    val hareketler = dao.hareketlerAkis()

    private fun simdi() = System.currentTimeMillis()

    /** İlk açılışta Excel'deki listeyi "Ana Depo"ya yükler. */
    suspend fun ilkKurulum() {
        if (prefs.kuruldu) return
        db.withTransaction {
            if (dao.depolar().isEmpty()) {
                val depoId = dao.depoEkle(Depo(ad = SeedData.VARSAYILAN_DEPO))
                val bugun = bugunGun()
                val urunIdleri = HashMap<String, Long>()
                for (s in SeedData.satirlar) {
                    val k = sadele(s.grup) + "|" + sadele(s.ad) + "|" + sadele(s.birim)
                    val urunId = urunIdleri.getOrPut(k) {
                        dao.urunEkle(Urun(ad = s.ad, grup = s.grup, birim = s.birim, depoId = depoId))
                    }
                    if (s.miktar > 0) dao.partiEkle(Parti(urunId = urunId, miktar = s.miktar, miat = s.miat, girisGunu = bugun))
                }
            }
        }
        prefs.kuruldu = true
    }

    // ---------- Depolar ----------

    suspend fun depoEkle(ad: String): Long = dao.depoEkle(Depo(ad = ad.trim()))

    suspend fun depoGuncelle(d: Depo, ad: String) = dao.depoGuncelle(d.copy(ad = ad.trim()))

    /** tasinacakDepoId verilirse depodaki ürünler oraya taşınır. */
    suspend fun depoSil(id: Long, tasinacakDepoId: Long?) = db.withTransaction {
        if (tasinacakDepoId != null) dao.urunleriTasi(id, tasinacakDepoId)
        else dao.urunler().filter { it.depoId == id }.forEach { urunSilIc(it.id) }
        dao.depoSil(id)
    }

    // ---------- Ürünler ----------

    suspend fun urunEkle(ad: String, grup: String, birim: String, depoId: Long, miktar: Double, miat: Long?): Long =
        db.withTransaction {
            val id = dao.urunEkle(Urun(ad = ad.trim(), grup = grup.trim().ifBlank { "Diğer" }, birim = birim.trim(), depoId = depoId))
            if (miktar > 0) {
                dao.partiEkle(Parti(urunId = id, miktar = miktar, miat = miat, girisGunu = bugunGun()))
                dao.hareketEkle(Hareket(urunId = id, tip = HareketTip.GIRIS, miktar = miktar, miat = miat, zaman = simdi(), aciklama = "İlk stok"))
            }
            id
        }

    suspend fun urunGuncelle(u: Urun) = dao.urunGuncelle(u.copy(ad = u.ad.trim(), grup = u.grup.trim().ifBlank { "Diğer" }))

    suspend fun urunSil(id: Long) = db.withTransaction { urunSilIc(id) }

    private suspend fun urunSilIc(id: Long) {
        dao.urunPartileriniSil(id)
        dao.urunHareketleriniSil(id)
        dao.urunSil(id)
    }

    // ---------- Stok ----------

    /** Aynı miat tarihli parti varsa üstüne ekler, yoksa yeni parti açar. */
    suspend fun stokGirisi(urunId: Long, miktar: Double, miat: Long?, aciklama: String) = db.withTransaction {
        val mevcut = dao.urunPartileri(urunId).firstOrNull { it.miat == miat }
        if (mevcut != null) dao.partiGuncelle(mevcut.copy(miktar = mevcut.miktar + miktar))
        else dao.partiEkle(Parti(urunId = urunId, miktar = miktar, miat = miat, girisGunu = bugunGun()))
        dao.hareketEkle(Hareket(urunId = urunId, tip = HareketTip.GIRIS, miktar = miktar, miat = miat, zaman = simdi(),
            aciklama = aciklama.ifBlank { "Stok girişi" }))
    }

    /**
     * Stoktan düşer. partiId null ise miadı en yakın partiden başlayarak düşer.
     * Biten partiler silinir. Stoktan fazlası istenirse hata verir.
     */
    suspend fun stokDus(urunId: Long, partiId: Long?, miktar: Double, aciklama: String) = db.withTransaction {
        val partiler = dao.urunPartileri(urunId)
        val sirali = if (partiId != null) listOfNotNull(partiler.firstOrNull { it.id == partiId })
        else partiler.sortedWith(compareBy(nullsLast()) { it.miat })
        val mevcut = sirali.sumOf { it.miktar }
        require(miktar <= mevcut + 1e-9) { "Stokta yalnızca ${miktarYaz(mevcut)} var" }
        var kalan = miktar
        for (p in sirali) {
            if (kalan <= 1e-9) break
            val dus = minOf(kalan, p.miktar)
            val yeni = p.miktar - dus
            if (yeni <= 1e-9) dao.partiSil(p) else dao.partiGuncelle(p.copy(miktar = yeni))
            dao.hareketEkle(Hareket(urunId = urunId, tip = HareketTip.CIKIS, miktar = dus, miat = p.miat, zaman = simdi(),
                aciklama = aciklama.ifBlank { "Stoktan düşüldü" }))
            kalan -= dus
        }
    }

    suspend fun partiDuzenle(p: Parti, miktar: Double, miat: Long?) = db.withTransaction {
        val guncel = dao.parti(p.id) ?: return@withTransaction
        if (miktar <= 1e-9) dao.partiSil(guncel) else dao.partiGuncelle(guncel.copy(miktar = miktar, miat = miat))
        val notlar = buildList {
            if (miktar != guncel.miktar) add("miktar ${miktarYaz(guncel.miktar)} → ${miktarYaz(miktar)}")
            if (miat != guncel.miat) add("miat ${tarihYaz(guncel.miat)} → ${tarihYaz(miat)}")
        }
        if (notlar.isNotEmpty()) {
            dao.hareketEkle(Hareket(urunId = guncel.urunId, tip = HareketTip.DUZELTME, miktar = miktar - guncel.miktar,
                miat = miat, zaman = simdi(), aciklama = "Düzeltme: " + notlar.joinToString(", ")))
        }
    }

    suspend fun partiSil(p: Parti) = db.withTransaction {
        dao.partiSil(p)
        dao.hareketEkle(Hareket(urunId = p.urunId, tip = HareketTip.DUZELTME, miktar = -p.miktar, miat = p.miat,
            zaman = simdi(), aciklama = "Parti silindi"))
    }

    // ---------- Excel ----------

    suspend fun excelYaz(bugun: Long, uyariGun: Int): ByteArray =
        Excel.yaz(dao.depolar(), dao.urunler(), dao.partiler(), dao.hareketler(), bugun, uyariGun)

    /** Excel satırlarını uygular, eklenen parti sayısını döndürür. */
    suspend fun excelUygula(plan: ExcelPlan, mod: AktarmaModu, varsayilanDepoId: Long?): Int = db.withTransaction {
        if (mod == AktarmaModu.DEGISTIR) {
            dao.tumPartileriSil(); dao.tumHareketleriSil(); dao.tumUrunleriSil()
        }
        val depolar = dao.depolar().associateBy { sadele(it.ad) }.toMutableMap()
        fun depoBul(ad: String?): Long? = ad?.let { depolar[sadele(it)]?.id }
        val urunMap = dao.urunler().associateBy { Triple(it.depoId, sadele(it.ad), sadele(it.birim)) }.toMutableMap()
        val bugun = bugunGun()
        var eklenen = 0
        for (s in plan.satirlar) {
            val depoId = depoBul(s.depo) ?: s.depo?.let { ad ->
                val id = dao.depoEkle(Depo(ad = ad.trim()))
                depolar[sadele(ad)] = Depo(id, ad.trim()); id
            } ?: varsayilanDepoId ?: depolar.values.firstOrNull()?.id
                ?: dao.depoEkle(Depo(ad = SeedData.VARSAYILAN_DEPO)).also { depolar[sadele(SeedData.VARSAYILAN_DEPO)] = Depo(it, SeedData.VARSAYILAN_DEPO) }
            val k = Triple(depoId, sadele(s.ad), sadele(s.birim))
            val urun = urunMap[k] ?: Urun(ad = s.ad, grup = s.grup, birim = s.birim, depoId = depoId).let { u ->
                u.copy(id = dao.urunEkle(u)).also { urunMap[k] = it }
            }
            if (s.miktar > 0) {
                val mevcut = dao.urunPartileri(urun.id).firstOrNull { it.miat == s.miat }
                if (mevcut != null && mod == AktarmaModu.DEGISTIR) dao.partiGuncelle(mevcut.copy(miktar = mevcut.miktar + s.miktar))
                else if (mevcut != null) dao.partiGuncelle(mevcut.copy(miktar = mevcut.miktar + s.miktar))
                else dao.partiEkle(Parti(urunId = urun.id, miktar = s.miktar, miat = s.miat, girisGunu = bugun))
                dao.hareketEkle(Hareket(urunId = urun.id, tip = HareketTip.GIRIS, miktar = s.miktar, miat = s.miat,
                    zaman = simdi(), aciklama = "Excel'den aktarıldı (${plan.dosyaAdi})"))
                eklenen++
            }
        }
        eklenen
    }

    // ---------- Yedekleme ----------

    suspend fun yedekJson(ayarlar: Ayarlar): String {
        val o = JSONObject()
        o.put("uygulama", "Ürün Takip")
        o.put("surum", 1)
        o.put("tarih", simdi())
        o.put("depolar", JSONArray().apply {
            dao.depolar().forEach { put(JSONObject().put("id", it.id).put("ad", it.ad)) }
        })
        o.put("urunler", JSONArray().apply {
            dao.urunler().forEach {
                put(JSONObject().put("id", it.id).put("ad", it.ad).put("grup", it.grup).put("birim", it.birim).put("depoId", it.depoId))
            }
        })
        o.put("partiler", JSONArray().apply {
            dao.partiler().forEach {
                put(JSONObject().put("id", it.id).put("urunId", it.urunId).put("miktar", it.miktar)
                    .put("miat", it.miat ?: JSONObject.NULL).put("girisGunu", it.girisGunu))
            }
        })
        o.put("hareketler", JSONArray().apply {
            dao.hareketler().forEach {
                put(JSONObject().put("id", it.id).put("urunId", it.urunId).put("tip", it.tip).put("miktar", it.miktar)
                    .put("miat", it.miat ?: JSONObject.NULL).put("zaman", it.zaman).put("aciklama", it.aciklama))
            }
        })
        o.put("ayarlar", JSONObject().put("tema", ayarlar.tema).put("uyariGun", ayarlar.uyariGun))
        return o.toString(1)
    }

    /** Yedeği yükler; mevcut verinin yerine geçer. Ürün sayısını döndürür. */
    suspend fun yedektenYukle(json: String): Int {
        val o = JSONObject(json)
        require(o.has("urunler") && o.has("depolar")) { "Bu dosya bir Ürün Takip yedeği değil" }
        fun JSONObject.miat(): Long? = if (isNull("miat")) null else getLong("miat")
        val depolar = o.getJSONArray("depolar")
        val urunler = o.getJSONArray("urunler")
        val partiler = o.optJSONArray("partiler") ?: JSONArray()
        val hareketler = o.optJSONArray("hareketler") ?: JSONArray()
        db.withTransaction {
            dao.tumPartileriSil(); dao.tumHareketleriSil(); dao.tumUrunleriSil(); dao.tumDepolariSil()
            for (i in 0 until depolar.length()) depolar.getJSONObject(i).let {
                dao.depoEkle(Depo(it.getLong("id"), it.getString("ad")))
            }
            for (i in 0 until urunler.length()) urunler.getJSONObject(i).let {
                dao.urunEkle(Urun(it.getLong("id"), it.getString("ad"), it.optString("grup", "Diğer"), it.optString("birim", "ADET"), it.getLong("depoId")))
            }
            for (i in 0 until partiler.length()) partiler.getJSONObject(i).let {
                dao.partiEkle(Parti(it.getLong("id"), it.getLong("urunId"), it.getDouble("miktar"), it.miat(), it.optLong("girisGunu", bugunGun())))
            }
            for (i in 0 until hareketler.length()) hareketler.getJSONObject(i).let {
                dao.hareketEkle(Hareket(it.getLong("id"), it.getLong("urunId"), it.getString("tip"), it.getDouble("miktar"),
                    it.miat(), it.getLong("zaman"), it.optString("aciklama", "")))
            }
        }
        o.optJSONObject("ayarlar")?.let { a ->
            prefs.kaydet(Ayarlar(tema = a.optInt("tema", 0), uyariGun = a.optInt("uyariGun", 7)))
        }
        prefs.kuruldu = true
        return urunler.length()
    }
}
