package com.alrafidain.tik

import android.content.Context
import okhttp3.Interceptor
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONObject

/**
 * Local-only diagnostics. Request headers, tokens, payloads and response bodies are never stored.
 */
object DiagnosticLog {
    private const val FILE_NAME = "diagnostics.log"
    private const val MAX_BYTES = 256 * 1024
    private const val KEEP_BYTES = 128 * 1024

    private fun file(context: Context) = File(context.filesDir, FILE_NAME)

    @Synchronized
    fun record(context: Context, area: String, detail: String, error: Throwable? = null) {
        runCatching {
            val target = file(context)
            if (target.exists() && target.length() > MAX_BYTES) {
                val tail = target.readText().takeLast(KEEP_BYTES)
                target.writeText(tail)
            }
            val safeDetail = redact(detail).take(1200)
            val errorLine = error?.let {
                "\nالاستثناء: ${it.javaClass.simpleName}: ${redact(it.message.orEmpty()).take(800)}"
            }.orEmpty()
            target.appendText(
                "[${now()}] [${area.take(80)}] $safeDetail$errorLine\n\n"
            )
        }
    }

    fun read(context: Context): String =
        runCatching { file(context).takeIf { it.exists() }?.readText().orEmpty() }
            .getOrDefault("لا توجد أخطاء مسجلة حالياً.")

    @Synchronized
    fun clear(context: Context) {
        runCatching { file(context).delete() }
    }

    private fun redact(value: String): String = value
        .replace(Regex("(?i)(authorization\\s*[:=]\\s*bearer\\s+)[^\\s,;]+"), "$1[محجوب]")
        .replace(Regex("(?i)(access[_-]?token|refresh[_-]?token|api[_-]?key|secret)(\\s*[:=]\\s*)[^\\s,;]+"), "$1$2[محجوب]")

    private fun now() = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
}

/** Records only failed HTTP status codes and network exceptions; never records headers or bodies. */
class BackendDiagnosticInterceptor(private val context: Context) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val started = System.nanoTime()
        val path = request.url.encodedPath
            .split("/")
            .filter { it.isNotBlank() }
            .takeLast(3)
            .joinToString("/")
            .ifBlank { "backend" }

        return try {
            val response = chain.proceed(request)
            if (!response.isSuccessful) {
                val elapsedMs = (System.nanoTime() - started) / 1_000_000
                val requestId = runCatching {
                    JSONObject(response.peekBody(4096).string()).optString("requestId")
                }.getOrDefault("")
                val trace = if (requestId.isBlank()) "" else "، معرف الخادم $requestId"
                DiagnosticLog.record(
                    context,
                    "HTTP ${request.method} $path",
                    "فشل اتصال الخادم. HTTP ${response.code}، المدة ${elapsedMs}ms$trace"
                )
            }
            response
        } catch (error: IOException) {
            val elapsedMs = (System.nanoTime() - started) / 1_000_000
            DiagnosticLog.record(
                context,
                "NETWORK ${request.method} $path",
                "تعذر الوصول إلى الخادم، المدة ${elapsedMs}ms",
                error
            )
            throw error
        }
    }
}
