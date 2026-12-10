package com.github.yournamehere

import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import com.aliucord.Utils
import com.aliucord.patcher.Hook
import com.aliucord.views.Button
import com.discord.stores.StoreStream
import com.discord.widgets.user.usersheet.WidgetUserSheet
import com.discord.widgets.user.usersheet.WidgetUserSheetViewModel
import java.lang.reflect.Method

private const val TAG_ATALHO = "atalho_decoracoes"

/**
 * Coloca um botão no seu próprio perfil (a folha que abre ao tocar na sua foto), logo abaixo de
 * "Editar perfil". Ao tocar, abre a tela [pagina] do plugin.
 *
 * Usa o mesmo método do Discord que o plugin Fixes usa para criar as abas Profile / Wishlist:
 * WidgetUserSheet.configureUI.
 *
 * Como chamar, dentro de start() do plugin:
 *   instalarAtalhoNoPerfil({ m, h -> patcher.patch(m, h) }, PluginPage::class.java)
 */
fun instalarAtalhoNoPerfil(aplicar: (Method, Hook) -> Unit, pagina: Class<out Fragment>) {
    val metodo = WidgetUserSheet::class.java.getDeclaredMethod(
        "configureUI",
        WidgetUserSheetViewModel.ViewState::class.java
    )
    aplicar(
        metodo,
        Hook { call ->
            try {
                val estado = call.args[0] as? WidgetUserSheetViewModel.ViewState.Loaded ?: return@Hook
                val fragmento = call.thisObject as Fragment
                val raiz = fragmento.view ?: return@Hook
                val conteudo = raiz.findViewById<LinearLayout>(Utils.getResId("user_sheet_content", "id"))
                    ?: return@Hook

                // O botão que já foi colocado nesta folha, se houver.
                var existente: View? = null
                for (i in 0 until conteudo.childCount) {
                    val filho = conteudo.getChildAt(i)
                    if (filho.tag == TAG_ATALHO) {
                        existente = filho
                        break
                    }
                }

                val meuId = StoreStream.getUsers().getMe().getId()
                if (estado.user.id != meuId) {
                    // Perfil de outra pessoa: sem botão.
                    existente?.visibility = View.GONE
                    return@Hook
                }
                if (existente != null) return@Hook

                val contexto = conteudo.context
                val lado = (16 * contexto.resources.displayMetrics.density).toInt()
                val vertical = (8 * contexto.resources.displayMetrics.density).toInt()

                val botao = Button(contexto)
                botao.text = "Decorações e efeitos"
                botao.tag = TAG_ATALHO
                botao.setOnClickListener {
                    Utils.openPage(contexto, pagina)
                    (fragmento as? DialogFragment)?.dismiss()
                }

                val acoes = conteudo.findViewById<View>(
                    Utils.getResId("user_sheet_profile_actions_container", "id")
                )
                val posicao = if (acoes != null && acoes.parent === conteudo) {
                    conteudo.indexOfChild(acoes) + 1
                } else {
                    Math.min(1, conteudo.childCount)
                }
                val parametros = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                parametros.setMargins(lado, vertical, lado, vertical)
                conteudo.addView(botao, posicao, parametros)
            } catch (e: Throwable) {
                Log.e("AtalhoPerfil", "Não consegui colocar o botão no perfil", e)
            }
        }
    )
}
