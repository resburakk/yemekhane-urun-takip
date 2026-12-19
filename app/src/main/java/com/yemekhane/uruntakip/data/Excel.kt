package com.yemekhane.uruntakip.data

import java.io.InputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Excel'den okunan bir ürün satırı. */
data class ExcelSatir(
    val depo: String?,
    val grup: String,
    val ad: String,
    val miktar: Double,
    val birim: String,
    val miat: Long?,
)

enum class AktarmaModu { EKLE, DEGISTIR }

data class ExcelPlan(
    val dosyaAdi: String,
    val satirlar: List<ExcelSatir>,
) {
    val urunSayisi: Int get() = satirlar.map { Triple(it.depo, sadele(it.ad), sadele(it.birim)) }.toSet().size
    val depoAdlari: List<String> get() = satirlar.mapNotNull { it.depo }.distinctBy { sadele(it) }
    val deposuzVar: Boolean get() = satirlar.any { it.depo == null }
    val miatsiz: Int get() = satirlar.count { it.miat == null }
}

object Excel {

    private val TR = Locale.forLanguageTag("tr-TR")

    private fun anahtar(s: String) = sadele(s).replace(" ", "").replace(".", "")

    /**
     * Başlık satırında "ÜRÜN ADI" bulunan ilk sayfayı okur.
     * Tanınan sütunlar: DEPO, ÜRÜN GRUBU, ÜRÜN ADI, MİKTAR, BİRİM, MİAT TARİHİ (SKT / Son Kullanma da olur).
     */
    fun oku(giris: InputStream): List<ExcelSatir> {
        val sayfalar = ExcelOkuyucu.oku(giris)
        for ((_, sayfa) in sayfalar) {
            val baslikSatiri = sayfa.keys.sorted().firstOrNull { r ->
                sayfa[r]!!.values.any { h -> h.metin?.let { anahtar(it) } in setOf("urunadi", "urun", "urunismi") }
            } ?: continue
            val sutun = HashMap<String, Int>()
            for ((c, h) in sayfa[baslikSatiri]!!) {
                val a = anahtar(h.metin ?: continue)
                val tur = when {
                    a.startsWith("depo") -> "depo"
                    a.contains("grup") || a == "kategori" -> "grup"
                    a == "urunadi" || a == "urun" || a == "urunismi" -> "ad"
                    a.startsWith("miktar") || a == "adet" || a == "stok" || a.startsWith("toplammiktar") -> "miktar"
                    a.startsWith("birim") -> "birim"
                    a.startsWith("miat") || a.startsWith("skt") || a.startsWith("sonkullanma") -> "miat"
                    else -> null
                }
                if (tur != null && tur !in sutun) sutun[tur] = c
            }
            val adSutun = sutun["ad"] ?: continue
            val sonuc = ArrayList<ExcelSatir>()
            var sonGrup = ""
            for (r in sayfa.keys.sorted().filter { it > baslikSatiri }) {
                val satir = sayfa[r]!!
                fun metin(k: String) = sutun[k]?.let { satir[it] }?.let { h ->
                    h.metin?.trim() ?: h.sayi?.let { miktarYaz(it) }
                }?.takeIf { it.isNotBlank() }
                val ad = metin("ad") ?: continue
                val grup = metin("grup") ?: sonGrup
                sonGrup = grup
                val miktar = sutun["miktar"]?.let { satir[it] }?.let { it.sayi ?: it.metin?.let(::miktarOku) } ?: 0.0
                val birim = metin("birim")?.uppercase(TR) ?: "ADET"
                val miat = sutun["miat"]?.let { satir[it] }?.let { tarihOku(it) }
                sonuc += ExcelSatir(metin("depo"), grup.ifBlank { "Diğer" }, ad, miktar, birim, miat)
            }
            if (sonuc.isNotEmpty()) return sonuc
        }
        error("Dosyada \"ÜRÜN ADI\" başlıklı bir sütun bulunamadı")
    }

    private val tarihBicimleri = listOf("d.M.yyyy", "d/M/yyyy", "yyyy-MM-dd", "d-M-yyyy", "d.M.yy")
        .map { DateTimeFormatter.ofPattern(it) }

