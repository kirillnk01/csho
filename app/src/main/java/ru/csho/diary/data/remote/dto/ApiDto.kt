package ru.csho.diary.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ApiEnvelope<T>(
    val message: String = "",
    val system: Boolean = false,
    val success: Boolean = false,
    val data: T? = null,
)

@Serializable
data class LoginDto(
    @SerialName("LOGIN") val login: String = "",
    @SerialName("SURNAME") val surname: String = "",
    @SerialName("NAME") val name: String = "",
    @SerialName("SECONDNAME") val secondName: String = "",
    @SerialName("EMAIL") val email: String = "",
    @SerialName("CONFIRMATION") val confirmation: String = "",
    @SerialName("CONFIRM_EXPIRATION") val confirmationExpiration: String = "",
    @SerialName("SESSION_ID") val sessionId: String = "",
    @SerialName("SCHOOLS") val schools: List<SchoolDto> = emptyList(),
) {
    val fullName: String
        get() = listOf(surname, name, secondName)
            .filter { it.isNotBlank() && it != "null" }
            .joinToString(" ")
}

@Serializable
data class SchoolDto(
    @SerialName("ROLES") val roles: List<String> = emptyList(),
    @SerialName("SCHOOL") val school: SchoolInfoDto? = null,
    @SerialName("PARTICIPANT") val participant: ParticipantDto? = null,
    @SerialName("TEACHER") val teacher: PersonDto? = null,
    @SerialName("PARENT") val parent: PersonDto? = null,
    @SerialName("USER_PARTICIPANTS") val userParticipants: List<ParticipantDto> = emptyList(),
)

@Serializable
data class SchoolInfoDto(
    @SerialName("SYS_GUID") val sysGuid: String = "",
    @SerialName("ID") val id: Int = 0,
    @SerialName("NAME") val name: String = "",
    @SerialName("SHORT_NAME") val shortName: String = "",
)

@Serializable
data class PersonDto(
    @SerialName("SYS_GUID") val sysGuid: String = "",
    @SerialName("SURNAME") val surname: String = "",
    @SerialName("NAME") val name: String = "",
    @SerialName("SECONDNAME") val secondName: String = "",
    @SerialName("SEX") val sex: String = "",
)

@Serializable
data class ParticipantDto(
    @SerialName("SYS_GUID") val sysGuid: String = "",
    @SerialName("SURNAME") val surname: String = "",
    @SerialName("NAME") val name: String = "",
    @SerialName("SECONDNAME") val secondName: String = "",
    @SerialName("SEX") val sex: String = "",
    @SerialName("GRADE") val grade: GradeDto? = null,
) {
    val fullName: String
        get() = listOf(surname, name, secondName)
            .filter { it.isNotBlank() && it != "null" }
            .joinToString(" ")
}

@Serializable
data class GradeDto(
    @SerialName("SYS_GUID") val sysGuid: String = "",
    @SerialName("NAME") val name: String = "",
    @SerialName("SCHOOL") val school: SchoolInfoDto? = null,
)

@Serializable
data class LessonDto(
    @SerialName("JOURNAL_SYS_GUID") val journalGuid: String = "",
    @SerialName("SUBJECT_SYS_GUID") val subjectGuid: String = "",
    @SerialName("SUBJECT_NAME") val subject: String = "",
    @SerialName("TEACHER_SYS_GUID") val teacherGuid: String = "",
    @SerialName("TEACHER_NAME") val teacher: String = "",
    @SerialName("CABINET_NAME") val cabinet: String = "",
    @SerialName("LESSON_NUMBER") val number: String = "",
    @SerialName("LESSON_DATE") val date: String = "",
    @SerialName("LESSON_TIME_BEGIN") val timeBegin: String = "",
    @SerialName("LESSON_TIME_END") val timeEnd: String = "",
    @SerialName("TOPIC") val topic: String = "",
    @SerialName("HOMEWORK") val homework: String = "",
    @SerialName("GRADE_TYPE_NAME") val gradeType: String = "",
    @SerialName("HOMEWORK_PREVIOUS") val previousHomework: PreviousHomeworkDto? = null,
    @SerialName("MARKS") val marks: List<MarkDto> = emptyList(),
    @SerialName("ABSENCE") val absences: List<MarkDto> = emptyList(),
    @SerialName("NOTES") val notes: List<String> = emptyList(),
)

@Serializable
data class PreviousHomeworkDto(
    @SerialName("HOMEWORK") val homework: String = "",
    @SerialName("DATE") val date: String = "",
)

