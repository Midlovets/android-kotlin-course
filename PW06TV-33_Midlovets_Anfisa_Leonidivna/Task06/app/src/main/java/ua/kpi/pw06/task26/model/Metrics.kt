package ua.kpi.pw06.task26.model

import java.util.Locale

const val MAX_POINTS = 60
const val NETWORK_FULL_SCALE_KBPS = 2048f

enum class Kind(val title: String, val unit: String) {
    CPU("Процесор", "%"),
    RAM("Пам’ять", "%"),
    BATTERY("Батарея", "%"),
    NETWORK("Мережа", "кБ/с"),
    STORAGE("Сховище", "%")
}

enum class Level { OK, WARN, CRIT }

fun Level.label(): String = when (this) {
    Level.OK -> "норма"
    Level.WARN -> "увага"
    Level.CRIT -> "критично"
}

/** One measurement of all resources taken at [timeMs]. */
data class Snapshot(
    val timeMs: Long,
    val cpu: Float,
    val ramUsedMb: Float,
    val ramTotalMb: Float,
    val heapMb: Float,
    val batteryPct: Float,
    val charging: Boolean,
    val batteryTempC: Float,
    val rxKbps: Float,
    val txKbps: Float,
    val storageUsedMb: Float,
    val storageTotalMb: Float,
    val appDataMb: Float
) {
    val ramPct: Float get() = percent(ramUsedMb, ramTotalMb)
    val storagePct: Float get() = percent(storageUsedMb, storageTotalMb)
    val storageFreeMb: Float get() = (storageTotalMb - storageUsedMb).coerceAtLeast(0f)
    val netKbps: Float get() = rxKbps + txKbps
}

private fun percent(part: Float, whole: Float): Float =
    if (whole <= 0f) 0f else (part / whole * 100f).coerceIn(0f, 100f)

/** Value shown on charts: percent for most resources, kB/s for the network. */
fun Snapshot.valueOf(kind: Kind): Float = when (kind) {
    Kind.CPU -> cpu
    Kind.RAM -> ramPct
    Kind.BATTERY -> batteryPct
    Kind.NETWORK -> netKbps
    Kind.STORAGE -> storagePct
}

/** Gauge fill from 0 to 1. */
fun Snapshot.fractionOf(kind: Kind): Float = when (kind) {
    Kind.NETWORK -> (netKbps / NETWORK_FULL_SCALE_KBPS).coerceIn(0f, 1f)
    else -> (valueOf(kind) / 100f).coerceIn(0f, 1f)
}

fun Snapshot.levelOf(kind: Kind): Level = when (kind) {
    Kind.CPU -> when {
        cpu > 85f -> Level.CRIT
        cpu > 60f -> Level.WARN
        else -> Level.OK
    }
    Kind.RAM -> when {
        ramPct > 90f -> Level.CRIT
        ramPct > 75f -> Level.WARN
        else -> Level.OK
    }
    Kind.BATTERY -> when {
        charging -> Level.OK
        batteryPct < 15f -> Level.CRIT
        batteryPct < 30f -> Level.WARN
        else -> Level.OK
    }
    Kind.NETWORK -> when {
        netKbps > 4096f -> Level.CRIT
        netKbps > 1024f -> Level.WARN
        else -> Level.OK
    }
    Kind.STORAGE -> when {
        storageFreeMb < 500f || storagePct > 95f -> Level.CRIT
        storagePct > 85f -> Level.WARN
        else -> Level.OK
    }
}

class Readiness(val level: Level, val reasons: List<String>)

/** Can the device be used for a field energy audit (photos, documents, PDF reports)? */
fun fieldReadiness(s: Snapshot): Readiness {
    val reasons = ArrayList<Pair<Level, String>>()
    if (!s.charging && s.batteryPct < 15f) reasons += Level.CRIT to "заряд батареї менше 15 % – підключіть живлення"
    else if (!s.charging && s.batteryPct < 30f) reasons += Level.WARN to "заряд батареї менше 30 %"
    if (s.storageFreeMb < 500f) reasons += Level.CRIT to "вільно менше 500 МБ – не вистачить місця для фото та PDF-звітів"
    else if (s.storageFreeMb < 2048f) reasons += Level.WARN to "вільно менше 2 ГБ для фото та документів"
    if (s.levelOf(Kind.RAM) == Level.CRIT) reasons += Level.CRIT to "оперативна пам’ять майже вичерпана"
    else if (s.levelOf(Kind.RAM) == Level.WARN) reasons += Level.WARN to "оперативна пам’ять заповнена понад 75 %"
    if (s.levelOf(Kind.CPU) != Level.OK) reasons += Level.WARN to "процесор сильно завантажений"
    if (s.batteryTempC > 40f) reasons += Level.WARN to "пристрій нагрітий понад 40 °C"
    val level = reasons.maxOfOrNull { it.first } ?: Level.OK
    return Readiness(level, reasons.map { it.second })
}

class Stats(val min: Float, val avg: Float, val max: Float)

fun statsOf(values: List<Float>): Stats? =
    if (values.isEmpty()) null else Stats(values.min(), values.average().toFloat(), values.max())

fun advice(kind: Kind, level: Level): String = when (kind) {
    Kind.CPU -> when (level) {
        Level.OK -> "Навантаження процесора низьке, обчислення не уповільнюють застосунок."
        Level.WARN -> "Процесор помітно завантажений: закрийте фонові застосунки або збільште інтервал оновлення."
        Level.CRIT -> "Процесор перевантажений: інтерфейс може гальмувати, зупиніть ресурсомісткі операції."
    }
    Kind.RAM -> when (level) {
        Level.OK -> "Пам’яті достатньо для роботи з фото та великими звітами."
        Level.WARN -> "Пам’ять заповнюється: закрийте зайві застосунки перед формуванням PDF."
        Level.CRIT -> "Пам’яті майже немає: система може завершувати застосунки, збережіть дані аудиту."
    }
    Kind.BATTERY -> when (level) {
        Level.OK -> "Заряду достатньо для польового обстеження."
        Level.WARN -> "Заряд знижується: заплануйте підзарядку."
        Level.CRIT -> "Критично низький заряд: підключіть живлення, щоб не втратити дані аудиту."
    }
    Kind.NETWORK -> when (level) {
        Level.OK -> "Мережева активність невелика."
        Level.WARN -> "Помітний трафік: відкладіть синхронізацію великих файлів."
        Level.CRIT -> "Дуже високий трафік: перевірте, чи не завантажуються зайві дані."
    }
    Kind.STORAGE -> when (level) {
        Level.OK -> "Достатньо місця для фото, документів і PDF-звітів."
        Level.WARN -> "Місця стає мало: видаліть непотрібні фото та старі звіти."
        Level.CRIT -> "Майже немає вільного місця: фото й PDF-звіти не вдасться зберегти."
    }
}

fun formatMb(mb: Float): String =
    if (mb >= 1024f) String.format(Locale.getDefault(), "%.1f ГБ", mb / 1024f)
    else String.format(Locale.getDefault(), "%.0f МБ", mb)

fun formatValue(kind: Kind, v: Float): String =
    if (kind == Kind.NETWORK) String.format(Locale.getDefault(), "%.0f кБ/с", v)
    else String.format(Locale.getDefault(), "%.0f %%", v)
