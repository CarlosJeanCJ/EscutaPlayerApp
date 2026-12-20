package com.carlos_jean.escutaplayerapp

import android.content.Context

class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** null = ainda não escolheu (mostra tudo) | "" = armazenamento todo | "Music/Rock/" = pasta */
    var folder: String?
        get() = prefs.getString("folder", null)
        set(value) {
            prefs.edit().apply {
                if (value == null) remove("folder") else putString("folder", value)
            }.apply()
        }
}