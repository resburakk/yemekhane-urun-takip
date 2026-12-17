package com.yemekhane.uruntakip.yerel

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UrunDao {
    // Depolar
    @Query("SELECT * FROM depolar ORDER BY ad COLLATE NOCASE")
    fun depolarAkis(): Flow<List<Depo>>

    @Query("SELECT * FROM depolar")
    suspend fun depolar(): List<Depo>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun depoEkle(d: Depo): Long

    @Update
    suspend fun depoGuncelle(d: Depo)

    @Query("DELETE FROM depolar WHERE id = :id")
    suspend fun depoSil(id: Long)

    @Query("UPDATE urunler SET depoId = :hedef WHERE depoId = :kaynak")
    suspend fun urunleriTasi(kaynak: Long, hedef: Long)

    // Ürünler
    @Query("SELECT * FROM urunler ORDER BY grup COLLATE NOCASE, ad COLLATE NOCASE")
    fun urunlerAkis(): Flow<List<Urun>>

    @Query("SELECT * FROM urunler")
    suspend fun urunler(): List<Urun>

    @Query("SELECT * FROM urunler WHERE id = :id")
    suspend fun urun(id: Long): Urun?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun urunEkle(u: Urun): Long

    @Update
    suspend fun urunGuncelle(u: Urun)

    @Query("DELETE FROM urunler WHERE id = :id")
    suspend fun urunSil(id: Long)

    // Partiler
    @Query("SELECT * FROM partiler")
    fun partilerAkis(): Flow<List<Parti>>

    @Query("SELECT * FROM partiler")
    suspend fun partiler(): List<Parti>

    @Query("SELECT * FROM partiler WHERE urunId = :urunId")
    suspend fun urunPartileri(urunId: Long): List<Parti>

    @Query("SELECT * FROM partiler WHERE id = :id")
    suspend fun parti(id: Long): Parti?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun partiEkle(p: Parti): Long

    @Update
    suspend fun partiGuncelle(p: Parti)

    @Delete
    suspend fun partiSil(p: Parti)

    @Query("DELETE FROM partiler WHERE urunId = :urunId")
    suspend fun urunPartileriniSil(urunId: Long)

    // Hareketler
    @Query("SELECT * FROM hareketler ORDER BY zaman DESC, id DESC")
    fun hareketlerAkis(): Flow<List<Hareket>>

    @Query("SELECT * FROM hareketler ORDER BY zaman DESC, id DESC")
    suspend fun hareketler(): List<Hareket>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun hareketEkle(h: Hareket): Long

    @Query("DELETE FROM hareketler WHERE urunId = :urunId")
    suspend fun urunHareketleriniSil(urunId: Long)

    // Toplu temizlik
    @Query("DELETE FROM partiler") suspend fun tumPartileriSil()
    @Query("DELETE FROM urunler") suspend fun tumUrunleriSil()
    @Query("DELETE FROM hareketler") suspend fun tumHareketleriSil()
    @Query("DELETE FROM depolar") suspend fun tumDepolariSil()
}
