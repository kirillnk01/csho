package ru.csho.diary.data.remote

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.POST
import ru.csho.diary.data.remote.dto.ApiEnvelope
import ru.csho.diary.data.remote.dto.BellDto
import ru.csho.diary.data.remote.dto.LessonDto
import ru.csho.diary.data.remote.dto.LoginDto
import ru.csho.diary.data.remote.dto.PeriodDto
import ru.csho.diary.data.remote.dto.SubjectMarksDto
import ru.csho.diary.data.remote.dto.SubjectTotalsDto
import ru.csho.diary.data.remote.dto.TimetableDayDto

interface DiaryApi {
    @POST("journals/login")
    suspend fun login(@Body body: JsonObject): ApiEnvelope<LoginDto>

    @POST("journals/diaryday")
    suspend fun diaryDay(@Body body: JsonObject): ApiEnvelope<List<LessonDto>>

    @POST("journals/teacher-schedule-day")
    suspend fun teacherScheduleDay(@Body body: JsonObject): ApiEnvelope<List<TimetableDayDto>>

    @POST("journals/allperiods")
    suspend fun allPeriods(@Body body: JsonObject): ApiEnvelope<List<PeriodDto>>

    @POST("journals/marksbyperiod")
    suspend fun marksByPeriod(@Body body: JsonObject): ApiEnvelope<List<SubjectMarksDto>>

    /**
     * Сырой ответ журнала: портал в разных школах отдаёт `data` то массивом,
     * то объектом с вложенным списком журналов. Разбираем его вручную,
     * чтобы не потерять предметы.
     */
    @POST("journals/marksbyperiod")
    suspend fun marksByPeriodRaw(@Body body: JsonObject): JsonElement

    @POST("journals/periodmarks")
    suspend fun periodMarks(@Body body: JsonObject): ApiEnvelope<List<SubjectTotalsDto>>

    @POST("journals/get-lesson-times")
    suspend fun lessonTimes(@Body body: JsonObject): ApiEnvelope<List<BellDto>>

    @POST("journals/averagemarks")
    suspend fun averageMarks(@Body body: JsonObject): ApiEnvelope<JsonObject>

    @POST("journals/get-absence")
    suspend fun absence(@Body body: JsonObject): ApiEnvelope<JsonObject>

    @POST("settings/version")
    suspend fun version(@Body body: JsonObject): JsonObject
}
