package ru.csho.diary.data.local

import ru.csho.diary.domain.model.Account
import ru.csho.diary.domain.model.BellTime
import ru.csho.diary.domain.model.Grade
import ru.csho.diary.domain.model.GradeHistoryItem
import ru.csho.diary.domain.model.HomeworkStatus
import ru.csho.diary.domain.model.Lesson
import ru.csho.diary.domain.model.NoteItem
import ru.csho.diary.domain.model.Period
import ru.csho.diary.domain.model.PeriodTotal
import ru.csho.diary.domain.model.Role
import ru.csho.diary.domain.model.Subject
import ru.csho.diary.domain.model.TeacherNote

fun AccountEntity.toDomain(): Account = Account(
    guid = guid,
    apikey = apikey,
    name = name,
    grade = grade,
    school = school,
    schoolGuid = schoolGuid,
    schoolId = schoolId,
    role = role.toRole(),
    sex = sex,
    sid = sid,
    sessionId = sessionId,
    active = active,
    addedAt = addedAt,
)

fun Account.toEntity(): AccountEntity = AccountEntity(
    guid = guid,
    apikey = apikey,
    name = name,
    grade = grade,
    school = school,
    schoolGuid = schoolGuid,
    schoolId = schoolId,
    role = role.name,
    sex = sex,
    sid = sid,
    sessionId = sessionId,
    active = active,
    addedAt = addedAt,
)

fun String.toRole(): Role = when (this) {
    "Учитель" -> Role.TEACHER
    "Родитель" -> Role.PARENT
    "Ученик" -> Role.STUDENT
    else -> Role.UNKNOWN
}

fun Role.toRussian(): String = when (this) {
    Role.TEACHER -> "Учитель"
    Role.PARENT -> "Родитель"
    Role.STUDENT -> "Ученик"
    Role.UNKNOWN -> "Пользователь"
}

fun LessonEntity.toDomain(state: HomeworkStateEntity? = null): Lesson = Lesson(
    id = id,
    date = date,
    number = number,
    timeBegin = timeBegin,
    timeEnd = timeEnd,
    subject = subject,
    teacher = teacher,
    cabinet = cabinet,
    topic = topic,
    homework = homework,
    previousHomework = previousHomework,
    journalGuid = journalGuid,
    subjectGuid = subjectGuid,
    teacherGuid = teacherGuid,
    gradeType = gradeType,
    marks = marks.split("|").filter { it.isNotBlank() },
    absences = absences.split("|").filter { it.isNotBlank() },
    notes = notes.split("|").filter { it.isNotBlank() },
    controlWork = controlWork,
    isCustom = isCustom,
    changed = changed,
    status = HomeworkStatus.fromCode(state?.status ?: 0),
    homeworkNote = state?.note ?: "",
    homeworkPhoto = state?.photoUri ?: "",
    updatedAt = updatedAt,
)

fun GradeEntity.toDomain(): Grade = Grade(
    id = id,
    subject = subject,
    subjectGuid = subjectGuid,
    journalGuid = journalGuid,
    teacher = teacher,
    date = date,
    value = value,
    weight = weight,
    typeName = typeName,
    comment = comment,
    isNew = isNew,
)

fun SubjectEntity.toDomain(config: SubjectConfigEntity?): Subject = Subject(
    subjectGuid = subjectGuid,
    name = config?.name?.takeIf { it.isNotBlank() } ?: name,
    journalGuid = journalGuid,
    teacher = teacher,
    average = average,
    serverMark = serverMark,
    periodName = periodName,
    goal = config?.target ?: 0,
    hidden = config?.hidden ?: false,
    emoji = config?.emoji?.takeIf { it.isNotBlank() } ?: defaultEmoji(name),
    shortName = config?.shortName?.takeIf { it.isNotBlank() } ?: shortName(name),
    tag = config?.tag ?: subjectTag(name),
    roomHint = config?.roomHint ?: "",
)

fun SubjectConfigEntity.toDomain(): Subject = Subject(
    subjectGuid = subjectGuid,
    name = name,
    journalGuid = "",
    teacher = "",
    average = 0.0,
    serverMark = null,
    periodName = "",
    goal = target,
    hidden = hidden,
    emoji = emoji,
    shortName = shortName,
    tag = tag,
    roomHint = roomHint,
)

fun PeriodEntity.toDomain(): Period = Period(
    sysGuid = sysGuid,
    periodGuid = periodGuid,
    name = name,
    dateBegin = dateBegin,
    dateEnd = dateEnd,
    gradeTypeGuid = gradeTypeGuid,
)

fun PeriodTotalEntity.toDomain(): PeriodTotal = PeriodTotal(
    subjectGuid = subjectGuid,
    subjectName = subjectName,
    periodGuid = periodGuid,
    periodName = periodName,
    mark = mark,
    average = average,
    count = count,
)

fun BellEntity.toDomain(): BellTime = BellTime(number = number, name = name, start = start, end = end)

fun TeacherNoteEntity.toDomain(): TeacherNote = TeacherNote(
    id = id,
    name = name,
    subject = subject,
    cabinet = cabinet,
    note = note,
)

fun NoteEntity.toDomain(): NoteItem = NoteItem(
    id = id,
    title = title,
    body = body,
    subjectGuid = subjectGuid,
    subjectName = subjectName,
    kind = kind,
    pinned = pinned,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun GradeHistoryEntity.toDomain(): GradeHistoryItem = GradeHistoryItem(
    id = id,
    subject = subject,
    oldValue = oldValue,
    newValue = newValue,
    action = action,
    at = at,
)

/**
 * Историческое поле `emoji` оставлено только для совместимости старых
 * резервных копий и схемы Room. В интерфейсе эмодзи не используются:
 * предметы рисуются иконками Material Symbols через `subjectIcon(name)`.
 */
@Suppress("UNUSED_PARAMETER")
fun defaultEmoji(subject: String): String = ""

fun subjectTag(subject: String): String {
    val value = subject.lowercase()
    return when {
        "матем" in value || "алгебр" in value || "геометр" in value || "физик" in value ||
            "хим" in value || "информ" in value || "астроном" in value -> "Точные науки"
        "рус" in value || "литератур" in value || "истор" in value || "обществ" in value ||
            "прав" in value || "эконом" in value -> "Гуманитарные"
        "англ" in value || "немец" in value || "франц" in value || "язык" in value -> "Языки"
        "физ" in value || "музык" in value || "изо" in value || "искусств" in value ||
            "технолог" in value -> "Творчество и спорт"
        else -> "Прочее"
    }
}

fun shortName(subject: String): String {
    val cleaned = subject.trim()
    if (cleaned.length <= 7) return cleaned
    return cleaned.split(" ").filter { it.isNotBlank() }.joinToString("") { it.first().uppercase() }
}
