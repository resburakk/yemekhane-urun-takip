package com.yemekhane.uruntakip.data

import android.content.Context

data class Ayarlar(val tema: Int = 0, val uyariGun: Int = 7)

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("ayarlar", Context.MODE_PRIVATE)

    var kuruldu: Boolean
        get() = sp.getBoolean("kuruldu", false)
        set(v) { sp.edit().putBoolean("kuruldu", v).apply() }

    fun oku() = Ayarlar(tema = sp.getInt("tema", 0), uyariGun = sp.getInt("uyariGun", 7))

    fun kaydet(a: Ayarlar) {
        sp.edit().putInt("tema", a.tema).putInt("uyariGun", a.uyariGun).apply()
    }
}
