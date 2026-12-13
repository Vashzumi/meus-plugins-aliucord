package com.github.yournamehere

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import com.aliucord.Http
import com.aliucord.Utils
import com.aliucord.annotations.AliucordPlugin
import com.aliucord.entities.Plugin
import com.aliucord.fragments.SettingsPage
import com.aliucord.patcher.Hook
import com.discord.app.AppComponent
import com.discord.stores.StoreStream
import com.discord.widgets.user.usersheet.WidgetUserSheet
import com.discord.widgets.user.usersheet.WidgetUserSheetViewModel
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private const val BASE = "https://discord.com/api/v9/users"
private const val API = "$BASE/@me"
private const val TAG = "TrocarDecoracao"

// Idioma dos textos: português se o aparelho estiver em português; inglês em qualquer outro caso.
// Para acrescentar outro idioma, é só criar uma função parecida com esta.
private fun ehPortugues(): Boolean = Locale.getDefault().language.equals("pt", ignoreCase = true)

private fun tr(pt: String, en: String): String = if (ehPortugues()) pt else en

private const val ALTURA_CAPTCHA_DP = 360

@AliucordPlugin(requiresRestart = false)
class MyFirstKotlinPlugin : Plugin() {
    override fun start(context: Context) {
        settingsTab = SettingsTab(PluginPage::class.java)
        // baixa a lista em segundo plano, para o painel abrir na hora
        precarregar()
        try {
            instalarAtalhoNoPerfil({ m, h -> patcher.patch(m, h) }, PluginPage::class.java)
        } catch (e: Throwable) {
            // se o Discord mudar esse método, o plugin continua funcionando, só sem o atalho
            Log.e(TAG, "Não consegui instalar o atalho no perfil", e)
        }
    }

    override fun stop(context: Context) {
        patcher.unpatchAll()
    }
}

class Camada(val id: String, val ordem: String, val ancora: String)

class Item(
    val sku: String,
    val nome: String,
    val tipo: Int,
    val asset: String?,
    val nitro: Boolean = false,
    val camadas: List<Camada> = emptyList(),
    val medidas: IntArray = intArrayOf(1200, 304, 212, 56)
)

class Captcha(val sitekey: String, val rqdata: String?, val rqtoken: String?)

class Equipados {
    var decoracao: String? = null
    var decoracaoAsset: String? = null
    var efeito: String? = null
    var moldura: String? = null
    var placa: String? = null
    var lido: Boolean = false
    var avatarUrl: String? = null
    var avatar: Bitmap? = null
    var nome: String? = null
}

class Ponte(private val aoResolver: (String) -> Unit) {
    @JavascriptInterface
    fun token(t: String) {
        aoResolver(t)
    }
}

class PontePlaca(private val aoPronto: () -> Unit) {
    @JavascriptInterface
    fun pronto() {
        aoPronto()
    }
}

class Quadrado(ctx: Context) : FrameLayout(ctx) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val l = View.MeasureSpec.getSize(widthMeasureSpec)
        val m = View.MeasureSpec.makeMeasureSpec(l, View.MeasureSpec.EXACTLY)
        super.onMeasure(m, m)
    }
}

// Contornos da logo oficial do Nitro (coordenadas de 0 a 1 dentro do círculo; preenchimento par-ímpar)
private val NITRO_CONTORNOS = arrayOf(
    floatArrayOf(0.5798f, 0.7492f, 0.5508f, 0.7507f, 0.5218f, 0.7482f, 0.4734f, 0.7352f, 0.4395f, 0.7215f, 0.4008f, 0.6948f, 0.3879f, 0.6831f, 0.3680f, 0.6621f, 0.3458f, 0.6315f, 0.3363f, 0.6124f, 0.3284f, 0.5911f, 0.3153f, 0.5674f, 0.3105f, 0.5641f, 0.3056f, 0.5628f, 0.2782f, 0.5621f, 0.2734f, 0.5601f, 0.2686f, 0.5556f, 0.2632f, 0.5444f, 0.2571f, 0.5234f, 0.2510f, 0.4863f, 0.2469f, 0.4685f, 0.2478f, 0.4589f, 0.2524f, 0.4540f, 0.2589f, 0.4521f, 0.3056f, 0.4516f, 0.3105f, 0.4506f, 0.3153f, 0.4478f, 0.3208f, 0.4411f, 0.3295f, 0.4266f, 0.3421f, 0.3944f, 0.3431f, 0.3863f, 0.3395f, 0.3802f, 0.3331f, 0.3778f, 0.2427f, 0.3778f, 0.2363f, 0.3766f, 0.2309f, 0.3734f, 0.2273f, 0.3685f, 0.2245f, 0.3605f, 0.2141f, 0.3024f, 0.2070f, 0.2782f, 0.2073f, 0.2706f, 0.2105f, 0.2661f, 0.2153f, 0.2640f, 0.2218f, 0.2634f, 0.5379f, 0.2634f, 0.5766f, 0.2656f, 0.6250f, 0.2765f, 0.6653f, 0.2925f, 0.6847f, 0.3034f, 0.7098f, 0.3218f, 0.7444f, 0.3568f, 0.7675f, 0.3911f, 0.7717f, 0.3992f, 0.7814f, 0.4250f, 0.7927f, 0.4670f, 0.7951f, 0.4798f, 0.7964f, 0.5105f, 0.7944f, 0.5399f, 0.7804f, 0.5911f, 0.7725f, 0.6121f, 0.7675f, 0.6218f, 0.7415f, 0.6605f, 0.7169f, 0.6861f, 0.7010f, 0.6992f, 0.6847f, 0.7105f, 0.6589f, 0.7256f, 0.6298f, 0.7362f),
    floatArrayOf(0.5573f, 0.6363f, 0.5798f, 0.6343f, 0.5927f, 0.6303f, 0.6153f, 0.6193f, 0.6298f, 0.6102f, 0.6508f, 0.5911f, 0.6635f, 0.5718f, 0.6783f, 0.5379f, 0.6810f, 0.5218f, 0.6809f, 0.4927f, 0.6777f, 0.4750f, 0.6621f, 0.4400f, 0.6508f, 0.4229f, 0.6339f, 0.4073f, 0.6121f, 0.3927f, 0.5855f, 0.3815f, 0.5637f, 0.3785f, 0.5379f, 0.3788f, 0.5218f, 0.3817f, 0.4944f, 0.3934f, 0.4702f, 0.4104f, 0.4577f, 0.4234f, 0.4395f, 0.4503f, 0.4349f, 0.4605f, 0.4276f, 0.4911f, 0.4276f, 0.5185f, 0.4304f, 0.5363f, 0.4377f, 0.5605f, 0.4555f, 0.5879f, 0.4685f, 0.6026f, 0.4908f, 0.6185f, 0.5202f, 0.6324f, 0.5363f, 0.6357f),
    floatArrayOf(0.5621f, 0.5670f, 0.5524f, 0.5678f, 0.5427f, 0.5660f, 0.5250f, 0.5584f, 0.5153f, 0.5521f, 0.5073f, 0.5440f, 0.5021f, 0.5363f, 0.4975f, 0.5234f, 0.4952f, 0.5105f, 0.4957f, 0.4992f, 0.4994f, 0.4847f, 0.5039f, 0.4750f, 0.5102f, 0.4669f, 0.5169f, 0.4604f, 0.5234f, 0.4562f, 0.5427f, 0.4481f, 0.5524f, 0.4461f, 0.5605f, 0.4464f, 0.5685f, 0.4487f, 0.5863f, 0.4570f, 0.5944f, 0.4627f, 0.6008f, 0.4700f, 0.6056f, 0.4782f, 0.6108f, 0.4911f, 0.6131f, 0.5024f, 0.6129f, 0.5137f, 0.6107f, 0.5234f, 0.6045f, 0.5379f, 0.5992f, 0.5464f, 0.5879f, 0.5559f)
)

// Selo do Nitro: bolinha preta com a logo oficial em branco (desenhada a partir dos contornos acima)
class NitroSelo(ctx: Context) : View(ctx) {
    private val pFundo = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pLogo = Paint(Paint.ANTI_ALIAS_FLAG)
    private val logo = Path()

