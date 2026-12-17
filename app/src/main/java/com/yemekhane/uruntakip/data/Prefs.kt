package com.yemekhane.uruntakip.data

import android.content.Context

data class Ayarlar(val tema: Int = 0, val uyariGun: Int = 7)

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("ayarlar", Context.MODE_PRIVATE)

    /** Bu telefonun bağlı olduğu işletme kodu. */
    var kod: String?
        get() = sp.getString("isletmeKodu", null)
        set(v) { sp.edit().putString("isletmeKodu", v).apply() }

    var ad: String
        get() = sp.getString("kisiAdi", "") ?: ""
        set(v) { sp.edit().putString("kisiAdi", v).apply() }

    fun oku() = Ayarlar(tema = sp.getInt("tema", 0), uyariGun = sp.getInt("uyariGun", 7))

    fun kaydet(a: Ayarlar) {
        sp.edit().putInt("tema", a.tema).putInt("uyariGun", a.uyariGun).apply()
    }
}
