package ru.csho.diary.ui.screens

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.csho.diary.R
import ru.csho.diary.core.FormatTools
import ru.csho.diary.domain.model.PeriodKind
import ru.csho.diary.domain.model.shortTitle
import ru.csho.diary.ui.GradesUiState
import ru.csho.diary.ui.GradesViewModel
import ru.csho.diary.ui.components.PillButton
import ru.csho.diary.ui.theme.Spacing
import ru.csho.diary.ui.theme.pill
import ru.csho.diary.ui.weightedAverageOf
import java.io.File

private const val APP_LINK = "https://chso.kirillnk.cc.cd"

/**
 * Табель успеваемости: картинка в стиле приложения со всеми оценками,
 * средним баллом по предметам и по четвертям. Ниже — реклама приложения
 * с QR-кодом на chso.kirillnk.cc.cd.
 */
@Composable
fun ReportCardScreen(
    vm: GradesViewModel,
    studentName: String,
    studentClass: String,
    school: String,
    navigateBack: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()
    var message by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { vm.ensureLoaded() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding(),
    ) {
        ScreenTopBar("Табель", navigateBack)
        Text(
            "Картинка в стиле приложения: оценки, средний балл и четверти.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.screen),
        )
        Spacer(Modifier.height(Spacing.m))

        // Именно этот блок превращается в PNG: всё, что внутри, попадает
        // в картинку, включая рекламу с QR-кодом.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen)
                .drawWithContent {
                    graphicsLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(graphicsLayer)
                },
        ) {
            ReportCard(
                state = state,
                studentName = studentName,
                studentClass = studentClass,
                school = school,
            )
        }

        Spacer(Modifier.height(Spacing.l))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            PillButton(
                onClick = {
                    scope.launch {
                        val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                        val uri = saveReport(context, bitmap)
                        message = if (uri != null) "Картинка сохранена в «Галерею»" else "Не получилось сохранить"
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Spacing.s))
                Text("Скачать", maxLines = 1)
            }
            PillButton(
                onClick = {
                    scope.launch {
                        val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                        val uri = saveReport(context, bitmap)
                        if (uri == null) {
                            message = "Не получилось сохранить"
                        } else {
                            shareReport(context, uri)
                            message = "Открываю «Поделиться»"
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.IosShare, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Spacing.s))
                Text("Поделиться", maxLines = 1)
            }
        }
        if (message.isNotBlank()) {
            Text(
                message,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.s),
            )
        }
        Spacer(Modifier.height(Spacing.xxl))
    }
}

/** Заголовок таблицы: оценки по четвертям и итог за год. */
private data class ReportColumn(val label: String, val periodGuid: String, val periodName: String)

@Composable
private fun ReportCard(
    state: GradesUiState,
    studentName: String,
    studentClass: String,
    school: String,
) {
    val scheme = MaterialTheme.colorScheme
    val quarters = state.groups.firstOrNull { it.kind == PeriodKind.QUARTER }?.periods.orEmpty()
        .ifEmpty { state.groups.firstOrNull { it.kind == PeriodKind.SEMESTER }?.periods.orEmpty() }
    val columns = quarters.mapIndexed { index, period ->
        ReportColumn(
            label = roman(index + 1),
            periodGuid = period.periodGuid,
            periodName = period.name,
        )
    }
    val rows = remember(state.summaries, state.totals, state.all, columns) {
        state.summaries.map { summary ->
            val totals = state.totals.filter {
                it.subjectName.trim().lowercase() == summary.subject.name.trim().lowercase()
            }
            val marks = columns.map { column ->
                totals.firstOrNull {
                    it.periodGuid == column.periodGuid ||
                        it.periodName.equals(column.periodName, ignoreCase = true)
                }?.mark?.takeIf { it > 0 }
            }
            val yearGrades = state.all.filter { it.subjectGuid == summary.subject.subjectGuid }
            val subjectAverage = if (yearGrades.isNotEmpty()) {
                weightedAverageOf(yearGrades)
            } else {
                weightedAverageOf(summary.grades)
            }
            val yearMark = totals.firstOrNull {
                it.periodGuid in state.groups
                    .firstOrNull { group -> group.kind == PeriodKind.YEAR }
                    ?.periods.orEmpty().map { period -> period.periodGuid }
            }?.mark?.takeIf { it > 0 }
            GradeRow(
                name = summary.subject.name,
                marks = marks,
                yearMark = yearMark,
                average = subjectAverage,
            )
        }
    }
    val overall = weightedAverageOf(state.all)

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(28.dp))
            .background(scheme.background)
            .padding(Spacing.xl),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.ic_app_logo),
                contentDescription = null,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Spacer(Modifier.width(Spacing.m))
            Column {
                Text(
                    "Табель успеваемости",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onBackground,
                )
                Text(
                    "Дневник ЦШО",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(Spacing.m))
        Text(
            studentName.ifBlank { "Ученик" },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = scheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOf(studentClass, school).filter { it.isNotBlank() }.joinToString(" • ")
                .ifBlank { "Учебный год" },
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.m))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(scheme.surfaceVariant)
                .padding(horizontal = Spacing.s, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Предмет",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            columns.forEach { column ->
                Text(
                    column.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(26.dp),
                )
            }
            Text(
                "Год",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(30.dp),
            )
            Text(
                "Ср.",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(34.dp),
            )
        }
        if (rows.isEmpty()) {
            Text(
                "Оценок пока нет. Табель заполнится после синхронизации.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = Spacing.m),
            )
        }
        rows.forEachIndexed { index, row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.s, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    row.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                row.marks.forEach { mark ->
                    Text(
                        mark?.toString() ?: "—",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (mark != null) FontWeight.Bold else FontWeight.Normal,
                        color = if (mark != null) scheme.onBackground else scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(26.dp),
                    )
                }
                Text(
                    row.yearMark?.toString() ?: "—",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(30.dp),
                )
                Text(
                    if (row.average > 0) FormatTools.number(row.average, 2) else "—",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(34.dp),
                )
            }
            if (index < rows.lastIndex) {
                HorizontalDivider(
                    color = scheme.outlineVariant.copy(alpha = 0.5f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(horizontal = Spacing.s),
                )
            }
        }
        Spacer(Modifier.height(Spacing.m))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Средний балл",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    if (overall > 0) FormatTools.number(overall, 2) else "—",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = scheme.onBackground,
                )
            }
            Column(modifier = Modifier.weight(1.4f)) {
                Text(
                    "Всего оценок: ${state.all.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                val periodLine = quarters.mapNotNull { period ->
                    val value = periodAverage(state, period.periodGuid, period.name)
                    if (value > 0) "${period.shortTitle()} ${FormatTools.number(value, 1)}" else null
                }
                if (periodLine.isNotEmpty()) {
                    Text(
                        periodLine.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
            }
        }

        Spacer(Modifier.height(Spacing.m))
        PromoBlock()
    }
}

