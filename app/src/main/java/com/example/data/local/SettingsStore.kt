package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.CurrencyOption
import com.example.domain.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "stock_sale_settings")

class SettingsStore(private val context: Context) {
  private object Keys {
    val CURRENCY_CODE = stringPreferencesKey("currency_code")
    val SHOW_TAX_BREAKDOWN = booleanPreferencesKey("show_tax_breakdown")
    val TAX_RATE_BPS = intPreferencesKey("tax_rate_bps")
    val TAX_INCLUSIVE = booleanPreferencesKey("tax_inclusive")
    val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
    val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
    val HAS_DISMISSED_ONBOARDING = booleanPreferencesKey("has_dismissed_onboarding")
  }

  val settingsFlow: Flow<AppSettings> =
    context.dataStore.data.map { prefs ->
      AppSettings(
        currency = CurrencyOption.fromCode(prefs[Keys.CURRENCY_CODE] ?: CurrencyOption.ZMW.code),
        showTaxBreakdown = prefs[Keys.SHOW_TAX_BREAKDOWN] ?: false,
        taxRateBps = prefs[Keys.TAX_RATE_BPS] ?: 1600,
        taxInclusive = prefs[Keys.TAX_INCLUSIVE] ?: true,
        useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
        themePreference = ThemePreference.fromName(prefs[Keys.THEME_PREFERENCE] ?: ThemePreference.SYSTEM.name),
        hasDismissedOnboarding = prefs[Keys.HAS_DISMISSED_ONBOARDING] ?: false,
      )
    }

  suspend fun updateCurrency(currency: CurrencyOption) {
    context.dataStore.edit { it[Keys.CURRENCY_CODE] = currency.code }
  }

  suspend fun updateTaxSettings(showTax: Boolean, rateBps: Int, inclusive: Boolean) {
    context.dataStore.edit {
      it[Keys.SHOW_TAX_BREAKDOWN] = showTax
      it[Keys.TAX_RATE_BPS] = rateBps.coerceIn(0, 10_000)
      it[Keys.TAX_INCLUSIVE] = inclusive
    }
  }

  suspend fun updateDynamicColor(enabled: Boolean) {
    context.dataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
  }

  suspend fun updateThemePreference(preference: ThemePreference) {
    context.dataStore.edit { it[Keys.THEME_PREFERENCE] = preference.name }
  }

  suspend fun updateOnboardingDismissed(dismissed: Boolean) {
    context.dataStore.edit { it[Keys.HAS_DISMISSED_ONBOARDING] = dismissed }
  }

  suspend fun applySettings(settings: AppSettings) {
    context.dataStore.edit {
      it[Keys.CURRENCY_CODE] = settings.currency.code
      it[Keys.SHOW_TAX_BREAKDOWN] = settings.showTaxBreakdown
      it[Keys.TAX_RATE_BPS] = settings.taxRateBps
      it[Keys.TAX_INCLUSIVE] = settings.taxInclusive
      it[Keys.USE_DYNAMIC_COLOR] = settings.useDynamicColor
      it[Keys.THEME_PREFERENCE] = settings.themePreference.name
      it[Keys.HAS_DISMISSED_ONBOARDING] = settings.hasDismissedOnboarding
    }
  }
}
