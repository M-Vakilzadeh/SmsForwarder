package cn.ppps.forwarder.utils

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.ConfigurationCompat
import androidx.core.os.LocaleListCompat
import java.util.Locale

/**
 * Per-App Language support (English + Persian).
 *
 * Payload/date formatting stays pinned to [PAYLOAD_LOCALE] so network requests, templates and stored
 * timestamps never change with the UI language; only Android resources follow the selected locale.
 */
object AppLocale {

    const val TAG_SYSTEM = ""
    const val TAG_ENGLISH = "en"
    const val TAG_PERSIAN = "fa"

    /** Locale used for numbers/dates/templates sent to the server or stored in the database. */
    val PAYLOAD_LOCALE: Locale = Locale.ENGLISH

    val SUPPORTED_TAGS: List<String> = listOf(TAG_ENGLISH, TAG_PERSIAN)

    fun normalizeTag(tag: String?): String {
        val language = tag?.trim()?.lowercase(Locale.ROOT)?.substringBefore('-')?.substringBefore('_') ?: ""
        return when (language) {
            TAG_ENGLISH -> TAG_ENGLISH
            TAG_PERSIAN -> TAG_PERSIAN
            else -> TAG_SYSTEM
        }
    }

    /** Returns the explicitly selected app language tag, or "" when following the system language. */
    fun currentTag(): String {
        val tags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        return normalizeTag(tags.split(',').firstOrNull())
    }

    fun selectedTag(): String = normalizeTag(SettingUtils.appLanguageTag)

    fun apply(context: Context, tag: String) {
        val normalized = normalizeTag(tag)
        SettingUtils.appLanguageTag = normalized
        applyLocales(normalized)
    }

    fun applyLocales(tag: String) {
        val normalized = normalizeTag(tag)
        val locales = if (normalized == TAG_SYSTEM) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(normalized)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }

    /** Restores the persisted language choice once at process start. */
    fun restoreSaved() {
        val saved = selectedTag()
        if (currentTag() != saved) applyLocales(saved)
    }

    fun isRtl(): Boolean = currentTag() == TAG_PERSIAN

    /**
     * Effective locale for resources: explicit app choice first, otherwise the system language
     * limited to the supported languages (English is the default fallback).
     */
    fun effectiveLocale(context: Context? = null): Locale {
        val explicit = currentTag().ifEmpty { selectedTag() }
        if (explicit.isNotEmpty()) return localeForExplicitTag(explicit)
        val config = context?.resources?.configuration ?: Resources.getSystem().configuration
        val system = ConfigurationCompat.getLocales(config).get(0)
        return if (system?.language == TAG_PERSIAN) Locale(TAG_PERSIAN) else PAYLOAD_LOCALE
    }

    //The tag helper is API 21+; build the supported locales directly so API 19/20 works too
    private fun localeForExplicitTag(tag: String): Locale = when (normalizeTag(tag)) {
        TAG_PERSIAN -> Locale(TAG_PERSIAN)
        TAG_ENGLISH -> PAYLOAD_LOCALE
        else -> PAYLOAD_LOCALE
    }

    /**
     * Application/worker context wrapped with the app locale, for notifications and other UI strings
     * created outside an AppCompat Activity on Android < 13.
     */
    fun localizedContext(context: Context): Context {
        val config = Configuration(context.resources.configuration)
        config.setLocale(effectiveLocale(context))
        return context.createConfigurationContext(config)
    }

    /** English resource context for data/payload strings that must never change with the UI language. */
    fun englishContext(context: Context): Context {
        val config = Configuration(context.resources.configuration)
        config.setLocale(PAYLOAD_LOCALE)
        return context.createConfigurationContext(config)
    }
}