    init {
        pFundo.color = Color.BLACK
        pLogo.color = Color.WHITE
        pLogo.style = Paint.Style.FILL
        logo.fillType = Path.FillType.EVEN_ODD
        for (c in NITRO_CONTORNOS) {
            logo.moveTo(c[0], c[1])
            var k = 2
            while (k + 1 < c.size) {
                logo.lineTo(c[k], c[k + 1])
                k += 2
            }
            logo.close()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        canvas.drawCircle(w / 2f, height / 2f, w / 2f, pFundo)
        canvas.save()
        canvas.scale(w, w)
        canvas.drawPath(logo, pLogo)
        canvas.restore()
    }
}

private val bitmaps = ConcurrentHashMap<String, Bitmap>()
private val largos = ConcurrentHashMap<String, Bitmap>()
private var aoBaixar: ((String) -> Unit)? = null

private val NOMES_NITRO = listOf(
    "disxcore",
    "fumaça",
    "interface de usuário futurista",
    "ciberespaço",
    "cyberspace",
    "relíquia de impulso",
    "reliquia de impulso",
    "futuristic user interface",
    "boost relic"
)

private fun ehNitro(nome: String): Boolean = NOMES_NITRO.any { nome.contains(it, ignoreCase = true) }

class PluginPage : SettingsPage() {
    override fun onViewBound(view: View) {
        super.onViewBound(view)
        setActionBarTitle(tr("Alterar decorações", "Change decorations"))
        carregarMenu(view.context, linearLayout, false)
    }
}

// ---------------------------------------------------------------------------
// Cache: a lista é baixada ao iniciar o plugin e reaproveitada nas próximas aberturas.
// Os dois pedidos ao Discord (itens e equipados) agora rodam ao mesmo tempo.
// ---------------------------------------------------------------------------

// Depois desse tempo a lista é baixada de novo (muda aqui se quiser outro valor)
private const val VALIDADE_CACHE_MS = 3 * 60 * 1000L

@Volatile private var cacheItens: List<Item>? = null
@Volatile private var cacheEq: Equipados? = null
@Volatile private var cacheEm = 0L
private val travaCache = Any()

private fun cacheValido(): Boolean {
    val i = cacheItens
    val e = cacheEq
    return i != null && i.isNotEmpty() && e != null && e.lido &&
        System.currentTimeMillis() - cacheEm < VALIDADE_CACHE_MS
}

private fun buscarDados(): Pair<List<Item>, Equipados> {
    var eq: Equipados? = null
    val t = Thread { eq = lerEquipados() }
    t.start()
    val res = Http.Request
        .newDiscordRNRequest("$API/collectibles-purchases?variants_return_style=2", "GET")
        .execute()
    val itens = mutableListOf<Item>()
    coletar(JSONTokener(res.text()).nextValue(), itens)
    t.join()
    return Pair(itens, eq ?: Equipados())
}

// O avatar só serve para a prévia, então baixa depois, sem segurar a abertura do menu
private fun baixarAvatar(eq: Equipados) {
    val u = eq.avatarUrl ?: return
    Utils.threadPool.execute {
        try {
            eq.avatar = obterBitmap(u)
        } catch (e: Throwable) {
            Log.e(TAG, "avatar para prévia: ${e.message}")
        }
    }
}

private fun obterDados(): Pair<List<Item>, Equipados> = synchronized(travaCache) {
    val itensC = cacheItens
    val eqC = cacheEq
    if (cacheValido() && itensC != null && eqC != null) {
        Pair(itensC, eqC)
    } else {
        val d = buscarDados()
        if (d.second.lido && d.first.isNotEmpty()) {
            cacheItens = d.first
            cacheEq = d.second
            cacheEm = System.currentTimeMillis()
        }
        baixarAvatar(d.second)
        d
    }
}

private fun precarregar() {
    Utils.threadPool.execute {
        try {
            obterDados()
        } catch (e: Throwable) {
            Log.e(TAG, "pré-carregamento: ${e.message}")
        }
    }
}

// Monta o menu (cartões com miniatura) dentro de [destino].
// Usada na tela do plugin e no painel embutido no perfil.
// fundoSolido = true quando a janela de escolha abre por cima do perfil (precisa de fundo próprio).
private fun carregarMenu(ctx: Context, destino: LinearLayout, fundoSolido: Boolean) {
    val status = TextView(ctx)
    status.setTextColor(Color.WHITE)
    status.setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 8))
    destino.addView(status)

    fun montar(itens: List<Item>, eq: Equipados) {
        if (itens.isEmpty()) {
            status.text = tr("Nenhum item encontrado.", "No items found.")
            return
        }
        status.text = if (eq.lido) {
            tr("O que você quer personalizar?", "What do you want to customize?")
        } else {
            tr(
                "Não consegui ler o que você tem equipado, então efeitos e molduras ficaram bloqueados " +
                    "para não remover um deles sem querer.",
                "Couldn't read what you have equipped, so effects and frames are locked " +
                    "to avoid removing one by accident."
            )
        }

        val ordem = listOf(0, 1, 3, 2)
        val tipos = itens.map { it.tipo }.distinct().sortedBy {
            val i = ordem.indexOf(it)
            if (i >= 0) i else 100 + it
        }
        for (t in tipos) {
            val doTipo = itens.filter { it.tipo == t }

            val rotulo = TextView(ctx)
            rotulo.text = nomeMenu(t)
            rotulo.textSize = 14f
            rotulo.setTypeface(null, Typeface.BOLD)
            rotulo.setTextColor(Color.rgb(200, 202, 208))
            rotulo.setPadding(dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 6))
            destino.addView(rotulo)

            destino.addView(
                cartaoSelecao(ctx, t, doTipo, eq) { atualizarCartao ->
                    abrirSheet(ctx, t, doTipo, eq, destino, fundoSolido, atualizarCartao)
                }
            )
        }
    }

    // já está em cache: abre na hora, sem o "Carregando"
    val itensC = cacheItens
    val eqC = cacheEq
    if (cacheValido() && itensC != null && eqC != null) {
        montar(itensC, eqC)
        return
    }

    status.text = tr("Carregando seus itens...", "Loading your items...")
    Utils.threadPool.execute {
        try {
            val d = obterDados()
            Utils.mainThread.post { montar(d.first, d.second) }
        } catch (e: Throwable) {
            Utils.mainThread.post { status.text = tr("Erro: ${e.message}", "Error: ${e.message}") }
        }
    }
}

private fun dp(ctx: Context, n: Int): Int = (n * ctx.resources.displayMetrics.density).toInt()

private fun nomeMenu(t: Int): String = when (t) {
    0 -> tr("Decoração de avatar", "Avatar decoration")
    1 -> tr("Efeito de perfil", "Profile effect")
    2 -> tr("Placa de identificação", "Nameplate")
    3 -> tr("Molduras de perfil", "Profile frames")
    else -> tr("Outros itens (tipo $t)", "Other items (type $t)")
}

private fun tituloSheet(t: Int): String = when (t) {
    0 -> tr("Mudar decoração de avatar", "Change avatar decoration")
    1 -> tr("Alterar o efeito de perfil", "Change profile effect")
    2 -> tr("Alterar placa de identificação", "Change nameplate")
    3 -> tr("Mudar a moldura de perfil", "Change profile frame")
    else -> tr("Itens (tipo $t)", "Items (type $t)")
}

private fun texto(o: JSONObject, chave: String): String? =
    if (o.isNull(chave)) null else o.optString(chave, "").ifEmpty { null }

private fun corFundoImagem(tipo: Int): Int = Color.argb(120, 0, 0, 0)

private fun carregarNoImg(img: ImageView, item: Item) {
    val pronto = bitmaps[item.sku]
    if (pronto != null) {
        img.setImageBitmap(pronto)
        return
    }
    if (item.tipo == 0) {
        if (item.asset != null) {
            carregarImagem(
                img,
                "https://cdn.discordapp.com/avatar-decoration-presets/${item.asset}.png?size=256",
                item.sku
            )
        }
    } else {
        carregarProduto(img, item)
    }
}

private fun cartaoSelecao(
    ctx: Context,
    t: Int,
    doTipo: List<Item>,
    eq: Equipados,
    aoTocar: (() -> Unit) -> Unit
): View {
    val c = LinearLayout(ctx)
    c.orientation = LinearLayout.HORIZONTAL
    c.gravity = Gravity.CENTER_VERTICAL
    val bg = GradientDrawable()
    bg.cornerRadius = dp(ctx, 12).toFloat()
    bg.setColor(Color.argb(210, 30, 31, 34))
    bg.setStroke(dp(ctx, 2), Color.argb(90, 255, 255, 255))
    c.background = bg
    c.setPadding(dp(ctx, 12), dp(ctx, 12), dp(ctx, 12), dp(ctx, 12))

    val img = ImageView(ctx)
    val bgImg = GradientDrawable()
    bgImg.cornerRadius = dp(ctx, 8).toFloat()
    bgImg.setColor(corFundoImagem(t))
    img.background = bgImg
    img.outlineProvider = ViewOutlineProvider.BACKGROUND
    img.clipToOutline = true
    img.scaleType =
        if (t == 0 || t == 3) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
    if (t == 0 || t == 3) {
        val p = dp(ctx, 4)
        img.setPadding(p, p, p, p)
    }
    c.addView(img, LinearLayout.LayoutParams(dp(ctx, 48), dp(ctx, 48)))

    val nome = TextView(ctx)
    nome.textSize = 14f
    nome.setTextColor(Color.WHITE)
    nome.setPadding(dp(ctx, 14), 0, dp(ctx, 8), 0)
    c.addView(nome, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

    val seta = TextView(ctx)
    seta.text = "›"
    seta.textSize = 24f
    seta.setTextColor(Color.rgb(200, 202, 208))
    seta.setPadding(0, 0, dp(ctx, 6), dp(ctx, 3))
    c.addView(seta)

    fun atual(): String? = when (t) {
        0 -> eq.decoracao
        1 -> eq.efeito
        2 -> eq.placa
        3 -> eq.moldura
        else -> null
    }

    fun atualizar() {
        val item = doTipo.firstOrNull { it.sku == atual() }
        nome.text = item?.nome ?: if (t == 2) tr("Ver minhas placas", "View my nameplates") else tr("Nenhum", "None")
        if (item != null) {
            img.visibility = View.VISIBLE
            img.setImageDrawable(null)
            carregarNoImg(img, item)
        } else {
            img.visibility = View.GONE
            nome.setPadding(dp(ctx, 4), dp(ctx, 12), dp(ctx, 8), dp(ctx, 12))
        }
    }
    atualizar()

    c.setOnClickListener { aoTocar { atualizar() } }
    val lp = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )
    lp.setMargins(dp(ctx, 12), 0, dp(ctx, 12), 0)
    c.layoutParams = lp
    return c
}

private fun fundo(ctx: Context, selecionado: Boolean): GradientDrawable {
    val g = GradientDrawable()
    g.cornerRadius = dp(ctx, 10).toFloat()
    g.setColor(Color.argb(215, 30, 31, 34))
    g.setStroke(
        dp(ctx, 2),
        if (selecionado) Color.rgb(88, 101, 242) else Color.argb(90, 255, 255, 255)
    )
    return g
}

// Ícone "proibido" (círculo com barra), desenhado em vez do caractere ⊘ para poder ficar grande
class IconeNenhum(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        p.color = Color.rgb(190, 192, 198)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        p.strokeWidth = w * 0.09f
        val cx = w / 2f
        val cy = height / 2f
        val r = w / 2f - p.strokeWidth
        canvas.drawCircle(cx, cy, r, p)
        val d = r * 0.707f
        canvas.drawLine(cx - d, cy - d, cx + d, cy + d, p)
    }
}