    private fun tarihOku(h: Hucre): Long? {
        h.sayi?.let { s -> if (s > 1000) return s.toLong() - 25569 }
        val m = h.metin?.trim()?.substringBefore(' ') ?: return null
        for (f in tarihBicimleri) {
            runCatching { return LocalDate.parse(m, f).toEpochDay() }
        }
        return null
    }

    private fun durumStil(d: Durum) = when (d) {
        Durum.GECTI -> XlsxYazici.Stil.GECTI
        Durum.BUGUN, Durum.SON3 -> XlsxYazici.Stil.SON
        Durum.YAKLASIYOR -> XlsxYazici.Stil.YAKLASIYOR
        Durum.UYGUN -> XlsxYazici.Stil.UYGUN
        Durum.TARIHSIZ -> XlsxYazici.Stil.TARIHSIZ
    }

    /** Uygulamadaki listeyi Excel'e yazar. İlk sayfa tekrar içe aktarılabilir. */
    fun yaz(
        depolar: List<Depo>, urunler: List<Urun>, partiler: List<Parti>, hareketler: List<Hareket>,
        bugun: Long, uyariGun: Int,
    ): ByteArray {
        val x = XlsxYazici()
        val ozetler = ozetle(urunler, depolar, partiler, bugun, uyariGun)
            .sortedWith(compareBy({ sadele(it.depo?.ad ?: "") }, { sadele(it.urun.grup) }, { sadele(it.urun.ad) }))
        fun b(s: String) = XlsxYazici.X.Metin(s, XlsxYazici.Stil.BASLIK)
        fun m(s: String, st: XlsxYazici.Stil = XlsxYazici.Stil.NORMAL) = XlsxYazici.X.Metin(s, st)
        fun n(d: Double, st: XlsxYazici.Stil = XlsxYazici.Stil.NORMAL) = XlsxYazici.X.Sayi(d, st)
        fun t(g: Long?): XlsxYazici.X? = g?.let { XlsxYazici.X.Sayi((it + 25569).toDouble(), XlsxYazici.Stil.TARIH) }

        // Son işlem bilgisi: parti için aynı ürün + aynı miattaki en son hareket, ürün için en son hareket.
        val zamanBicim = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
        fun zamanYaz(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).format(zamanBicim)
        val birimMap = urunler.associate { it.id to it.birim }
        val sonUrun = HashMap<String, Hareket>()
        val sonParti = HashMap<Pair<String, Long?>, Hareket>()
        for (h in hareketler) {
            if ((sonUrun[h.urunId]?.zaman ?: -1) < h.zaman) sonUrun[h.urunId] = h
            val k = h.urunId to h.miat
            if ((sonParti[k]?.zaman ?: -1) < h.zaman) sonParti[k] = h
        }
        fun islemMetni(h: Hareket): String {
            val ad = hareketAdi(h.tip)
            val mik = "${miktarYaz(kotuDegil(h.miktar))} ${birimMap[h.urunId] ?: ""}".trim()
            return if (h.aciklama.isBlank()) "$ad $mik" else "$ad $mik · ${h.aciklama}"
        }
        fun sonIslem(h: Hareket?): List<XlsxYazici.X?> =
            if (h == null) listOf(null, null, null)
            else listOf(m(islemMetni(h)), m(h.kisi.ifBlank { "—" }, XlsxYazici.Stil.KALIN), m(zamanYaz(h.zaman)))

        // 1) Miat Takip: her parti bir satır
        val miat = ArrayList<List<XlsxYazici.X?>>()
        miat += listOf(b("DEPO"), b("ÜRÜN GRUBU"), b("ÜRÜN ADI"), b("MİKTAR"), b("BİRİM"), b("MİAT TARİHİ"), b("KALAN GÜN"), b("DURUM"),
            b("SON İŞLEM"), b("İŞLEMİ YAPAN"), b("İŞLEM TARİHİ"))
        for (o in ozetler) {
            val depo = o.depo?.ad ?: ""
            if (o.partiler.isEmpty()) {
                miat += listOf(m(depo), m(o.urun.grup), m(o.urun.ad), n(0.0), m(o.urun.birim), null, null,
                    m("Stok yok", XlsxYazici.Stil.SOLUK)) + sonIslem(sonUrun[o.urun.id])
            }
            for (p in o.partiler) {
                val d = durumHesapla(p.miat, bugun, uyariGun)
                miat += listOf(
                    m(depo), m(o.urun.grup), m(o.urun.ad), n(p.miktar), m(o.urun.birim), t(p.miat),
                    p.miat?.let { n((it - bugun).toDouble()) }, m(d.etiket.uppercase(TR), durumStil(d)),
                ) + sonIslem(sonParti[o.urun.id to p.miat] ?: sonUrun[o.urun.id])
            }
        }
        x.sayfa("Miat Takip", miat, listOf(16.0, 16.0, 30.0, 10.0, 9.0, 13.0, 11.0, 16.0, 34.0, 18.0, 17.0))

        // 2) Stok Özeti: ürün başına toplam
        val ozet = ArrayList<List<XlsxYazici.X?>>()
        ozet += listOf(b("DEPO"), b("ÜRÜN GRUBU"), b("ÜRÜN ADI"), b("TOPLAM MİKTAR"), b("BİRİM"), b("PARTİ"), b("EN YAKIN MİAT"), b("DURUM"),
            b("SON İŞLEM"), b("İŞLEMİ YAPAN"), b("İŞLEM TARİHİ"))
        for (o in ozetler) {
            ozet += listOf(
                m(o.depo?.ad ?: ""), m(o.urun.grup), m(o.urun.ad), n(o.toplam), m(o.urun.birim),
                n(o.partiler.size.toDouble()), t(o.enYakinMiat),
                if (o.partiler.isEmpty()) m("Stok yok", XlsxYazici.Stil.SOLUK) else m(o.durum.etiket.uppercase(TR), durumStil(o.durum)),
            ) + sonIslem(sonUrun[o.urun.id])
        }
        x.sayfa("Stok Özeti", ozet, listOf(16.0, 16.0, 30.0, 15.0, 9.0, 7.0, 15.0, 16.0, 34.0, 18.0, 17.0))

        // 3) Hareketler
        val urunMap = urunler.associateBy { it.id }
        val depoMap = depolar.associateBy { it.id }
        val har = ArrayList<List<XlsxYazici.X?>>()
        har += listOf(b("TARİH"), b("DEPO"), b("ÜRÜN ADI"), b("İŞLEM"), b("MİKTAR"), b("BİRİM"), b("MİAT"), b("AÇIKLAMA"), b("KİŞİ"))
        for (h in hareketler) {
            val u = urunMap[h.urunId] ?: continue
            val zaman = zamanYaz(h.zaman)
            val islem = hareketAdi(h.tip)
            val stil = when (h.tip) {
                HareketTip.GIRIS -> XlsxYazici.Stil.GIRIS
                HareketTip.CIKIS -> XlsxYazici.Stil.CIKIS
                else -> XlsxYazici.Stil.KALIN
            }
            har += listOf(m(zaman), m(depoMap[u.depoId]?.ad ?: ""), m(u.ad), m(islem, stil), n(h.miktar), m(u.birim), t(h.miat), m(h.aciklama), m(h.kisi))
        }
        x.sayfa("Hareketler", har, listOf(17.0, 16.0, 30.0, 10.0, 10.0, 9.0, 13.0, 30.0, 18.0))

        // 4) Depolar
        val dep = ArrayList<List<XlsxYazici.X?>>()
        dep += listOf(b("DEPO"), b("ÜRÜN SAYISI"), b("UYARI"))
        for (d in depolar.sortedBy { sadele(it.ad) }) {
            val ds = ozetler.filter { it.urun.depoId == d.id }
            dep += listOf(m(d.ad), n(ds.size.toDouble()), n(ds.count { it.durum.uyari }.toDouble()))
        }
        x.sayfa("Depolar", dep, listOf(22.0, 13.0, 10.0))

        return x.yaz()
    }
}

fun hareketAdi(tip: String): String = when (tip) {
    HareketTip.GIRIS -> "Giriş"
    HareketTip.CIKIS -> "Çıkış"
    HareketTip.TRANSFER -> "Transfer"
    else -> "Düzeltme"
}

private fun kotuDegil(d: Double) = if (d < 0) -d else d
