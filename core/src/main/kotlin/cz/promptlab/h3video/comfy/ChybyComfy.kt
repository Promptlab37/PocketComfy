package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.t
import org.json.JSONObject
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

object ChybyComfy {

    enum class Druh { PAMET, CHYBI_MODEL, NEPLATNY_GRAF, CHYBI_UZEL, SIT, JINA }

    private val PAMET = listOf("out of memory", "outofmemory", "exceed allowed memory", "allocation on device", "cudamalloc failed",
        "not enough memory", "mkl_malloc")
    private val CHYBI_MODEL = listOf("value not in list", "not in list:", "no such file", "file not found", "filenotfounderror",
        "model not found", "could not find model", "safetensors_rust.safetensorerror")
    private val CHYBI_UZEL = listOf("missing_node_type", "unknown node", "node type not found", "cannot find node class")
    private val NEPLATNY_GRAF = listOf("prompt_outputs_failed_validation", "required input is missing", "failed validation",
        "value smaller than min", "value bigger than max", "return type mismatch", "exception when validating", "invalid prompt",
        "prompt has no outputs", "invalid_prompt")
    private val SIT = listOf("connection refused", "failed to connect", "connection reset", "broken pipe", "timed out", "timeout",
        "unexpected end of stream", "network is unreachable", "no route to host", "unable to resolve host", "http 502", "http 503",
        "http 504", "bad gateway", "service unavailable", "server se mezitím restartoval", "se ztratila")

    fun druh(text: String): Druh {
        val m = text.lowercase()
        return when {
            PAMET.any { it in m } -> Druh.PAMET
            CHYBI_UZEL.any { it in m } || ("does not exist" in m && "node" in m) -> Druh.CHYBI_UZEL
            CHYBI_MODEL.any { it in m } -> Druh.CHYBI_MODEL
            NEPLATNY_GRAF.any { it in m } -> Druh.NEPLATNY_GRAF
            SIT.any { it in m } -> Druh.SIT
            else -> Druh.JINA
        }
    }

    fun nedoslo(e: Throwable): Boolean = when (e) {
        is ConnectException, is UnknownHostException, is NoRouteToHostException -> true

        is SocketTimeoutException -> e.message.orEmpty().lowercase().contains("connect")
        else -> false
    }

    fun opakovatelna(druh: Druh): Boolean = druh == Druh.SIT

    fun rada(druh: Druh): String? = when (druh) {
        Druh.PAMET -> t("Grafické kartě došla paměť.") + " " +
            t("Zavři ostatní aplikace, které používají grafiku (hry, prohlížeč s videem) a zkus to znovu.") + " " +
            t("Pomůže i menší rozlišení nebo kratší délka.")
        Druh.CHYBI_MODEL -> t("Na počítači chybí model nebo soubor, který karta potřebuje. Stáhni ho na obrazovce Modely, nebo v kartě vyber jiný. Opakování nepomůže.")
        Druh.NEPLATNY_GRAF -> t("Počítač zadání nepřijal: některá hodnota v kartě chybí nebo je mimo povolený rozsah. Zkontroluj nastavení karty. Opakování nepomůže.")
        Druh.CHYBI_UZEL -> t("Na počítači chybí doplněk ComfyUI (uzel), který karta potřebuje. Doinstaluj ho a restartuj ComfyUI. Opakování nepomůže.")
        Druh.SIT -> t("Spojení s počítačem se přerušilo nebo počítač chvíli neodpovídal. Zkontroluj, že běží, a zkus to znovu.")
        Druh.JINA -> null
    }

    fun radaK(text: String): String? = rada(druh(text))

    fun zeStavu(status: JSONObject?): String? {
        val messages = status?.optJSONArray("messages") ?: return null
        for (i in 0 until messages.length()) {
            val m = messages.optJSONArray(i) ?: continue
            if (m.optString(0) == "execution_error") return zUdalosti(m.optJSONObject(1) ?: continue)
        }
        return null
    }

    fun zUdalosti(d: JSONObject): String {

        val typ = d.optString("exception_type").substringAfterLast('.')
        val zprava = d.optString("exception_message")
        val text = if (typ.isNotBlank() && !zprava.contains(typ)) "$typ: $zprava" else zprava
        return t("Chyba v uzlu %s:").format(d.optString("node_type")) + "\n" + text
    }
}