private fun celulaNenhum(ctx: Context): Quadrado {
    val f = Quadrado(ctx)
    f.background = fundo(ctx, false)
    val col = LinearLayout(ctx)
    col.orientation = LinearLayout.VERTICAL
    col.gravity = Gravity.CENTER
    col.addView(IconeNenhum(ctx), LinearLayout.LayoutParams(dp(ctx, 34), dp(ctx, 34)))
    val t = TextView(ctx)
    t.text = tr("Nenhum", "None")
    t.gravity = Gravity.CENTER
    t.textSize = 14f
    t.setTextColor(Color.rgb(190, 192, 198))
    t.setPadding(0, dp(ctx, 8), 0, 0)
    col.addView(t)
    f.addView(
        col,
        FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
    )
    return f
}

private fun celulaItem(ctx: Context, item: Item): Quadrado {
    val f = Quadrado(ctx)
    f.background = fundo(ctx, false)
    f.outlineProvider = ViewOutlineProvider.BACKGROUND
    f.clipToOutline = true

    val img = ImageView(ctx)
    val preenche = item.tipo == 1 || item.tipo == 2
    // efeitos e placas preenchem a célula; decorações ficam menores no meio; molduras um pouco maiores
    val p = if (preenche) dp(ctx, 3) else if (item.tipo == 0) dp(ctx, 28) else dp(ctx, 18)
    img.setPadding(p, p, p, p)
    img.scaleType = if (preenche) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER
    if (item.tipo == 3) img.setBackgroundColor(corFundoImagem(3))
    f.addView(
        img,
        FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
    )

    val pronto = bitmaps[item.sku]
    if (pronto != null) {
        img.setImageBitmap(pronto)
    } else if (item.tipo == 0) {
        if (item.asset != null) {
            carregarImagem(
                img,
                "https://cdn.discordapp.com/avatar-decoration-presets/${item.asset}.png?size=256",
                item.sku
            )
        }
    } else {
        carregarProduto(img, item)
    }

    if (item.nitro) {
        val nitro = NitroSelo(ctx)
        val lp = FrameLayout.LayoutParams(dp(ctx, 24), dp(ctx, 24), Gravity.TOP or Gravity.END)
        lp.setMargins(0, dp(ctx, 4), dp(ctx, 4), 0)
        f.addView(nitro, lp)
    }

    return f
}

private fun htmlDeco(avatarUrl: String?, asset: String?): String {
    val deco = if (asset != null) {
        "https://cdn.discordapp.com/avatar-decoration-presets/$asset.png?size=256&passthrough=true"
    } else {
        null
    }
    val foto = if (avatarUrl != null) "<img src='$avatarUrl'>" else ""
    val dec = if (deco != null) "<img class=\"dec\" src=\"$deco\">" else ""

    val css = "html,body{margin:0;height:100%;background:transparent}" +
        "body{display:flex;align-items:center;justify-content:center;overflow:hidden}" +
        ".av{position:relative;width:130px;height:130px}" +
        ".foto{position:absolute;left:8.5%;top:8.5%;width:83%;height:83%;border-radius:50%;" +
        "overflow:hidden;background:#50545c}" +
        ".foto img{width:100%;height:100%;object-fit:cover;display:block}" +
        ".dec{position:absolute;left:0;top:0;width:100%;height:100%}"

    return "<!DOCTYPE html><html><head>" +
        "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">" +
        "<style>$css</style></head><body>" +
        "<div class=\"av\"><div class=\"foto\">$foto</div>$dec</div>" +
        "</body></html>"
}

private fun bmpBase64DataUrl(bmp: Bitmap?): String? {
    if (bmp == null) return null
    return try {
        val out = java.io.ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 85, out)
        "data:image/png;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    } catch (_: Throwable) {
        null
    }
}

private fun normalizarUrlEfeito(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    val limpo = raw.trim()
    return when {
        limpo.startsWith("http://") || limpo.startsWith("https://") -> limpo
        limpo.startsWith("/") -> "https://cdn.discordapp.com$limpo"
        limpo.matches(Regex("^[a-fA-F0-9]{32,128}$")) ->
            "https://cdn.discordapp.com/media/v1/collectibles-shop/$limpo"
        else -> "https://cdn.discordapp.com/$limpo"
    }
}

// Preview do efeito de perfil sobre o card:
// Exibe as camadas animadas (effects) e mantém a imagem de prévia/fallback visível quando necessário
private fun htmlPerfil(
    avatarUrl: String?,
    decoAsset: String?,
    nome: String?,
    efeitos: String?,
    fallbackUrl: String?
): String {
    val fbUrl = (fallbackUrl ?: "").replace("'", "\\'")
    val camadasJson = (efeitos ?: "[]").replace("</", "<\\/")

    val css = """
        html,body{margin:0;height:100%;background:transparent;overflow:hidden}
        body{display:flex;align-items:center;justify-content:center;box-sizing:border-box}
        .stage{position:relative;width:190px;height:230px;overflow:hidden;border-radius:12px}
        #layersBox{position:absolute;inset:0;width:100%;height:100%;pointer-events:none;z-index:3}
        .fx-layer{position:absolute;max-width:none;pointer-events:none;transition:opacity 180ms ease}
        #fbStatic{position:absolute;inset:0;width:100%;height:100%;object-fit:contain;pointer-events:none;z-index:2}
    """.trimIndent()

    return """<!DOCTYPE html><html><head>
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <style>$css</style></head><body>
        <div class="stage">
          <img id="fbStatic" src="$fbUrl" style="display:none">
          <div id="layersBox"></div>
        </div>
        <script>
        (function(){
          var layersData = $camadasJson;
          var box = document.getElementById('layersBox');
          var fbEl = document.getElementById('fbStatic');
          var w = 190, h = 230;
          var scaleX = w / 450;
          var scaleY = h / 880;
          var anyLoaded = false;
          var layerNodes = [];

          if (fbEl && fbEl.getAttribute('src')) {
            fbEl.style.display = 'block';
            fbEl.onload = function(){ if(!anyLoaded) fbEl.style.display = 'block'; };
            fbEl.onerror = function(){ if(!anyLoaded) fbEl.style.display = 'none'; };
          }

          function normUrl(u){
            if(!u || typeof u !== 'string') return '';
            u = u.trim();
            if(u.indexOf('http://') === 0 || u.indexOf('https://') === 0) return u;
            if(u.charAt(0) === '/') return 'https://cdn.discordapp.com' + u;
            if(/^[a-fA-F0-9]{32,128}$/.test(u)) return 'https://cdn.discordapp.com/media/v1/collectibles-shop/' + u;
            return 'https://cdn.discordapp.com/' + u;
          }

          function pickLayerUrl(obj){
            if(!obj) return '';
            if(typeof obj === 'string') return normUrl(obj);
            var candidates = [obj.src, obj.loopSrc, obj.introSrc, obj.url, obj.asset];
            for(var i = 0; i < candidates.length; i++){
              var n = normUrl(candidates[i]);
              if(n) return n;
            }
            if(Array.isArray(obj.randomizedSources) && obj.randomizedSources.length > 0){
              var rn = normUrl(obj.randomizedSources[0]);
              if(rn) return rn;
            }
            return '';
          }

          function buildAllLayers(){
            box.innerHTML = '';
            layerNodes = [];
            if(!Array.isArray(layersData) || layersData.length === 0) return;

            layersData.forEach(function(l, idx){
              var url = pickLayerUrl(l);
              if(!url) return;

              var el = document.createElement('img');
              el.className = 'fx-layer';
              var pos = l.position || {x: 0, y: 0};
              var lw = Number(l.width || 450) * scaleX;
              var lh = Number(l.height || 880) * scaleY;
              var lx = Number(pos.x || 0) * scaleX;
              var ly = Number(pos.y || 0) * scaleY;

              if(lw <= 0 || lw > w * 2.2) lw = w;
              if(lh <= 0 || lh > h * 2.2) lh = h;
              if(lx < -lw * 0.6 || lx > w * 0.85) lx = (w - lw) * 0.5;
              if(ly < -lh * 0.6 || ly > h * 0.85) ly = (h - lh) * 0.5;

              var zVal = Number(l.zIndex);
              var cssZ = (!isNaN(zVal) && zVal > 0) ? (3 + (zVal % 5)) : (3 + (idx % 5));

              el.style.left = lx + 'px';
              el.style.top = ly + 'px';
              el.style.width = lw + 'px';
              el.style.height = lh + 'px';
              el.style.zIndex = String(cssZ);
              el.style.opacity = '0';

              el.onload = function(){
                if(el.naturalWidth > 0 && el.naturalHeight > 0){
                  anyLoaded = true;
                  if(fbEl) fbEl.style.display = 'none';
                }
              };
              el.onerror = function(){
                el.style.display = 'none';
                if(!anyLoaded && fbEl && fbEl.getAttribute('src')) fbEl.style.display = 'block';
              };

              el.src = url;
              box.appendChild(el);

              var rawStart = Math.max(0, Number(l.start || 0));
              var startMs = Math.min(450, rawStart > 1500 ? Math.floor(rawStart * 0.08) : rawStart);
              var durMs = Math.max(1800, Math.min(Number(l.duration || 4000), 9000));
              var isLoop = Boolean(l.loop);
              var loopDelayMs = Math.max(0, Math.min(Number(l.loopDelay || 0), 2000));

              layerNodes.push({
                el: el,
                startMs: startMs,
                durMs: durMs,
                isLoop: isLoop,
                loopDelayMs: loopDelayMs
              });
            });

            runTimeline();
          }

          function runTimeline(){
            layerNodes.forEach(function(node, i){
              function playOnce(primeiro){
                var delay = primeiro ? Math.min(350, node.startMs + i * 80) : node.startMs;
                setTimeout(function(){
                  node.el.style.opacity = '1';
                  setTimeout(function(){
                    if(node.isLoop && node.loopDelayMs > 0){
                      node.el.style.opacity = '0';
                      setTimeout(function(){ playOnce(false); }, node.loopDelayMs);
                    } else if(!node.isLoop){
                      setTimeout(function(){ playOnce(false); }, 600);
                    }
                  }, node.durMs);
                }, delay);
              }
              playOnce(true);
            });
          }

          buildAllLayers();
        })();
        </script></body></html>"""
}

