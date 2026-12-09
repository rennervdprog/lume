package app.lume.data.local

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import java.util.Locale

/**
 * Idioma do app (seletor da tela da Conta). Por padrão o app segue o
 * idioma do celular; a escolha do usuário fica no DataStore
 * ([PreferenceKeys.APP_LANGUAGE]) e é aplicada em
 * `MainActivity.attachBaseContext`, antes de qualquer recurso ser lido.
 *
 * Sem AppCompat no projeto: a API oficial de idioma por app
 * (`AppCompatDelegate.setApplicationLocales`) só funciona em
 * `AppCompatActivity`, e a única Activity do app é `ComponentActivity`.
 * O mecanismo manual abaixo funciona do minSdk 24 ao 36.
 */
object LocaleHelper {

    /** Seguir o idioma do celular (padrão, sem override). */
    const val SYSTEM: String = "system"

    /** Português (Brasil). */
    const val PORTUGUESE: String = "pt-BR"

    /** Inglês. */
    const val ENGLISH: String = "en"

    /** Japonês. */
    const val JAPANESE: String = "ja"

    /**
     * Envolve [base] com o idioma da tag (`"pt-BR"`, `"en"`) ou devolve
     * o contexto sem tocar quando a tag é nula, vazia ou `"system"`.
     * Também fixa o `Locale` padrão, para que datas e formatações
     * (`Locale.getDefault()`) sigam o idioma do app.
     */
    fun wrap(base: Context, tag: String?): Context {
        if (tag.isNullOrBlank() || tag == SYSTEM) return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }

    /**
     * Idioma do aparelho, independente do override do app — é o que
     * aparece como subtítulo da opção "Idioma do sistema".
     */
    fun systemLocale(): Locale {
        return Resources.getSystem().configuration.locales[0]
    }
}
