package app.lume.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

/**
 * Preferências locais (DataStore). Só guarda: id do visitante e a flag
 * de simulação Pro de debug. Nenhum segredo, nenhuma credencial, nenhum
 * dado de compra real — a compra real vive na Play + backend (TODO).
 */
val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lume_prefs"
)

object PreferenceKeys {
    val GUEST_ID: Preferences.Key<String> = stringPreferencesKey("guest_id")
    val DEBUG_PRO: Preferences.Key<Boolean> = booleanPreferencesKey("debug_pro")
    /** Dica do gesto segurar-pra-ver-original já foi exibida uma vez. */
    val ORIGINAL_HINT_SHOWN: Preferences.Key<Boolean> =
        booleanPreferencesKey("original_hint_shown")
    /** Ids dos últimos presets usados, separados por vírgula (máx. 4). */
    val RECENT_PRESET_IDS: Preferences.Key<String> =
        stringPreferencesKey("recent_preset_ids")
    /** Ids dos presets favoritados (coração), separados por vírgula. */
    val FAVORITE_PRESET_IDS: Preferences.Key<String> =
        stringPreferencesKey("favorite_preset_ids")
    /** Últimas cores usadas no Texto, em hex "#RRGGBB", separadas por vírgula (máx. 8). */
    val RECENT_COLOR_HEXES: Preferences.Key<String> =
        stringPreferencesKey("recent_color_hexes")
    /**
     * Idioma escolhido no seletor da tela da Conta: "system" (padrão,
     * segue o idioma do celular) | "pt-BR" | "en". Aplicado em
     * `MainActivity.attachBaseContext` via [LocaleHelper].
     */
    val APP_LANGUAGE: Preferences.Key<String> =
        stringPreferencesKey("app_language")
    /**
     * Usos de prova do Remover fundo já consumidos (tabela
     * grátis×Pro: 3 usos; desconta ao confirmar a aplicação,
     * nunca ao abrir o painel).
     */
    val BACKGROUND_TRIAL_USED: Preferences.Key<Int> =
        intPreferencesKey("background_trial_used")
    /**
     * Usos de prova do Retoque de rosto já consumidos (contador
     * PRÓPRIO, separado do Remover fundo: 3 usos; desconta ao
     * confirmar a aplicação, nunca ao abrir o painel).
     */
    val FACE_TRIAL_USED: Preferences.Key<Int> =
        intPreferencesKey("face_trial_used")
    /**
     * Usos de prova do Apagar objeto já consumidos (contador
     * PRÓPRIO: 3 usos; desconta ao confirmar com apagada
     * feita, nunca ao abrir o painel nem ao baixar o modelo).
     */
    val OBJECT_TRIAL_USED: Preferences.Key<Int> =
        intPreferencesKey("object_trial_used")
}