private fun htmlPlaca(video: String): String {
    val css = "html,body{margin:0;height:100%;background:transparent;overflow:hidden}" +
        "video{width:100%;height:100%;object-fit:cover;display:block;pointer-events:none}" +
        "video::-webkit-media-controls,video::-webkit-media-controls-enclosure," +
        "video::-webkit-media-controls-panel,video::-webkit-media-controls-start-playback-button" +
        "{display:none!important;-webkit-appearance:none}"
    return """<!DOCTYPE html><html><head>
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <style>$css</style></head><body>
        <video id="v" src="$video" autoplay loop muted playsinline
          disablepictureinpicture controlsList="nodownload nofullscreen noremoteplayback"></video>
        <script>
        var v=document.getElementById('v'), avisou=false;
        v.controls=false; v.muted=true;
        function notificar(){
          if(!avisou && window.PlacaBridge && PlacaBridge.pronto){
            avisou=true;
            PlacaBridge.pronto();
          }
        }
        function tocar(){
          var p=v.play();
          if(p && p.then){ p.then(notificar).catch(function(){}); }
        }
        v.addEventListener('playing',notificar);
        v.addEventListener('canplay',tocar);
        v.addEventListener('pause',tocar);
        tocar();
        </script></body></html>"""
}

@SuppressLint("SetJavaScriptEnabled")
private fun abrirSheet(
    ctx: Context,
    t: Int,
    itens: List<Item>,
    eq: Equipados,
    ocultar: View,
    fundoSolido: Boolean,
    aoFechar: () -> Unit
) {
    fun atual(): String? = when (t) {
        0 -> eq.decoracao
        1 -> eq.efeito
        2 -> eq.placa
        3 -> eq.moldura
        else -> null
    }

    val podeAplicar = t == 0 || t == 2 || ((t == 1 || t == 3) && eq.lido)
    val podeNenhum = podeAplicar

    var selecionado: Item? = itens.firstOrNull { it.sku == atual() }
    val dm = ctx.resources.displayMetrics

    val raiz = LinearLayout(ctx)
    raiz.orientation = LinearLayout.VERTICAL
    raiz.setPadding(0, dp(ctx, 10), 0, 0)
    if (fundoSolido) {
        val bgSheet = GradientDrawable()
        bgSheet.cornerRadii = floatArrayOf(
            dp(ctx, 18).toFloat(), dp(ctx, 18).toFloat(),
            dp(ctx, 18).toFloat(), dp(ctx, 18).toFloat(),
            0f, 0f, 0f, 0f
        )
        bgSheet.setColor(Color.rgb(24, 25, 29))
        raiz.background = bgSheet
    }

    // Cabeçalho com botão voltar no topo esquerdo para trocar outra categoria facilmente
    val topoBar = FrameLayout(ctx)
    topoBar.setPadding(dp(ctx, 12), 0, dp(ctx, 12), dp(ctx, 4))

    val btnVoltar = TextView(ctx)
    btnVoltar.text = tr("← Categorias", "← Categories")
    btnVoltar.textSize = 14f
    btnVoltar.setTextColor(Color.rgb(180, 184, 194))
    btnVoltar.setPadding(dp(ctx, 6), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
    topoBar.addView(btnVoltar, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.START or Gravity.CENTER_VERTICAL))

    val titulo = TextView(ctx)
    titulo.text = tituloSheet(t)
    titulo.textSize = 17f
    titulo.setTypeface(null, Typeface.BOLD)
    titulo.setTextColor(Color.WHITE)
    titulo.gravity = Gravity.CENTER
    topoBar.addView(titulo, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))

    raiz.addView(topoBar)

    val alturaPrev = when (t) {
        0 -> 140
        1 -> 265
        2 -> 150
        3 -> 220
        else -> 110
    }
    val holder = FrameLayout(ctx)
    holder.clipChildren = false
    holder.clipToPadding = false
    val lpHolder = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, alturaPrev))
    lpHolder.setMargins(0, dp(ctx, 4), 0, 0)
    raiz.addView(holder, lpHolder)

    var web: WebView? = null
    var webPlaca: WebView? = null
    var ultimaPlaca: String? = null
    var caixa: ImageView? = null

    if (t == 0 || t == 1) {
        val w = WebView(ctx)
        w.settings.javaScriptEnabled = true
        w.settings.domStorageEnabled = true
        w.settings.loadsImagesAutomatically = true
        w.settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        w.setBackgroundColor(Color.TRANSPARENT)
        w.isVerticalScrollBarEnabled = false
        w.isHorizontalScrollBarEnabled = false
        holder.addView(
            w,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        web = w
    } else if (t == 2) {
        val mock = montarMockPlaca(ctx, holder, eq)
        caixa = mock.first
        webPlaca = mock.second
        webPlaca.addJavascriptInterface(PontePlaca {
            Utils.mainThread.post {
                webPlaca?.animate()?.alpha(1f)?.setDuration(120)?.start()
            }
        }, "PlacaBridge")
    } else {
        val img = ImageView(ctx)
        val bg = GradientDrawable()
        bg.cornerRadius = dp(ctx, 12).toFloat()
        bg.setColor(if (t == 3) corFundoImagem(3) else Color.argb(170, 30, 31, 34))
        img.background = bg
        img.outlineProvider = ViewOutlineProvider.BACKGROUND
        img.clipToOutline = true
        img.scaleType = ImageView.ScaleType.FIT_CENTER
        val larg = if (t == 3) 180 else 300
        val alt = if (t == 3) 210 else 100
        holder.addView(img, FrameLayout.LayoutParams(dp(ctx, larg), dp(ctx, alt), Gravity.CENTER))
        caixa = img
    }

    val nome = TextView(ctx)
    nome.textSize = 18f
    nome.setTypeface(null, Typeface.BOLD)
    nome.setTextColor(Color.WHITE)
    nome.gravity = Gravity.CENTER
    nome.setPadding(dp(ctx, 16), dp(ctx, 8), dp(ctx, 16), 0)
    raiz.addView(nome)

    val sub = TextView(ctx)
    sub.textSize = 13f
    sub.gravity = Gravity.CENTER
    sub.setPadding(dp(ctx, 16), dp(ctx, 2), dp(ctx, 16), dp(ctx, 8))
    raiz.addView(sub)

    val scroll = ScrollView(ctx)
    val conteudo = LinearLayout(ctx)
    conteudo.orientation = LinearLayout.VERTICAL
    conteudo.setPadding(dp(ctx, 8), dp(ctx, 4), dp(ctx, 8), dp(ctx, 16))
    scroll.addView(conteudo)
    raiz.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

    val botao = TextView(ctx)
    botao.textSize = 16f
    botao.setTypeface(null, Typeface.BOLD)
    botao.setTextColor(Color.WHITE)
    botao.gravity = Gravity.CENTER
    val bgBotao = GradientDrawable()
    bgBotao.cornerRadius = dp(ctx, 8).toFloat()
    bgBotao.setColor(Color.rgb(88, 101, 242))
    botao.background = bgBotao
    botao.setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14))
    val lpBotao = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )
    lpBotao.setMargins(dp(ctx, 16), dp(ctx, 8), dp(ctx, 16), dp(ctx, 16))
    raiz.addView(botao, lpBotao)

    val celulas = HashMap<String, Quadrado>()
    var celNenhum: Quadrado? = null

    fun pintar() {
        celNenhum?.background = fundo(ctx, selecionado == null)
        for (item in itens) {
            celulas[item.sku]?.background = fundo(ctx, selecionado?.sku == item.sku)
        }
    }

    fun atualizarPreview() {
        val s = selecionado
        nome.text = s?.nome ?: if (podeNenhum) tr("Nenhum", "None") else tr("Toque num item para ver a prévia", "Tap an item to preview it")

        if (s != null && s.sku == atual()) {
            sub.text = tr("✓ Equipado agora", "✓ Equipped now")
            sub.setTextColor(Color.rgb(87, 242, 135))
        } else if (s != null && s.nitro) {
            sub.text = tr("Exclusivo do Nitro", "Nitro exclusive")
            sub.setTextColor(Color.rgb(235, 69, 158))
        } else {
            sub.text = ""
        }

        val html = if (t == 1) {
            val cfg = s?.let { synchronized(efeitosCache) { efeitosCfg[it.sku] } }
            val fallback = s?.let { synchronized(efeitosCache) { efeitosCache[it.sku]?.firstOrNull() } }
                ?: s?.let { bmpBase64DataUrl(bitmaps[it.sku]) }
            htmlPerfil(eq.avatarUrl, eq.decoracaoAsset, eq.nome, cfg, fallback)
        } else {
            htmlDeco(eq.avatarUrl, s?.asset)
        }
        web?.loadDataWithBaseURL("https://discord.com", html, "text/html", "utf-8", null)

        if (caixa != null) {
            val grande = if (s == null) null else if (t == 2) (largos[s.sku] ?: bitmaps[s.sku]) else bitmaps[s.sku]
            caixa.setImageBitmap(grande)
        }
        val wp = webPlaca
        if (wp != null) {
            val base = s?.asset?.let { if (it.endsWith("/")) it else "$it/" }
            if (base != ultimaPlaca) {
                ultimaPlaca = base
                wp.animate().cancel()
                wp.alpha = 0f
                val htmlPlaca = if (base != null) {
                    htmlPlaca("https://cdn.discordapp.com/assets/collectibles/${base}asset.webm")
                } else {
                    "<html><body style='background:transparent'></body></html>"
                }
                wp.loadDataWithBaseURL("https://discord.com", htmlPlaca, "text/html", "utf-8", null)
            }
        }
    }

    fun atualizarBotao() {
        val mudou = selecionado?.sku != atual()
        val ativo = podeAplicar && mudou
        botao.text = if (podeAplicar) tr("Aplicar", "Apply") else tr("Ainda não dá para equipar este tipo", "Can't equip this type yet")
        botao.alpha = if (ativo) 1f else 0.45f
        botao.isEnabled = ativo
    }

    fun atualizarTudo() {
        pintar()
        atualizarPreview()
        atualizarBotao()
    }

    botao.setOnClickListener {
        val s = selecionado
        val sku = s?.sku
        when (t) {
            0 -> enviarVarios(
                ctx, corposDecoracao(sku, s?.asset),
                { decoracaoAtual() }, sku,
                if (sku != null) tr("Decoração trocada!", "Decoration changed!") else tr("Decoração removida!", "Decoration removed!")
            ) {
                eq.decoracao = sku
                eq.decoracaoAsset = s?.asset
                atualizarTudo()
            }
            1 -> enviar(
                ctx, "$API/profile", corpoPerfil(sku, eq.moldura),
                if (sku != null) tr("Efeito trocado!", "Effect changed!") else tr("Efeito removido!", "Effect removed!")
            ) {
                eq.efeito = sku
                atualizarTudo()
            }
            2 -> enviarVarios(
                ctx, corposPlaca(sku, eq),
                { placaAtual() }, sku,
                if (sku != null) tr("Placa trocada!", "Nameplate changed!") else tr("Placa removida!", "Nameplate removed!")
            ) {
                eq.placa = sku
                atualizarTudo()
            }
            3 -> enviar(
                ctx, "$API/profile", corpoPerfil(eq.efeito, sku),
                if (sku != null) tr("Moldura trocada!", "Frame changed!") else tr("Moldura removida!", "Frame removed!")
            ) {
                eq.moldura = sku
                atualizarTudo()
            }
        }
    }

    fun celula(item: Item): View {
        val c = celulaItem(ctx, item)
        celulas[item.sku] = c
        c.setOnClickListener {
            selecionado = item
            atualizarTudo()
        }
        return c
    }

    fun adicionarGrade(views: List<View>) {
        for (grupo in views.chunked(3)) {
            val fileira = LinearLayout(ctx)
            fileira.orientation = LinearLayout.HORIZONTAL
            for (c in grupo) {
                val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                lp.setMargins(dp(ctx, 10), dp(ctx, 12), dp(ctx, 10), dp(ctx, 12))
                fileira.addView(c, lp)
            }
            for (k in grupo.size until 3) {
                val vazio = View(ctx)
                val lp = LinearLayout.LayoutParams(0, 1, 1f)
                lp.setMargins(dp(ctx, 10), dp(ctx, 12), dp(ctx, 10), dp(ctx, 12))
                fileira.addView(vazio, lp)
            }
            conteudo.addView(fileira)
        }
    }

    val primeiras = mutableListOf<View>()
    if (podeNenhum) {
        val n = celulaNenhum(ctx)
        n.setOnClickListener {
            selecionado = null
            atualizarTudo()
        }
        celNenhum = n
        primeiras.add(n)
    }
    for (item in itens.filter { !it.nitro }) primeiras.add(celula(item))
    adicionarGrade(primeiras)

    val nitros = itens.filter { it.nitro }
    if (nitros.isNotEmpty()) {
        val cab = TextView(ctx)
        cab.text = tr("Exclusivo do Nitro", "Nitro exclusive")
        cab.textSize = 15f
        cab.setTypeface(null, Typeface.BOLD)
        cab.setTextColor(Color.WHITE)
        cab.setPadding(dp(ctx, 8), dp(ctx, 16), dp(ctx, 8), dp(ctx, 4))
        conteudo.addView(cab)
        adicionarGrade(nitros.map { celula(it) })
    }

    aoBaixar = { chave ->
        if (t != 0 && t != 1 && chave == selecionado?.sku) atualizarPreview()
    }

    val d = Dialog(ctx)
    d.requestWindowFeature(Window.FEATURE_NO_TITLE)
    d.setContentView(raiz)
    d.window?.setBackgroundDrawable(ColorDrawable(if (fundoSolido) Color.rgb(24, 25, 29) else Color.TRANSPARENT))
    if (!fundoSolido) {
        d.window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
    }
    btnVoltar.setOnClickListener { d.dismiss() }
    d.setOnDismissListener {
        aoBaixar = null
        web?.destroy()
        webPlaca?.destroy()
        ocultar.visibility = View.VISIBLE
        aoFechar()
    }
    ocultar.visibility = View.INVISIBLE
    d.show()
    d.window?.setLayout(
        LinearLayout.LayoutParams.MATCH_PARENT,
        (dm.heightPixels * 0.93f).toInt()
    )
    d.window?.setGravity(Gravity.BOTTOM)

    atualizarTudo()

    if (t == 1) {
        val skusFx = itens.map { it.sku }
        Utils.threadPool.execute {
            try {
                mapaEfeitos(skusFx)
            } catch (e: Throwable) {
                Log.e(TAG, "efeitos: ${e.message}")
            }
            Utils.mainThread.post { atualizarPreview() }
        }
    }
}

