package com.alrafidain.tik

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val CRASH_FILE = "last_crash.txt"
private const val CAMERA_STAGE_FILE = "camera_stage.txt"

private fun diagnosticCode(prefix: String = "AR"): String {
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    val suffix = (System.nanoTime() % 100000).toString().padStart(5, '0')
    return "$prefix-$stamp-$suffix"
}

object CameraCrashDiagnostics {
    private fun file(context: Context, name: String) = File(context.filesDir, name)

    @Synchronized
    fun begin(context: Context, stage: String) {
        file(context, CAMERA_STAGE_FILE).writeText(
            "بدأت محاولة تشغيل الكاميرا: $stage\nالوقت: ${now()}\n"
        )
    }

    @Synchronized
    fun complete(context: Context, stage: String) {
        file(context, CAMERA_STAGE_FILE).delete()
    }

    @Synchronized
    fun recordFailure(context: Context, stage: String, error: Throwable) {
        val writer = StringWriter()
        error.printStackTrace(PrintWriter(writer))
        file(context, CRASH_FILE).writeText(
            "كود الخطأ: ${diagnosticCode()}\nنوع الخطأ: ${error.javaClass.name}\nالمرحلة: $stage\nالوقت: ${now()}\nالرسالة: ${error.message ?: "بدون رسالة"}\n\n$writer"
        )
        file(context, CAMERA_STAGE_FILE).delete()
        DiagnosticLog.record(context, "CAMERA:$stage", "فشل تشغيل الكاميرا", error)
    }

    fun pendingReport(context: Context): String? {
        val stage = file(context, CAMERA_STAGE_FILE)
        return if (stage.exists()) {
            "لم تكتمل محاولة تشغيل الكاميرا. هذا قد يعني أن التطبيق توقف أثناء تهيئة الكاميرا.\n\n" +
                stage.readText() +
                "\nلم يتم التقاط سجل النظام الأصلي؛ هذه علامة تحدد آخر مرحلة بدأت قبل توقف التطبيق."
        } else null
    }

    fun clear(context: Context) {
        file(context, CRASH_FILE).delete()
        file(context, CAMERA_STAGE_FILE).delete()
    }

    private fun now() = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
}

class AlrafidainApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val writer = StringWriter()
                error.printStackTrace(PrintWriter(writer))
                File(filesDir, CRASH_FILE).writeText(
                    "كود الخطأ: ${diagnosticCode()}\nنوع الخطأ: ${error.javaClass.name}\nالرسالة: ${error.message ?: "بدون رسالة"}\nThread: ${thread.name}\nApp: $packageName\nTime: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}\n\n${writer}"
                )
                DiagnosticLog.record(applicationContext, "FATAL:${thread.name}", "توقف التطبيق بشكل غير متوقع", error)
            }
            previous?.uncaughtException(thread, error)
        }
    }
}

@Composable
fun CrashReportScreen(report: String, onClear: () -> Unit = {}) {
    val context = LocalContext.current
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("تشخيص توقف التطبيق", style = MaterialTheme.typography.headlineSmall)
                Text("انسخ التقرير وأرسله هنا. إذا كان التقرير يذكر محاولة تشغيل الكاميرا، سنستخدمه لتحديد موضع الخلل. لا ترسل أي كلمات مرور أو رموز سرية.")
                Button(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Alrafidain diagnostic report", report))
                        Toast.makeText(context, "تم نسخ سجل التشخيص، أرسله في المحادثة", Toast.LENGTH_LONG).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("نسخ سجل التشخيص") }
                Button(onClick = onClear, modifier = Modifier.fillMaxWidth()) {
                    Text("إغلاق التقرير وفتح التطبيق")
                }
                Text(report, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}


@Composable
fun DiagnosticLogDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var report by remember { mutableStateOf(DiagnosticLog.read(context)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("سجل أخطاء التطبيق والسيرفر") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    "هذا السجل يحفظ حالات فشل الاتصال ورموز HTTP وأخطاء الشبكة فقط. لا يحفظ كلمات المرور أو رموز الدخول أو محتوى الطلبات.\n\n$report",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Alrafidain diagnostics", report))
                Toast.makeText(context, "تم نسخ السجل", Toast.LENGTH_LONG).show()
            }) { Text("نسخ السجل") }
        },
        dismissButton = {
            androidx.compose.foundation.layout.Row {
                TextButton(onClick = {
                    DiagnosticLog.clear(context)
                    report = DiagnosticLog.read(context)
                }) { Text("مسح السجل") }
                TextButton(onClick = onDismiss) { Text("إغلاق") }
            }
        }
    )
}
