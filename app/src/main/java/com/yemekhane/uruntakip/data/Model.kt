package com.yemekhane.uruntakip.data

data class Depo(val id: String, val ad: String)

/** Ürün başlığı: hangi depoda durduğu, grubu ve birimi. Miktarlar partilerde tutulur. */
data class Urun(val id: String, val ad: String, val grup: String, val birim: String, val depoId: String)

/** Aynı ürünün belirli bir miat tarihli stoğu. miat: 1970'ten gün sayısı, null = miat yok. */
data class Parti(val id: String, val urunId: String, val miktar: Double, val miat: Long?, val girisGunu: Long)

/** Stok hareketi. zaman: milisaniye. kisi: işlemi yapanın adı. */
data class Hareket(
    val id: String,
    val urunId: String,
    val tip: String,
    val miktar: Double,
    val miat: Long?,
    val zaman: Long,
    val aciklama: String,
    val kisi: String = "",
    val uid: String = "",
)

data class Kullanici(val uid: String, val ad: String, val rol: String, val katilma: Long) {
    val yonetici: Boolean get() = rol == Rol.YONETICI
}

/**
 * Bu telefondaki oturum.
 * kod: işletmenin kalıcı kimliği (verilerin yolu). katilmaKodu: çalışanların girdiği, değiştirilebilen kod.
 */
data class Oturum(
    val kod: String,
    val isletmeAdi: String,
    val uid: String,
    val ad: String,
    val rol: String,
    val katilmaKodu: String = kod,
) {
    val yonetici: Boolean get() = rol == Rol.YONETICI
}

object Rol {
    const val YONETICI = "yonetici"
    const val KULLANICI = "kullanici"
}

object HareketTip {
    const val GIRIS = "GIRIS"
    const val CIKIS = "CIKIS"
    const val DUZELTME = "DUZELTME"
    /** Depolar arası transfer: çıkan depoda eksi, giren depoda artı miktarla yazılır. */
    const val TRANSFER = "TRANSFER"
}