/** Реклама приложения: значок, надпись, QR-код и ссылка. */
@Composable
private fun PromoBlock() {
    val scheme = MaterialTheme.colorScheme
    val qr = remember { qrCode(APP_LINK) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(scheme.primaryContainer)
            .padding(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Image(
                painter = painterResource(R.drawable.ic_app_logo),
                contentDescription = null,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "ЦШО",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = scheme.onPrimaryContainer,
            )
            Text(
                "Скачать приложение",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onPrimaryContainer,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "chso.kirillnk.cc.cd",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onPrimaryContainer.copy(alpha = 0.8f),
                maxLines = 1,
            )
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = androidx.compose.ui.graphics.Color.White,
        ) {
            Image(
                bitmap = qr,
                contentDescription = "QR-код на $APP_LINK",
                modifier = Modifier
                    .padding(6.dp)
                    .size(64.dp),
            )
        }
    }
}

private data class GradeRow(
    val name: String,
    val marks: List<Int?>,
    val yearMark: Int?,
    val average: Double,
)

private fun periodAverage(state: GradesUiState, guid: String, name: String): Double {
    val rows = state.totals.filter {
        it.periodGuid == guid || it.periodName.equals(name, ignoreCase = true)
    }.filter { it.count > 0 && it.average > 0 }
    if (rows.isEmpty()) return 0.0
    val weight = rows.sumOf { it.count.toDouble() }
    return rows.sumOf { it.average * it.count } / weight
}

private fun roman(number: Int): String = when (number) {
    1 -> "I"
    2 -> "II"
    3 -> "III"
    4 -> "IV"
    else -> number.toString()
}

/** QR-код ссылки на приложение: чёрные модули на белом фоне. */
private fun qrCode(text: String, size: Int = 192): androidx.compose.ui.graphics.ImageBitmap {
    val hints = mapOf(
        EncodeHintType.MARGIN to 1,
        EncodeHintType.CHARACTER_SET to "UTF-8",
    )
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.WHITE)
    val paint = Paint().apply { color = android.graphics.Color.BLACK }
    for (x in 0 until size) {
        for (y in 0 until size) {
            if (matrix[x, y]) canvas.drawRect(x.toFloat(), y.toFloat(), x + 1f, y + 1f, paint)
        }
    }
    return bitmap.asImageBitmap()
}

/** Сохраняет PNG в «Галерею» (Android 10+) или во внешний каталог приложения. */
private suspend fun saveReport(context: Context, bitmap: Bitmap): Uri? = withContext(Dispatchers.IO) {
    val name = "tabell-${System.currentTimeMillis()}.png"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ЦШО")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext null
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        uri
    } else {
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "csho")
        dir.mkdirs()
        val file = File(dir, name)
        file.outputStream().use { stream -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream) }
        FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }
}

private fun shareReport(context: Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Поделиться табелем"))
}