private fun carregarImagem(img: ImageView, url: String, chave: String) {
    Utils.threadPool.execute {
        try {
            baixar(img, url, chave)
        } catch (e: Throwable) {
            Log.e(TAG, "avatar sem prévia: ${e.message} ($url)")
        }
    }
}

private val tiposAvisados = HashSet<Int>()

private fun avisarErro(tipo: Int, msg: String) {
    Log.e(TAG, msg)
    val novo = synchronized(tiposAvisados) { tiposAvisados.add(tipo) }
    if (novo) {
        Utils.showToast(tr("Prévia falhou (tipo $tipo): ${msg.take(220)}", "Preview failed (type $tipo): ${msg.take(220)}"))
    }
}

private val efeitosCache = HashMap<String, List<String>>()
private val efeitosCfg = HashMap<String, String>()
private var cfgLogado = false
private var efeitosLido = false

private fun registrarEfeitoObj(c: JSONObject) {
    val sku = texto(c, "sku_id") ?: texto(c, "skuId") ?: return
    val links = listOfNotNull(
        texto(c, "thumbnailPreviewSrc"),
        texto(c, "reducedMotionSrc")
    ).map { normalizarUrlEfeito(it) }.filter { it.startsWith("http") }
    if (links.isNotEmpty()) {
        val mesclado = (efeitosCache[sku] ?: emptyList()).toMutableList()
        for (l in links) if (!mesclado.contains(l)) mesclado.add(l)
        efeitosCache[sku] = mesclado
    }

    val camadasFx = c.optJSONArray("effects") ?: c.optJSONObject("profile_effect")?.optJSONArray("effects")
    if (camadasFx != null && camadasFx.length() > 0) {
        efeitosCfg[sku] = camadasFx.toString()
        val atualLista = (efeitosCache[sku] ?: emptyList()).toMutableList()
        for (j in 0 until camadasFx.length()) {
            val fxObj = camadasFx.optJSONObject(j) ?: continue
            var uSrc = texto(fxObj, "src") ?: texto(fxObj, "loopSrc") ?: texto(fxObj, "introSrc")
            if (uSrc.isNullOrBlank()) {
                val randArr = fxObj.optJSONArray("randomizedSources")
                if (randArr != null && randArr.length() > 0) {
                    uSrc = randArr.optString(0, "")
                }
            }
            if (!uSrc.isNullOrBlank()) {
                val norm = normalizarUrlEfeito(uSrc)
                if (!atualLista.contains(norm)) atualLista.add(norm)
            }
        }
        efeitosCache[sku] = atualLista
    }
}

private fun buscarEfeitosStorefront(skus: List<String>) {
    if (skus.isEmpty()) return
    try {
        for (lote in skus.distinct().chunked(25)) {
            val querySkus = lote.joinToString("&sku_ids=")
            val url = "https://discord.com/api/v9/storefront/products/skus?country_code=BR&sku_ids=$querySkus&locale=pt-BR&with_bundled_skus=true"
            val res = Http.Request.newDiscordRNRequest(url, "GET").execute()
            val produtos = JSONObject(res.text()).optJSONArray("products") ?: continue
            for (i in 0 until produtos.length()) {
                val p = produtos.optJSONObject(i) ?: continue
                val col = p.optJSONObject("tenant_metadata")?.optJSONObject("collectibles") ?: continue
                val chaves = col.keys()
                while (chaves.hasNext()) {
                    val obj = col.optJSONObject(chaves.next()) ?: continue
                    if (obj.optInt("type", -1) == 1) registrarEfeitoObj(obj)
                }
            }
        }
    } catch (e: Throwable) {
        Log.e(TAG, "storefront skus efeitos: ${e.message}")
    }
}

private fun mapaEfeitos(skusEfeitos: List<String> = emptyList()): Map<String, List<String>> {
    synchronized(efeitosCache) {
        if (!efeitosLido) {
            try {
                val res = Http.Request
                    .newDiscordRNRequest("https://discord.com/api/v9/user-profile-effects", "GET")
                    .execute()
                val arr = JSONObject(res.text()).optJSONArray("profile_effect_configs")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val c = arr.optJSONObject(i) ?: continue
                        registrarEfeitoObj(c)
                    }
                }
            } catch (e: Throwable) {
                Log.e(TAG, "user-profile-effects: ${e.message}")
            } finally {
                efeitosLido = true
            }
        }
        val faltando = skusEfeitos.filter { efeitosCfg[it].isNullOrBlank() }
        if (faltando.isNotEmpty()) {
            buscarEfeitosStorefront(faltando)
        }
        return efeitosCache
    }
}