@Serializable
data class MarkDto(
    @SerialName("SYS_GUID") val sysGuid: String = "",
    @SerialName("SHORT_NAME") val shortName: String = "",
    @SerialName("LONG_NAME") val longName: String = "",
    @SerialName("GRADE_TYPE_NAME") val gradeTypeName: String = "",
    @SerialName("DATE") val date: String = "",
    @SerialName("VALUE") val value: Int = 0,
    @SerialName("WEIGHT") val weight: Double = 1.0,
    @SerialName("IS_NEW") val isNew: Boolean = false,
)

@Serializable
data class SubjectMarksDto(
    @SerialName("JOURNAL_SYS_GUID") val journalGuid: String = "",
    @SerialName("SUBJECT_SYS_GUID") val subjectGuid: String = "",
    @SerialName("JOURNAL_NAME") val journalName: String = "",
    @SerialName("SUBJECT_NAME") val subject: String = "",
    @SerialName("TEACHER_NAME") val teacher: String = "",
    @SerialName("MARKS") val marks: List<MarkDto> = emptyList(),
)

@Serializable
data class PeriodDto(
    @SerialName("SYS_GUID") val sysGuid: String = "",
    @SerialName("PERIOD_GUID") val periodGuid: String = "",
    @SerialName("NAME") val name: String = "",
    @SerialName("DATE_BEGIN") val dateBegin: String = "",
    @SerialName("DATE_END") val dateEnd: String = "",
    @SerialName("GRADE_TYPE_GUID") val gradeTypeGuid: String = "",
)

@Serializable
data class SubjectTotalsDto(
    @SerialName("SYS_GUID") val sysGuid: String = "",
    @SerialName("NAME") val name: String = "",
    @SerialName("PERIODS") val periods: List<PeriodTotalDto> = emptyList(),
)

@Serializable
data class PeriodTotalDto(
    @SerialName("SYS_GUID") val sysGuid: String = "",
    @SerialName("PERIOD_GUID") val periodGuid: String = "",
    @SerialName("NAME") val name: String = "",
    @SerialName("DATE_BEGIN") val dateBegin: String = "",
    @SerialName("DATE_END") val dateEnd: String = "",
    @SerialName("GRADE_TYPE_GUID") val gradeTypeGuid: String = "",
    @SerialName("AVERAGE") val average: Double = 0.0,
    @SerialName("COUNT") val count: Int = 0,
    @SerialName("MARK") val mark: MarkValueDto? = null,
)

@Serializable
data class MarkValueDto(
    @SerialName("VALUE") val value: Int = 0,
)

@Serializable
data class BellDto(
    @SerialName("NUMBER_SYS_GUID") val numberSysGuid: String = "",
    @SerialName("NUMBER_NAME") val numberName: String = "",
    @SerialName("TIME_BEGIN") val timeBegin: String = "",
    @SerialName("TIME_END") val timeEnd: String = "",
)

@Serializable
data class TimetableDayDto(
    @SerialName("SYS_GUID") val sysGuid: String = "",
    @SerialName("NAME") val name: String = "",
    @SerialName("LESSON_TIMES") val lessonTimes: List<TimetableTimeDto> = emptyList(),
)

@Serializable
data class TimetableTimeDto(
    @SerialName("SYS_GUID") val sysGuid: String = "",
    @SerialName("TIME_BEGIN") val timeBegin: String = "",
    @SerialName("TIME_END") val timeEnd: String = "",
    @SerialName("NUMBER") val number: Int = 0,
    @SerialName("LESSONS") val lessons: List<TimetableLessonDto> = emptyList(),
)

@Serializable
data class TimetableLessonDto(
    @SerialName("LESSON_SYS_GUID") val lessonGuid: String = "",
    @SerialName("JOURNAL_SYS_GUID") val journalGuid: String = "",
    @SerialName("JOURNAL_NAME") val journalName: String = "",
    @SerialName("SUBJECT_NAME") val subject: String = "",
    @SerialName("TEACHER_SYS_GUID") val teacherGuid: String = "",
    @SerialName("TEACHER_NAME") val teacher: String = "",
    @SerialName("TEACHER_SECONDNAME") val teacherSecondName: String = "",
    @SerialName("TEACHER_SURNAME") val teacherSurname: String = "",
    @SerialName("CABINET_NAME") val cabinet: String = "",
    @SerialName("GRADES") val grades: List<TimetableGradeDto> = emptyList(),
)

@Serializable
data class TimetableGradeDto(
    @SerialName("SYS_GUID") val sysGuid: String = "",
    @SerialName("NAME") val name: String = "",
)
