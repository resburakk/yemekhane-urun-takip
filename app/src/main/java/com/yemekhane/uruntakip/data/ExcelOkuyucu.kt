package com.yemekhane.uruntakip.data

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Bir hücre: sayı ya da metin. */
data class Hucre(val sayi: Double? = null, val metin: String? = null) {
    val bos: Boolean get() = sayi == null && metin.isNullOrBlank()
}

/** Satır numarası (0'dan) -> (sütun numarası (0'dan) -> hücre) */
typealias Sayfa = Map<Int, Map<Int, Hucre>>

/**
 * Ek kütüphane kullanmadan .xlsx okur (xlsx bir ZIP içindeki XML dosyalarıdır).
 */
object ExcelOkuyucu {

    /** Tüm sayfaları adlarıyla döndürür. */
    fun oku(giris: InputStream): Map<String, Sayfa> {
        val dosyalar = HashMap<String, ByteArray>()
        ZipInputStream(giris).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                if (!e.isDirectory && (e.name.endsWith(".xml") || e.name.endsWith(".rels"))) {
                    dosyalar[e.name.trimStart('/')] = zip.readBytes()
                }
                e = zip.nextEntry
            }
        }
        val workbook = dosyalar["xl/workbook.xml"] ?: error("Geçerli bir Excel (.xlsx) dosyası değil")
        val paylasimli = dosyalar["xl/sharedStrings.xml"]?.let { paylasimliMetinler(it) } ?: emptyList()
        val iliskiler = dosyalar["xl/_rels/workbook.xml.rels"]?.let { iliskiler(it) } ?: emptyMap()

        val sonuc = LinkedHashMap<String, Sayfa>()
        for ((ad, rid) in sayfaListesi(workbook)) {
            val hedef = iliskiler[rid] ?: continue
            val yol = if (hedef.startsWith("/")) hedef.trimStart('/') else "xl/" + hedef.removePrefix("./")
            val veri = dosyalar[yol] ?: continue
            sonuc[ad] = sayfaOku(veri, paylasimli)
        }
        return sonuc
    }

    private fun parser(veri: ByteArray): XmlPullParser = Xml.newPullParser().apply {
        setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        setInput(ByteArrayInputStream(veri), "UTF-8")
    }

    private fun sayfaListesi(veri: ByteArray): List<Pair<String, String>> {
        val p = parser(veri)
        val liste = ArrayList<Pair<String, String>>()
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            if (p.eventType == XmlPullParser.START_TAG && p.name == "sheet") {
                val ad = p.getAttributeValue(null, "name") ?: continue
                val rid = p.getAttributeValue(null, "r:id") ?: continue
                liste += ad to rid
            }
        }
        return liste
    }

    private fun iliskiler(veri: ByteArray): Map<String, String> {
        val p = parser(veri)
        val m = HashMap<String, String>()
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            if (p.eventType == XmlPullParser.START_TAG && p.name == "Relationship") {
                val id = p.getAttributeValue(null, "Id") ?: continue
                val hedef = p.getAttributeValue(null, "Target") ?: continue
                m[id] = hedef
            }
        }
        return m
    }

    private fun paylasimliMetinler(veri: ByteArray): List<String> {
        val p = parser(veri)
        val liste = ArrayList<String>()
        var sb: StringBuilder? = null
        var tIcinde = false
        var rPhIcinde = false
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "si" -> sb = StringBuilder()
                    "t" -> tIcinde = true
                    "rPh" -> rPhIcinde = true
                }
                XmlPullParser.TEXT -> if (tIcinde && !rPhIcinde) sb?.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "si" -> { liste += sb?.toString() ?: ""; sb = null }
                    "t" -> tIcinde = false
                    "rPh" -> rPhIcinde = false
                }
            }
        }
        return liste
    }

    private fun sutunNo(ref: String): Int {
        var n = 0
        for (c in ref) {
            if (!c.isLetter()) break
            n = n * 26 + (c.uppercaseChar() - 'A' + 1)
        }
        return n - 1
    }

    private fun satirNo(ref: String): Int = ref.dropWhile { it.isLetter() }.toIntOrNull()?.minus(1) ?: -1

    private fun sayfaOku(veri: ByteArray, paylasimli: List<String>): Sayfa {
        val p = parser(veri)
        val satirlar = HashMap<Int, HashMap<Int, Hucre>>()
        var ref: String? = null
        var tip: String? = null
        var deger: StringBuilder? = null
        var degerIcinde = false
        var sonSatir = -1
        var sonSutun = -1
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "row" -> {
                        sonSatir = p.getAttributeValue(null, "r")?.toIntOrNull()?.minus(1) ?: (sonSatir + 1)
                        sonSutun = -1
                    }
                    "c" -> {
                        ref = p.getAttributeValue(null, "r")
                        tip = p.getAttributeValue(null, "t")
                        deger = StringBuilder()
                    }
                    "v", "t" -> degerIcinde = true
                }
                XmlPullParser.TEXT -> if (degerIcinde) deger?.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "v", "t" -> degerIcinde = false
                    "c" -> {
                        val r = ref
                        val sutun = if (r != null) sutunNo(r) else sonSutun + 1
                        val satir = if (r != null) satirNo(r).takeIf { it >= 0 } ?: sonSatir else sonSatir
                        sonSutun = sutun
                        val ham = deger?.toString().orEmpty()
                        val hucre = when (tip) {
                            "s" -> Hucre(metin = ham.trim().toIntOrNull()?.let { paylasimli.getOrNull(it) })
                            "str", "inlineStr" -> Hucre(metin = ham)
                            "b", "e" -> Hucre(metin = ham)
                            else -> ham.trim().toDoubleOrNull()?.let { Hucre(sayi = it) } ?: Hucre(metin = ham)
                        }
                        if (!hucre.bos) satirlar.getOrPut(satir) { HashMap() }[sutun] = hucre
                        ref = null; tip = null; deger = null
                    }
                }
            }
        }
        return satirlar
    }
}
