package ru.csho.diary.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Biotech
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Rocket
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Иконка предмета вместо эмодзи: единый визуальный язык Material Symbols.
 * Сопоставление нечёткое, чтобы работали и «Математика», и «Алгебра».
 */
fun subjectIcon(name: String): ImageVector {
    val value = name.lowercase()
    return when {
        "матем" in value || "алгебр" in value || "геометр" in value ->
            Icons.Outlined.Calculate
        "рус" in value || "литератур" in value || "чтени" in value ->
            Icons.Outlined.MenuBook
        "физик" in value || "хим" in value || "естеств" in value ->
            Icons.Outlined.Science
        "биолог" in value || "экolog" in value ->
            Icons.Outlined.Biotech
        "истор" in value || "обществ" in value ->
            Icons.Outlined.AccountBalance
        "географ" in value || "окружающ" in value ->
            Icons.Outlined.Public
        "англ" in value || "немец" in value || "франц" in value ||
            "язык" in value || "иностран" in value ->
            Icons.Outlined.Translate
        "информ" in value || "технолог" in value || "робот" in value ->
            Icons.Outlined.Computer
        "физкультур" in value || "спорт" in value ->
            Icons.Outlined.SportsSoccer
        "музык" in value ->
            Icons.Outlined.MusicNote
        "изо" in value || "искусств" in value || "мхк" in value ->
            Icons.Outlined.Palette
        "обж" in value || "безопасн" in value ->
            Icons.Outlined.Shield
        "эконом" in value || "прав" in value ->
            Icons.Outlined.Gavel
        "астроном" in value ->
            Icons.Outlined.Rocket
        else -> Icons.Outlined.School
    }
}
