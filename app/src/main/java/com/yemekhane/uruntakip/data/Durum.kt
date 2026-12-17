package com.yemekhane.uruntakip.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Excel'deki DURUM sütunuyla aynı mantık. */
enum class Durum(val etiket: String, val sira: Int) {
    GECTI("Miadı Geçti", 0),
    BUGUN("Bugün Son Gün", 1),
    SON3("Son 3 Gün", 2),
    YAKLASIYOR("Yaklaşıyor", 3),
    UYGUN("Uygun", 4),
    TARIHSIZ("Miat Yok", 5);

    val uyari: Boolean get() = this == GECTI || this == BUGUN || this == SON3 || this == YAKLASIYOR
}

fun bugunGun(): Long = LocalDate.now().toEpochDay()

fun durumHesapla(miat: Long?, bugun: Long, uyariGun: Int): Durum = when {
    miat == null -> Durum.TARIHSIZ
    miat < bugun -> Durum.GECTI
    miat == bugun -> Durum.BUGUN
    miat <= bugun + 3 -> Durum.SON3
    miat <= bugun + uyariGun -> Durum.YAKLASIYOR
    else -> Durum.UYGUN
}

private val TR = Locale.forLanguageTag("tr-TR")
private val TARIH = DateTimeFormatter.ofPattern("dd.MM.yyyy", TR)
private val TARIH_UZUN = DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", TR)

fun tarihYaz(gun: Long?): String = gun?.let { LocalDate.ofEpochDay(it).format(TARIH) } ?: "—"
fun tarihUzun(gun: Long): String = LocalDate.ofEpochDay(gun).format(TARIH_UZUN)

fun kalanYaz(miat: Long?, bugun: Long): String {
    if (miat == null) return "Miat girilmemiş"
    val k = miat - bugun
    return when {
        k < 0 -> "${-k} gün geçti"
        k == 0L -> "Bugün son gün"
        k == 1L -> "Yarın son gün"
        else -> "$k gün kaldı"
    }
}

fun miktarYaz(d: Double): String {
    val yuvarlak = Math.round(d * 1000) / 1000.0
    return if (yuvarlak == Math.floor(yuvarlak)) yuvarlak.toLong().toString()
    else yuvarlak.toString().replace('.', ',')
}

fun miktarOku(s: String): Double? = s.trim().replace(" ", "").replace(',', '.').toDoubleOrNull()

/** Türkçe harflere duyarsız arama için sadeleştirir. */
fun sadele(s: String): String = s.lowercase(TR)
    .replace('ı', 'i').replace('ğ', 'g').replace('ü', 'u').replace('ş', 's').replace('ö', 'o').replace('ç', 'c')
    .trim()

/** Bir ürünün özet bilgisi. */
data class UrunOzet(
    val urun: Urun,
    val depo: Depo?,
    val partiler: List<Parti>,
    val toplam: Double,
    val enYakinMiat: Long?,
    val durum: Durum,
)

fun ozetle(urunler: List<Urun>, depolar: List<Depo>, partiler: List<Parti>, bugun: Long, uyariGun: Int): List<UrunOzet> {
    val depoMap = depolar.associateBy { it.id }
    val partiMap = partiler.filter { it.miktar > 1e-9 }.groupBy { it.urunId }
    return urunler.map { u ->
        val ps = (partiMap[u.id] ?: emptyList()).sortedWith(compareBy(nullsLast()) { it.miat })
        val enYakin = ps.mapNotNull { it.miat }.minOrNull()
        val durum = when {
            ps.isEmpty() -> Durum.TARIHSIZ
            else -> ps.map { durumHesapla(it.miat, bugun, uyariGun) }.minBy { it.sira }
        }
        UrunOzet(u, depoMap[u.depoId], ps, ps.sumOf { it.miktar }, enYakin, durum)
    }
}