private fun carregarProduto(img: ImageView, item: Item) {
    Utils.threadPool.execute {
        if (item.tipo == 3 && item.camadas.isNotEmpty()) {
            try {
                val imgs = HashMap<String, Bitmap>()
                var erroCamada: String? = null
                for (c in item.camadas) {
                    val u = urlCamada(item.sku, c.id)
                    try {
                        imgs[c.id] = obterBitmap(u, 700)
                    } catch (e: Throwable) {
                        erroCamada = "${e.message} ($u)"
                        Log.e(TAG, "camada falhou: $erroCamada")
                    }
                }
                if (imgs.isEmpty()) {
                    avisarErro(3, erroCamada ?: tr("sem imagens nas camadas de ${item.nome}", "no image layers for ${item.nome}"))
                    return@execute
                }
                val composto = comporMoldura(item, imgs)
                bitmaps[item.sku] = composto
                Utils.mainThread.post {
                    img.setImageBitmap(composto)
                    aoBaixar?.invoke(item.sku)
                }
            } catch (e: Throwable) {
                avisarErro(3, e.message ?: tr("erro ao montar a moldura", "error building the frame"))
            }
            return@execute
        }

        val urls = mutableListOf<String>()
        var erro: String? = null

        try {
            if (item.tipo == 1) mapaEfeitos()[item.sku]?.let { urls.addAll(it) }
        } catch (e: Throwable) {
            erro = tr("lista de efeitos: ${e.message}", "effects list: ${e.message}")
        }
        if (item.tipo == 2 && item.asset != null) {
            val base = if (item.asset.endsWith("/")) item.asset else "${item.asset}/"
            urls.add("https://cdn.discordapp.com/assets/collectibles/${base}static.png")
        }

        try {
            urls.addAll(urlsProdutoApi(item.sku))
        } catch (e: Throwable) {
            erro = tr("produto ${item.sku}: ${e.message}", "product ${item.sku}: ${e.message}")
        }

        if (item.tipo == 3 && item.asset != null) {
            val base = if (item.asset.endsWith("/")) item.asset else "${item.asset}/"
            urls.add("https://cdn.discordapp.com/assets/collectibles/${base}static.png")
            urls.add("https://cdn.discordapp.com/assets/collectibles/${base}asset.png")
        }

        if (urls.isEmpty()) {
            avisarErro(item.tipo, tr("sem link (asset=${item.asset}) ${item.nome}. ${erro ?: ""}", "no link (asset=${item.asset}) ${item.nome}. ${erro ?: ""}"))
            return@execute
        }

        for (u in urls.distinct()) {
            try {
                baixar(img, u, item.sku, item.tipo == 2)
                return@execute
            } catch (e: Throwable) {
                erro = "${e.message} ($u)"
                Log.e(TAG, "falhou tipo=${item.tipo}: $erro")
            }
        }
        avisarErro(item.tipo, erro ?: tr("erro desconhecido", "unknown error"))
    }
}

private fun urlCamada(sku: String, idCamada: String): String =
    "https://cdn.discordapp.com/media/v1/collectibles-shop/$sku/$idCamada/static"

private fun lerMedida(d: JSONObject, sufixo: String, padrao: Int): Int {
    val ks = d.keys()
    while (ks.hasNext()) {
        val k = ks.next()
        if (k.endsWith(sufixo) && !d.isNull(k)) {
            val v = d.optInt(k, -1)
            if (v > 0) return v
        }
    }
    return padrao
}

private fun comporMoldura(item: Item, imgs: Map<String, Bitmap>): Bitmap {
    val w = 400
    val h = 520
    val saida = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val cv = Canvas(saida)
    val pimg = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    val ref = item.medidas[0].toFloat().coerceAtLeast(1f)
    val k = w / ref
    val topo = item.medidas[1] * k
    val base = h - item.medidas[2] * k
    val lado = item.medidas[3] * k

    fun desenhar(c: Camada) {
        val b = imgs[c.id] ?: return
        val altura = b.height * (w.toFloat() / b.width)
        val y = if (c.ancora == "bottom") h - altura else 0f
        cv.drawBitmap(b, null, RectF(0f, y, w.toFloat(), y + altura), pimg)
    }

    for (c in item.camadas) if (c.ordem == "back") desenhar(c)

    val pc = Paint(Paint.ANTI_ALIAS_FLAG)
    val raio = 18f
    pc.color = Color.rgb(43, 45, 49)
    cv.drawRoundRect(RectF(lado, topo, w - lado, base), raio, raio, pc)
    val faixa = topo + (base - topo) * 0.30f
    pc.color = Color.rgb(30, 31, 34)
    cv.drawRoundRect(RectF(lado, topo, w - lado, faixa), raio, raio, pc)
    val larg = w - 2 * lado
    val cx = lado + larg * 0.22f
    pc.color = Color.rgb(43, 45, 49)
    cv.drawCircle(cx, faixa, larg * 0.135f, pc)
    pc.color = Color.rgb(80, 84, 92)
    cv.drawCircle(cx, faixa, larg * 0.11f, pc)
    pc.color = Color.argb(150, 90, 93, 102)
    val y1 = faixa + larg * 0.17f
    cv.drawRoundRect(RectF(lado + larg * 0.08f, y1, lado + larg * 0.55f, y1 + 14f), 7f, 7f, pc)
    cv.drawRoundRect(RectF(lado + larg * 0.08f, y1 + 26f, lado + larg * 0.38f, y1 + 40f), 7f, 7f, pc)

    for (c in item.camadas) if (c.ordem != "back") desenhar(c)
    return saida
}

private fun urlsProdutoApi(sku: String): List<String> {
    val res = Http.Request
        .newDiscordRNRequest("https://discord.com/api/v9/collectibles-products/$sku?locale=pt-BR", "GET")
        .execute()
    val bruto = res.text()
    val itens = JSONObject(bruto).optJSONArray("items") ?: JSONArray()
    val achados = mutableListOf<String>()
    for (i in 0 until itens.length()) {
        val d = itens.optJSONObject(i) ?: continue
        texto(d, "thumbnailPreviewSrc")?.let { achados.add(it) }
        texto(d, "reducedMotionSrc")?.let { achados.add(it) }
        val chaves = d.keys()
        while (chaves.hasNext()) {
            val k = chaves.next()
            val v = texto(d, k) ?: continue
            val parece = k.contains("src", true) || k.contains("thumbnail", true) || k.contains("preview", true)
            if (parece) achados.add(v)
        }
    }
    val diretos = achados.map { normalizarUrlEfeito(it) }.filter { it.startsWith("http") }.distinct()
    if (diretos.isNotEmpty()) return diretos

    val todos = mutableListOf<String>()
    varrerUrls(JSONObject(bruto), todos)
    return todos.map { normalizarUrlEfeito(it) }.distinct()
}

private fun varrerUrls(v: Any?, out: MutableList<String>) {
    when (v) {
        is JSONObject -> {
            val ks = v.keys()
            while (ks.hasNext()) varrerUrls(v.opt(ks.next()), out)
        }
        is JSONArray -> {
            for (i in 0 until v.length()) varrerUrls(v.opt(i), out)
        }
        is String -> {
            val u = v.lowercase()
            val imagem = u.contains(".png") || u.contains(".webp") || u.contains(".jpg") ||
                u.contains(".jpeg") || u.contains("/assets/")
            val video = u.contains(".mp4") || u.contains(".webm")
            if (v.startsWith("http") && imagem && !video) out.add(v)
        }
    }
}

private fun recorteQuadrado(bmp: Bitmap): Bitmap {
    try {
        val w = bmp.width
        val h = bmp.height
        if (w <= h || h <= 0) return bmp
        val altura = 48
        val pw = ((w.toFloat() / h) * altura).toInt().coerceAtLeast(altura)
        val peq = Bitmap.createScaledBitmap(bmp, pw, altura, true)
        val px = IntArray(pw * altura)
        peq.getPixels(px, 0, pw, 0, 0, pw, altura)
        val col = FloatArray(pw)
        for (y in 0 until altura) {
            for (x in 0 until pw) {
                val c = px[y * pw + x]
                val a = Color.alpha(c) / 255f
                val lum = (Color.red(c) + Color.green(c) + Color.blue(c)) / 765f
                col[x] += a * lum
            }
        }
        var soma = 0f
        for (x in 0 until altura) soma += col[x]
        var melhor = soma
        var inicio = 0
        for (x in 1..(pw - altura)) {
            soma += col[x + altura - 1] - col[x - 1]
            if (soma >= melhor) {
                melhor = soma
                inicio = x
            }
        }
        val ox = ((inicio.toFloat() / pw) * w).toInt().coerceIn(0, w - h)
        return Bitmap.createBitmap(bmp, ox, 0, h, h)
    } catch (e: Throwable) {
        return bmp
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
private fun montarMockPlaca(ctx: Context, holder: FrameLayout, eq: Equipados): Pair<ImageView, WebView> {
    val col = LinearLayout(ctx)
    col.orientation = LinearLayout.VERTICAL
    val larg = minOf(ctx.resources.displayMetrics.widthPixels - dp(ctx, 48), dp(ctx, 340))

    fun esqueleto(): View {
        val l = LinearLayout(ctx)
        l.orientation = LinearLayout.HORIZONTAL
        l.gravity = Gravity.CENTER_VERTICAL
        l.alpha = 0.55f
        val bolinha = View(ctx)
        val bg1 = GradientDrawable()
        bg1.shape = GradientDrawable.OVAL
        bg1.setColor(Color.argb(160, 90, 93, 102))
        bolinha.background = bg1
        val lp1 = LinearLayout.LayoutParams(dp(ctx, 36), dp(ctx, 36))
        lp1.setMargins(dp(ctx, 12), 0, 0, 0)
        l.addView(bolinha, lp1)
        val barra = View(ctx)
        val bg2 = GradientDrawable()
        bg2.cornerRadius = dp(ctx, 6).toFloat()
        bg2.setColor(Color.argb(160, 90, 93, 102))
        barra.background = bg2
        val lp2 = LinearLayout.LayoutParams(dp(ctx, 120), dp(ctx, 12))
        lp2.setMargins(dp(ctx, 12), 0, 0, 0)
        l.addView(barra, lp2)
        return l
    }

    col.addView(esqueleto(), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 36)))

    val linha = FrameLayout(ctx)
    val bgLinha = GradientDrawable()
    bgLinha.cornerRadius = dp(ctx, 10).toFloat()
    bgLinha.setColor(Color.argb(190, 24, 20, 40))
    linha.background = bgLinha
    linha.outlineProvider = ViewOutlineProvider.BACKGROUND
    linha.clipToOutline = true

    val banner = ImageView(ctx)
    banner.scaleType = ImageView.ScaleType.CENTER_CROP
    linha.addView(
        banner,
        FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
    )

    val video = WebView(ctx)
    video.alpha = 0f
    video.setBackgroundColor(Color.TRANSPARENT)
    video.isVerticalScrollBarEnabled = false
    video.isHorizontalScrollBarEnabled = false
    video.settings.javaScriptEnabled = true
    video.settings.mediaPlaybackRequiresUserGesture = false
    video.isFocusable = false
    video.isClickable = false
    video.setOnTouchListener { _, _ -> true }
    linha.addView(
        video,
        FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
    )

    val pilha = FrameLayout(ctx)
    val av = ImageView(ctx)
    val bgAv = GradientDrawable()
    bgAv.shape = GradientDrawable.OVAL
    bgAv.setColor(Color.rgb(80, 84, 92))
    av.background = bgAv
    av.outlineProvider = ViewOutlineProvider.BACKGROUND
    av.clipToOutline = true
    av.scaleType = ImageView.ScaleType.CENTER_CROP
    val meuAvatar = eq.avatar
    if (meuAvatar != null) av.setImageBitmap(meuAvatar)
    pilha.addView(av, FrameLayout.LayoutParams(dp(ctx, 40), dp(ctx, 40), Gravity.CENTER))
    val decoBmp = eq.decoracao?.let { bitmaps[it] }
    if (decoBmp != null) {
        val d = ImageView(ctx)
        d.scaleType = ImageView.ScaleType.FIT_CENTER
        d.setImageBitmap(decoBmp)
        pilha.addView(d, FrameLayout.LayoutParams(dp(ctx, 48), dp(ctx, 48)))
    }
    val lpPilha = FrameLayout.LayoutParams(dp(ctx, 48), dp(ctx, 48), Gravity.CENTER_VERTICAL or Gravity.START)
    lpPilha.setMargins(dp(ctx, 8), 0, 0, 0)
    linha.addView(pilha, lpPilha)

    val nome = TextView(ctx)
    nome.text = eq.nome ?: tr("Você", "You")
    nome.textSize = 16f
    nome.setTypeface(null, Typeface.BOLD)
    nome.setTextColor(Color.WHITE)
    val lpNome = FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.WRAP_CONTENT,
        FrameLayout.LayoutParams.WRAP_CONTENT,
        Gravity.CENTER_VERTICAL or Gravity.START
    )
    lpNome.setMargins(dp(ctx, 66), 0, 0, 0)
    linha.addView(nome, lpNome)

    val lpLinha = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 56))
    lpLinha.setMargins(0, dp(ctx, 6), 0, dp(ctx, 6))
    col.addView(linha, lpLinha)

    col.addView(esqueleto(), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 36)))

    holder.addView(
        col,
        FrameLayout.LayoutParams(larg, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
    )
    return Pair(banner, video)
}

