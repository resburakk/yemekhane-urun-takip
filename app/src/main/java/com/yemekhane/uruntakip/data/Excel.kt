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

        // 1) Miat Takip: her parti bir satır
        val miat = ArrayList<List<XlsxYazici.X?>>()
        miat += listOf(b("DEPO"), b("ÜRÜN GRUBU"), b("ÜRÜN ADI"), b("MİKTAR"), b("BİRİM"), b("MİAT TARİHİ"), b("KALAN GÜN"), b("DURUM"))
        for (o in ozetler) {
            val depo = o.depo?.ad ?: ""
            if (o.partiler.isEmpty()) {
                miat += listOf(m(depo), m(o.urun.grup), m(o.urun.ad), n(0.0), m(o.urun.birim), null, null,
                    m("Stok yok", XlsxYazici.Stil.SOLUK))
            }
            for (p in o.partiler) {
                val d = durumHesapla(p.miat, bugun, uyariGun)
                miat += listOf(
                    m(depo), m(o.urun.grup), m(o.urun.ad), n(p.miktar), m(o.urun.birim), t(p.miat),
                    p.miat?.let { n((it - bugun).toDouble()) }, m(d.etiket.uppercase(TR), durumStil(d)),
                )
            }
        }
        x.sayfa("Miat Takip", miat, listOf(16.0, 16.0, 30.0, 10.0, 9.0, 13.0, 11.0, 16.0))

        // 2) Stok Özeti: ürün başına toplam
        val ozet = ArrayList<List<XlsxYazici.X?>>()
        ozet += listOf(b("DEPO"), b("ÜRÜN GRUBU"), b("ÜRÜN ADI"), b("TOPLAM MİKTAR"), b("BİRİM"), b("PARTİ"), b("EN YAKIN MİAT"), b("DURUM"))
        for (o in ozetler) {
            ozet += listOf(
                m(o.depo?.ad ?: ""), m(o.urun.grup), m(o.urun.ad), n(o.toplam), m(o.urun.birim),
                n(o.partiler.size.toDouble()), t(o.enYakinMiat),
                if (o.partiler.isEmpty()) m("Stok yok", XlsxYazici.Stil.SOLUK) else m(o.durum.etiket.uppercase(TR), durumStil(o.durum)),
            )
        }
        x.sayfa("Stok Özeti", ozet, listOf(16.0, 16.0, 30.0, 15.0, 9.0, 7.0, 15.0, 16.0))

        // 3) Hareketler
        val urunMap = urunler.associateBy { it.id }
        val depoMap = depolar.associateBy { it.id }
        val zamanBicim = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
        val har = ArrayList<List<XlsxYazici.X?>>()
        har += listOf(b("TARİH"), b("DEPO"), b("ÜRÜN ADI"), b("İŞLEM"), b("MİKTAR"), b("BİRİM"), b("MİAT"), b("AÇIKLAMA"), b("KİŞİ"))
        for (h in hareketler) {
            val u = urunMap[h.urunId] ?: continue
            val zaman = java.time.Instant.ofEpochMilli(h.zaman).atZone(java.time.ZoneId.systemDefault()).format(zamanBicim)
            val (islem, stil) = when (h.tip) {
                HareketTip.GIRIS -> "Giriş" to XlsxYazici.Stil.GIRIS
                HareketTip.CIKIS -> "Çıkış" to XlsxYazici.Stil.CIKIS
                else -> "Düzeltme" to XlsxYazici.Stil.KALIN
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
