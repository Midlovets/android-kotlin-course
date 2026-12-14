package ua.kpi.pw06.release

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.pm.PackageInfoCompat
import ua.kpi.pw06.task21.Task21Activity
import ua.kpi.pw06.task22.Task22Activity
import ua.kpi.pw06.task23.Task23Activity
import ua.kpi.pw06.task24.Task24Activity
import ua.kpi.pw06.task26.Task26Activity
import java.security.MessageDigest

/** Launcher screen of the released application: one entry per implemented module. */
class HubActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val info = BuildInfo.read(this)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    HubScreen(info) { startActivity(Intent(this, it)) }
                }
            }
        }
    }
}

private class Entry(val title: String, val description: String, val target: Class<out Activity>)

private val entries = listOf(
    Entry("21. Дашборд показників", "Анімовані індикатори, акселерометр і гіроскоп", Task21Activity::class.java),
    Entry("22. Аналітика CSV / JSON", "Періоди, фільтри, сортування, діаграма", Task22Activity::class.java),
    Entry("23. Фото та документи", "Галерея об’єкта, перейменування, перегляд PDF", Task23Activity::class.java),
    Entry("24. PDF-звіти", "Розділи, діаграми, таблиця, висновки", Task24Activity::class.java),
    Entry("26. Моніторинг ресурсів", "CPU, пам’ять, батарея, мережа, сховище", Task26Activity::class.java)
)

/** Facts about the installed package; they prove which build is running. */
class BuildInfo(
    val applicationId: String,
    val versionName: String,
    val versionCode: Long,
    val debuggable: Boolean,
    val certSha256: String,
    val device: String
) {
    companion object {
        @Suppress("DEPRECATION")
        fun read(context: Context): BuildInfo {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
            else PackageManager.GET_SIGNATURES
            val pi = pm.getPackageInfo(context.packageName, flags)
            val signature = if (Build.VERSION.SDK_INT >= 28) {
                pi.signingInfo?.apkContentsSigners?.firstOrNull()
            } else {
                pi.signatures?.firstOrNull()
            }
            val sha = signature?.let {
                MessageDigest.getInstance("SHA-256").digest(it.toByteArray())
                    .joinToString(":") { b -> "%02X".format(b) }
            } ?: "немає підпису"
            return BuildInfo(
                applicationId = context.packageName,
                versionName = pi.versionName ?: "?",
                versionCode = PackageInfoCompat.getLongVersionCode(pi),
                debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
                certSha256 = sha,
                device = "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
            )
        }
    }
}

@Composable
private fun HubScreen(info: BuildInfo, open: (Class<out Activity>) -> Unit) {
    LazyColumn(
        modifier = Modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Енергоаудит будівель", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Практична робота №6 · варіант 14", fontSize = 13.sp)
        }
        items(entries) { e ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { open(e.target) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(e.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(e.description, fontSize = 13.sp)
                }
            }
        }
        item { BuildCard(info) }
    }
}

@Composable
private fun BuildCard(info: BuildInfo) {
    val typeColor = if (info.debuggable) Color(0xFFB26A00) else Color(0xFF1E8E4E)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Про збірку", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(
                "Тип: " + if (info.debuggable) "DEBUG" else "RELEASE",
                color = typeColor, fontWeight = FontWeight.Bold, fontSize = 14.sp
            )
            Text("Пакет: ${info.applicationId}", fontSize = 12.sp)
            Text("Версія: ${info.versionName} (код ${info.versionCode})", fontSize = 12.sp)
            Text("Пристрій: ${info.device}", fontSize = 12.sp)
            Text("SHA-256 сертифіката підпису:", fontSize = 12.sp)
            Text(info.certSha256, fontSize = 10.sp)
        }
    }
}
