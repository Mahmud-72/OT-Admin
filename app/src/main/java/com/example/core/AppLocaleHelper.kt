package com.example.core

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import java.util.Locale

enum class AppLanguageMode(val tag: String) {
  SYSTEM(""),
  EN("en"),
  BN("bn");

  companion object {
    fun fromTag(tag: String?): AppLanguageMode = when (tag?.lowercase(Locale.US)) {
      "en" -> EN
      "bn" -> BN
      else -> SYSTEM
    }

    fun fromName(name: String?): AppLanguageMode =
      entries.firstOrNull { it.name == name } ?: SYSTEM
  }
}

object AppLocaleHelper {
  const val PREFS_NAME = "ot_admin_read_saver_prefs"
  const val KEY_APP_LANGUAGE = "app_language_mode"

  fun readSavedMode(context: Context): AppLanguageMode {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val saved = prefs.getString(KEY_APP_LANGUAGE, null)
    if (!saved.isNullOrBlank()) return AppLanguageMode.fromName(saved)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val lm = context.getSystemService(LocaleManager::class.java)
      val appTag = lm?.applicationLocales?.takeIf { !it.isEmpty }?.get(0)?.language
      if (!appTag.isNullOrBlank()) return AppLanguageMode.fromTag(appTag)
    }
    return AppLanguageMode.SYSTEM
  }

  fun readSystemLocale(): Locale {
    val config = Resources.getSystem().configuration
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      config.locales.takeIf { !it.isEmpty }?.get(0) ?: Locale.getDefault()
    } else {
      @Suppress("DEPRECATION")
      config.locale ?: Locale.getDefault()
    }
  }

  fun resolveTargetLocale(mode: AppLanguageMode, systemLocale: Locale = readSystemLocale()): Locale =
    when (mode) {
      AppLanguageMode.EN -> Locale.forLanguageTag("en")
      AppLanguageMode.BN -> Locale.forLanguageTag("bn")
      AppLanguageMode.SYSTEM -> {
        if (systemLocale.language.equals("bn", ignoreCase = true)) {
          Locale.forLanguageTag("bn")
        } else {
          Locale.forLanguageTag("en")
        }
      }
    }

  fun isBanglaResolved(mode: AppLanguageMode, systemLocale: Locale = readSystemLocale()): Boolean =
    resolveTargetLocale(mode, systemLocale).language.equals("bn", ignoreCase = true)

  fun localizedConfig(baseConfig: Configuration, mode: AppLanguageMode): Configuration {
    val targetLocale = resolveTargetLocale(mode)
    return Configuration(baseConfig).apply {
      setLocale(targetLocale)
      setLocales(LocaleList(targetLocale))
      setLayoutDirection(Locale.ENGLISH)
    }
  }

  fun wrapContext(base: Context, mode: AppLanguageMode): Context {
    val config = localizedConfig(base.resources.configuration, mode)
    return base.createConfigurationContext(config)
  }

  /**
   * Wraps [base] in a [android.content.ContextWrapper] whose [getResources] resolves strings
   * for [mode], while preserving the underlying Activity chain so `findActivity()` works for
   * BiometricPrompt, CredentialManager, KeyguardManager, and Intent launchers.
   */
  fun wrapContextPreservingBase(base: Context, mode: AppLanguageMode): Context {
    val config = localizedConfig(base.resources.configuration, mode)
    val localizedResources = base.createConfigurationContext(config).resources
    return object : android.content.ContextWrapper(base) {
      override fun getResources(): Resources = localizedResources
    }
  }

  fun formatLocalized(resources: Resources, @StringRes id: Int, vararg args: Any): String {
    val pattern = resources.getString(id)
    return if (args.isEmpty()) pattern else String.format(Locale.US, pattern, *args)
  }

  fun syncPlatformLocaleIfSupported(context: Context, mode: AppLanguageMode) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    runCatching {
      val lm = context.getSystemService(LocaleManager::class.java) ?: return
      val desiredList = when (mode) {
        AppLanguageMode.SYSTEM -> LocaleList.getEmptyLocaleList()
        AppLanguageMode.EN -> LocaleList.forLanguageTags("en")
        AppLanguageMode.BN -> LocaleList.forLanguageTags("bn")
      }
      val currentTag = lm.applicationLocales.toLanguageTags()
      val desiredTag = desiredList.toLanguageTags()
      if (currentTag != desiredTag) {
        lm.applicationLocales = desiredList
      }
    }
  }
}
