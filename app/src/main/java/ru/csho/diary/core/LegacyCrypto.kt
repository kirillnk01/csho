package ru.csho.diary.core

import android.util.Base64
import java.security.MessageDigest

/**
 * Криптографическая схема оригинального клиента ЦШО.
 * Сохранена для совместимости и экрана диагностики: позволяет получить тот же
 * `encryptedGUID`, который старый APK отправлял в некоторых запросах.
 */
object LegacyCrypto {
    const val KEY1 = "ru.integrics.kirovschool"
    const val KEY2 = "ikov, OU="

    fun encryptedGuid(guid: String): String {
        val shortGuid = if (guid.length < 8) "00000000" else guid.substring(0, 8)
        return hashString(shortGuid, KEY1, KEY2)
    }

    fun hashString(value: String, keyA: String, keyB: String): String {
        val order1 = intArrayOf(2, 5, 1, 3, 0, 7, 6, 4)
        val order2 = intArrayOf(3, 7, 2, 1, 0, 5, 6, 4)
        val order3 = intArrayOf(1, 5, 7, 4, 2, 6, 0, 3)

        val step1 = permute(value, order1)
        val step2 = StringBuilder()
        for (i in step1.indices) {
            step2.append((step1[i].code xor keyA[i % keyA.length].code).toChar())
        }
        val step3 = permute(step2.toString(), order2)
        val step4 = StringBuilder()
        for (i in step3.indices) {
            step4.append((step3[i].code xor keyB[i % keyB.length].code).toChar())
        }
        val step5 = permute(step4.toString(), order3)
        val step6 = StringBuilder()
        for (i in step5.indices) {
            step6.append((step5[i].code xor keyA[i % keyA.length].code).toChar())
        }
        val bytes = step6.toString().toByteArray(Charsets.ISO_8859_1)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun permute(value: String, order: IntArray, limit: Int = 8): String {
        val bound = minOf(limit, value.length)
        val result = StringBuilder()
        for (i in order.indices) {
            val index = order[i]
            if (index < bound) result.append(value[index])
        }
        return result.toString()
    }

    /** Токен новостей портала: sha1(md5("edu.orb.ru" + ddMMyyyy)). */
    fun newsToken(date: java.time.LocalDate = java.time.LocalDate.now()): String {
        val stamp = date.format(java.time.format.DateTimeFormatter.ofPattern("ddMMyyyy"))
        val md5 = MessageDigest.getInstance("MD5")
            .digest(("edu.orb.ru" + stamp).toByteArray())
            .joinToString("") { "%02x".format(it) }
        return MessageDigest.getInstance("SHA-1")
            .digest(md5.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }
}
