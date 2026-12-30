package com.lanmic.app

import android.content.Context
import android.graphics.Color

data class AppTheme(
    val key: String,
    val nameCn: String,
    val nameEn: String,
    val isLight: Boolean,
    val bg: Int,
    val surface: Int,
    val cardAlt: Int,
    val border: Int,
    val accent: Int,
    val idleCore: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val textSubtle: Int,
    val warning: Int
)

object ThemeManager {
    private const val PREF_KEY = "app_theme"

    val themes: List<AppTheme> = listOf(
        AppTheme(
            key = "obsidian",
            nameCn = "曜石翠绿",
            nameEn = "Obsidian Emerald",
            isLight = false,
            bg = Color.parseColor("#0D1117"),
            surface = Color.parseColor("#161D26"),
            cardAlt = Color.parseColor("#1C2530"),
            border = Color.parseColor("#263140"),
            accent = Color.parseColor("#10B981"),
            idleCore = Color.parseColor("#1B2430"),
            textPrimary = Color.parseColor("#F1F5F9"),
            textSecondary = Color.parseColor("#94A3B8"),
            textSubtle = Color.parseColor("#64748B"),
            warning = Color.parseColor("#F59E0B")
        ),
        AppTheme(
            key = "midnight",
            nameCn = "午夜冰蓝",
            nameEn = "Midnight Cyan",
            isLight = false,
            bg = Color.parseColor("#090E1A"),
            surface = Color.parseColor("#121B2E"),
            cardAlt = Color.parseColor("#18243C"),
            border = Color.parseColor("#20314E"),
            accent = Color.parseColor("#06B6D4"),
            idleCore = Color.parseColor("#172236"),
            textPrimary = Color.parseColor("#F0F9FF"),
            textSecondary = Color.parseColor("#94A3B8"),
            textSubtle = Color.parseColor("#64748B"),
            warning = Color.parseColor("#F59E0B")
        ),
        AppTheme(
            key = "studio",
            nameCn = "暖金录音棚",
            nameEn = "Amber Studio",
            isLight = false,
            bg = Color.parseColor("#13110F"),
            surface = Color.parseColor("#1E1A17"),
            cardAlt = Color.parseColor("#27221E"),
            border = Color.parseColor("#362E27"),
            accent = Color.parseColor("#F59E0B"),
            idleCore = Color.parseColor("#26211D"),
            textPrimary = Color.parseColor("#FAF7F2"),
            textSecondary = Color.parseColor("#A8A29E"),
            textSubtle = Color.parseColor("#78716C"),
            warning = Color.parseColor("#FB923C")
        ),
        AppTheme(
            key = "minimal",
            nameCn = "极简雾白",
            nameEn = "Minimal Light",
            isLight = true,
            bg = Color.parseColor("#F4F7FA"),
            surface = Color.parseColor("#FFFFFF"),
            cardAlt = Color.parseColor("#EDF2F7"),
            border = Color.parseColor("#D6E0EC"),
            accent = Color.parseColor("#059669"),
            idleCore = Color.parseColor("#E2E8F0"),
            textPrimary = Color.parseColor("#0F172A"),
            textSecondary = Color.parseColor("#475569"),
            textSubtle = Color.parseColor("#64748B"),
            warning = Color.parseColor("#D97706")
        )
    )

    fun current(context: Context): AppTheme {
        val key = context.getSharedPreferences("lanmic", Context.MODE_PRIVATE)
            .getString(PREF_KEY, "obsidian")
        return themes.find { it.key == key } ?: themes.first()
    }

    fun save(context: Context, key: String) {
        context.getSharedPreferences("lanmic", Context.MODE_PRIVATE)
            .edit()
            .putString(PREF_KEY, key)
            .apply()
    }
}