private fun obterBitmap(url: String, maxLarg: Int = 512): Bitmap {
    val con = URL(url).openConnection() as HttpURLConnection
    con.setRequestProperty(
        "User-Agent",
        "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
    )
    con.setRequestProperty("Accept", "image/*")
    con.connectTimeout = 15000
    con.readTimeout = 15000
    val codigo = con.responseCode
    if (codigo !in 200..299) throw RuntimeException("HTTP $codigo")
    val bytes = con.inputStream.use { it.readBytes() }

    val limites = BitmapFactory.Options()
    limites.inJustDecodeBounds = true
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, limites)
    if (limites.outWidth <= 0) throw RuntimeException(tr("formato de imagem não suportado", "unsupported image format"))
    var amostra = 1
    while (limites.outWidth / amostra > maxLarg) amostra *= 2
    val op = BitmapFactory.Options()
    op.inSampleSize = amostra
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, op)
        ?: throw RuntimeException(tr("não consegui decodificar a imagem", "couldn't decode the image"))
}

private fun baixar(img: ImageView, url: String, chave: String, placa: Boolean = false) {
    val bmp = obterBitmap(url)
    val mostrar = if (placa) recorteQuadrado(bmp) else bmp
    if (placa) largos[chave] = bmp
    bitmaps[chave] = mostrar
    Utils.mainThread.post {
        img.setImageBitmap(mostrar)
        aoBaixar?.invoke(chave)
    }
}

private fun lerEquipados(): Equipados {
    val eq = Equipados()
    try {
        val me = JSONObject(Http.Request.newDiscordRNRequest(API, "GET").execute().text())
        val id = texto(me, "id") ?: return eq

        val hash = texto(me, "avatar")
        if (hash != null) eq.avatarUrl = "https://cdn.discordapp.com/avatars/$id/$hash.png?size=256"
        eq.nome = texto(me, "global_name") ?: texto(me, "username")
        val dec = me.optJSONObject("avatar_decoration_data")
        if (dec != null) {
            eq.decoracao = texto(dec, "sku_id")
            eq.decoracaoAsset = texto(dec, "asset")
        }
        val placaObj = me.optJSONObject("collectibles")?.optJSONObject("nameplate")
        if (placaObj != null) eq.placa = texto(placaObj, "sku_id")

        val res = Http.Request
            .newDiscordRNRequest(
                "$BASE/$id/profile?type=account_popout&with_mutual_guilds=false" +
                    "&with_mutual_friends=false&with_mutual_friends_count=false",
                "GET"
            )
            .execute()
        val raiz = JSONTokener(res.text()).nextValue()
        val perfil = (raiz as? JSONObject)?.optJSONObject("user_profile") ?: return eq

        val efeito = perfil.optJSONObject("profile_effect")
        if (efeito != null) eq.efeito = texto(efeito, "sku_id")

        val lista = perfil.optJSONArray("collectibles")
        if (lista != null) {
            for (i in 0 until lista.length()) {
                val c = lista.optJSONObject(i) ?: continue
                val sku = texto(c, "sku_id") ?: continue
                val tipo = c.optInt("type", -1)
                if (tipo == 1) eq.efeito = sku
                if (tipo == 3) eq.moldura = sku
                if (tipo == 2) eq.placa = sku
            }
        }
        eq.lido = true
    } catch (_: Throwable) {
    }
    return eq
}

private fun corpoPerfil(efeito: String?, moldura: String?): String {
    val ids = JSONArray()
    if (moldura != null) ids.put(moldura)
    if (efeito != null) ids.put(efeito)
    return JSONObject().put("collectibles_sku_ids", ids).toString()
}

private fun pedir(url: String, corpo: String, chave: String?, rqtoken: String?) {
    val req = Http.Request.newDiscordRNRequest(url, "PATCH")
        .setHeader("Content-Type", "application/json")
    if (chave != null) req.setHeader("X-Captcha-Key", chave)
    if (rqtoken != null) req.setHeader("X-Captcha-Rqtoken", rqtoken)
    req.executeWithBody(corpo).assertOk()
}

