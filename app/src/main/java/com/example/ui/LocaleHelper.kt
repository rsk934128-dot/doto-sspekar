package com.example.ui

import android.content.Context
import android.content.res.Configuration
import com.example.data.AppLanguage
import java.util.Locale

fun Context.createLocalizedContext(language: AppLanguage): Context {
  val locale = Locale.forLanguageTag(language.code)
  val config = Configuration(resources.configuration)
  config.setLocale(locale)
  return createConfigurationContext(config)
}
