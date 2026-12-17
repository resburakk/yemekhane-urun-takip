package com.yemekhane.uruntakip.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "depolar")
data class Depo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ad: String,
)

/** Ürün başlığı: hangi depoda durduğu, grubu ve birimi. Miktarlar partilerde tutulur. */
@Entity(tableName = "urunler", indices = [Index("depoId")])
data class Urun(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ad: String,
    val grup: String,
    val birim: String,
    val depoId: Long,
)

/** Aynı ürünün belirli bir miat tarihli stoğu. miat: 1970'ten gün sayısı, null = miat yok. */
@Entity(tableName = "partiler", indices = [Index("urunId")])
data class Parti(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val urunId: Long,
    val miktar: Double,
    val miat: Long?,
    val girisGunu: Long,
)

/** Stok hareketi: GIRIS, CIKIS ya da DUZELTME. zaman: milisaniye. */
@Entity(tableName = "hareketler", indices = [Index("urunId")])
data class Hareket(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val urunId: Long,
    val tip: String,
    val miktar: Double,
    val miat: Long?,
    val zaman: Long,
    val aciklama: String,
)

object HareketTip {
    const val GIRIS = "GIRIS"
    const val CIKIS = "CIKIS"
    const val DUZELTME = "DUZELTME"
}