private fun enviar(ctx: Context, url: String, corpo: String, sucesso: String, aoSucesso: () -> Unit) {
    Utils.threadPool.execute {
        try {
            pedir(url, corpo, null, null)
            Utils.showToast(sucesso)
            Utils.mainThread.post { aoSucesso() }
        } catch (e: Throwable) {
            val captcha = lerCaptcha(e.message)
            if (captcha != null) {
                Utils.mainThread.post { mostrarCaptcha(ctx, captcha, url, corpo, sucesso, aoSucesso) }
            } else {
                Utils.showToast(tr("Falhou: ${e.message?.take(200)}", "Failed: ${e.message?.take(200)}"))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Decoração e placa: o Discord recusa (400) o corpo simples, então tenta variantes em ordem
// e só considera sucesso se, ao reler o perfil, o item realmente mudou.
// ---------------------------------------------------------------------------

private fun meAtual(): JSONObject =
    JSONObject(Http.Request.newDiscordRNRequest(API, "GET").execute().text())

private fun decoracaoAtual(): String? =
    meAtual().optJSONObject("avatar_decoration_data")?.let { texto(it, "sku_id") }

private fun placaAtual(): String? =
    meAtual().optJSONObject("collectibles")?.optJSONObject("nameplate")?.let { texto(it, "sku_id") }

// cada tentativa = (url, corpo)
private fun corposDecoracao(sku: String?, asset: String?): List<Pair<String, String>> {
    val nulo = JSONObject.NULL
    val l = mutableListOf<Pair<String, String>>()
    if (sku == null) {
        l.add(API to JSONObject().put("avatar_decoration_id", nulo).put("avatar_decoration_sku_id", nulo).toString())
        l.add(API to JSONObject().put("avatar_decoration_sku_id", nulo).toString())
        return l
    }
    // o app oficial manda o id do asset junto com o sku
    if (asset != null) {
        l.add(API to JSONObject().put("avatar_decoration_id", asset).put("avatar_decoration_sku_id", sku).toString())
    }
    l.add(API to JSONObject().put("avatar_decoration_sku_id", sku).toString())
    return l
}

private fun corposPlaca(sku: String?, eq: Equipados): List<Pair<String, String>> {
    val nulo = JSONObject.NULL
    val v: Any = sku ?: nulo
    val l = mutableListOf<Pair<String, String>>()
    l.add(API to JSONObject().put("nameplate_sku_id", v).toString())
    val item: Any = if (sku != null) JSONObject().put("sku_id", sku) else nulo
    l.add(API to JSONObject().put("collectibles", JSONObject().put("nameplate", item)).toString())
    l.add(API to JSONObject().put("nameplate", item).toString())
    // conjunto inteiro de coleciveis do perfil (só se deu para ler o que está equipado,
    // para não remover efeito/moldura sem querer)
    if (eq.lido) {
        val ids = JSONArray()
        eq.moldura?.let { ids.put(it) }
        eq.efeito?.let { ids.put(it) }
        if (sku != null) ids.put(sku)
        l.add("$API/profile" to JSONObject().put("collectibles_sku_ids", ids).toString())
    }
    return l
}

private fun enviarVarios(
    ctx: Context,
    tentativas: List<Pair<String, String>>,
    atual: () -> String?,
    esperado: String?,
    sucesso: String,
    aoSucesso: () -> Unit
) {
    Utils.threadPool.execute {
        val erros = StringBuilder()
        for ((i, t) in tentativas.withIndex()) {
            val url = t.first
            val corpo = t.second
            try {
                pedir(url, corpo, null, null)
                val confere = try {
                    atual() == esperado
                } catch (e: Throwable) {
                    true // não deu para conferir; confia na resposta do servidor
                }
                if (confere) {
                    Log.d(TAG, "aceito (tentativa ${i + 1}): $url $corpo")
                    Utils.showToast(sucesso)
                    Utils.mainThread.post { aoSucesso() }
                    return@execute
                }
                Log.e(TAG, "200 mas não mudou: $url $corpo")
                erros.append("• ").append(url).append("\n").append(corpo)
                    .append(tr("\n→ aceito, mas o item não mudou\n\n", "\n→ accepted, but the item did not change\n\n"))
            } catch (e: Throwable) {
                val captcha = lerCaptcha(e.message)
                if (captcha != null) {
                    Utils.mainThread.post { mostrarCaptcha(ctx, captcha, url, corpo, sucesso, aoSucesso) }
                    return@execute
                }
                Log.e(TAG, "recusado: $url $corpo -> ${e.message}")
                // limite de trocas: o formato está certo; insistir só piora, então para aqui
                if (e.message?.contains("RATE_LIMIT") == true) {
                    Utils.showToast(tr("Você trocou rápido demais. Espere um pouco e tente de novo.", "You're changing too fast. Wait a moment and try again."))
                    return@execute
                }
                erros.append("• ").append(url).append("\n").append(corpo)
                    .append("\n→ ").append((e.message ?: "?").take(700)).append("\n\n")
            }
        }
        Utils.mainThread.post {
            AlertDialog.Builder(ctx)
                .setTitle(tr("Não consegui aplicar", "Couldn't apply"))
                .setMessage(erros.toString().take(3500))
                .setPositiveButton("OK", null)
                .show()
        }
    }
}

private fun lerCaptcha(msg: String?): Captcha? {
    if (msg == null) return null
    val i = msg.indexOf('{')
    if (i < 0) return null
    return try {
        val o = JSONObject(msg.substring(i))
        val key = texto(o, "captcha_sitekey")
        if (key == null) null else Captcha(key, texto(o, "captcha_rqdata"), texto(o, "captcha_rqtoken"))
    } catch (_: Throwable) {
        null
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun mostrarCaptcha(
    ctx: Context,
    c: Captcha,
    url: String,
    corpo: String,
    sucesso: String,
    aoSucesso: () -> Unit
) {
    val web = WebView(ctx)
    web.settings.javaScriptEnabled = true
    web.settings.domStorageEnabled = true

    var dialogo: AlertDialog? = null
    web.addJavascriptInterface(Ponte { token ->
        Utils.mainThread.post { dialogo?.dismiss() }
        Utils.threadPool.execute {
            try {
                pedir(url, corpo, token, c.rqtoken)
                Utils.showToast(sucesso)
                Utils.mainThread.post { aoSucesso() }
            } catch (e: Throwable) {
                Utils.showToast(tr("Falhou: ${e.message?.take(200)}", "Failed: ${e.message?.take(200)}"))
            }
        }
    }, "Ponte")

    val dados = if (c.rqdata != null) {
        "try { hcaptcha.setData(id, {rqdata: ${JSONObject.quote(c.rqdata)}}); } catch (e) {}"
    } else {
        ""
    }
    val html = """
        <!DOCTYPE html><html><head>
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <script src="https://js.hcaptcha.com/1/api.js?render=explicit&onload=iniciar" async defer></script>
        <script>
        function iniciar() {
          var id = hcaptcha.render('caixa', {
            sitekey: ${JSONObject.quote(c.sitekey)},
            callback: function (t) { Ponte.token(t); }
          });
          $dados
        }
        </script></head>
        <body style="margin:0;padding-top:16px;display:flex;justify-content:center">
        <div id="caixa"></div></body></html>
    """.trimIndent()
    web.loadDataWithBaseURL("https://discord.com", html, "text/html", "utf-8", null)

    val caixa = LinearLayout(ctx)
    caixa.addView(
        web,
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, ALTURA_CAPTCHA_DP))
    )
    dialogo = AlertDialog.Builder(ctx)
        .setTitle(tr("Resolva o captcha", "Solve the captcha"))
        .setView(caixa)
        .setNegativeButton(tr("Cancelar", "Cancel"), null)
        .show()
}

private fun coletar(v: Any?, out: MutableList<Item>) {
    if (v is JSONArray) {
        for (i in 0 until v.length()) coletar(v.opt(i), out)
    } else if (v is JSONObject) {
        val itens = v.optJSONArray("items")
        if (itens != null) {
            val nome = texto(v, "name")
            for (i in 0 until itens.length()) {
                val d = itens.optJSONObject(i) ?: continue
                val sku = texto(d, "sku_id") ?: continue
                val label = texto(d, "label")
                val titulo = if (nome != null && label != null && itens.length() > 1) {
                    "$nome - $label"
                } else {
                    nome ?: label ?: sku
                }
                val camadas = mutableListOf<Camada>()
                val ls = d.optJSONArray("layers")
                if (ls != null) {
                    for (j in 0 until ls.length()) {
                        val l = ls.optJSONObject(j) ?: continue
                        val lid = texto(l, "id") ?: continue
                        camadas.add(Camada(lid, texto(l, "order") ?: "front", texto(l, "anchor") ?: "top"))
                    }
                }
                val medidas = intArrayOf(
                    lerMedida(d, "_width", 1200),
                    lerMedida(d, "_top", 304),
                    lerMedida(d, "_bottom", 212),
                    lerMedida(d, "_horizontal", 56)
                )
                if (out.none { it.sku == sku }) {
                    out.add(
                        Item(sku, titulo, d.optInt("type", -1), texto(d, "asset"), ehNitro(titulo), camadas, medidas)
                    )
                }
            }
        }
        val chaves = v.keys()
        while (chaves.hasNext()) {
            val k = chaves.next()
            if (k != "items") coletar(v.opt(k), out)
        }
    }
}

// ---------------------------------------------------------------------------
// Atalho no perfil: botão logo abaixo de "Editar perfil", na folha do seu próprio perfil
// ---------------------------------------------------------------------------

private const val TAG_ATALHO = "atalho_decoracoes"

/**
 * Coloca um botão no seu próprio perfil (a folha que abre ao tocar na sua foto). Ao tocar, abre
 * a tela [pagina] do plugin. Usa WidgetUserSheet.configureUI, o mesmo método do Discord que o
 * plugin Fixes usa para criar abas.
 */
fun instalarAtalhoNoPerfil(
    aplicar: (java.lang.reflect.Method, Hook) -> Unit,
    pagina: Class<out AppComponent>
) {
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
                if (existente != null) {
                    // painel aberto: se o Discord atualizou a tela, mantém o perfil escondido
                    escondidosPorFolha[conteudo]?.forEach { it.visibility = View.GONE }
                    return@Hook
                }

                val contexto = conteudo.context
                val lado = (16 * contexto.resources.displayMetrics.density).toInt()
                val vertical = (8 * contexto.resources.displayMetrics.density).toInt()

                val botao = com.aliucord.views.Button(contexto)
                botao.text = tr("Decorações e efeitos", "Decorations and effects")
                botao.tag = TAG_ATALHO
                botao.setOnClickListener {
                    try {
                        alternarPainel(conteudo, botao)
                    } catch (e: Throwable) {
                        Log.e("AtalhoPerfil", "Não consegui abrir o painel", e)
                        Utils.showToast(tr("Não consegui abrir: ${e.message}", "Couldn't open: ${e.message}"))
                    }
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

// Desce pelos "invólucros" de contexto até achar a Activity (o contexto de um diálogo é um invólucro)
private fun acharActivity(c: Context): Context {
    var x: Context? = c
    while (x is android.content.ContextWrapper) {
        if (x is android.app.Activity) return x
        x = x.baseContext
    }
    return c
}

private const val TAG_PAINEL = "painel_decoracoes"

// Views do perfil que foram escondidas enquanto o painel está aberto (por folha de perfil)
private val escondidosPorFolha = java.util.WeakHashMap<LinearLayout, MutableList<View>>()

private fun filhoComTag(pai: LinearLayout, tag: String): View? {
    for (i in 0 until pai.childCount) {
        val f = pai.getChildAt(i)
        if (f.tag == tag) return f
    }
    return null
}

// Como as abas do plugin Fixes: esconde o que está abaixo do botão e mostra o painel no lugar.
// Tocar de novo remove o painel e traz o perfil de volta.
private fun alternarPainel(conteudo: LinearLayout, botao: View) {
    val aberto = filhoComTag(conteudo, TAG_PAINEL)
    if (aberto != null) {
        conteudo.removeView(aberto)
        escondidosPorFolha.remove(conteudo)?.forEach { it.visibility = View.VISIBLE }
        (botao as? TextView)?.text = tr("Decorações e efeitos", "Decorations and effects")
        return
    }

    val posicao = conteudo.indexOfChild(botao)
    val escondidos = mutableListOf<View>()
    for (i in posicao + 1 until conteudo.childCount) {
        val v = conteudo.getChildAt(i)
        if (v.visibility == View.VISIBLE) {
            escondidos.add(v)
            v.visibility = View.GONE
        }
    }
    escondidosPorFolha[conteudo] = escondidos

    val ctx = acharActivity(conteudo.context)
    val painel = LinearLayout(ctx)
    painel.orientation = LinearLayout.VERTICAL
    painel.tag = TAG_PAINEL
    painel.setPadding(0, 0, 0, dp(ctx, 16))
    conteudo.addView(
        painel,
        posicao + 1,
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
    )
    (botao as? TextView)?.text = tr("Voltar ao perfil", "Back to profile")
    carregarMenu(ctx, painel, true)
}
