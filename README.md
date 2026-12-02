ЦШО — клиент школьного дневника «Цифровая школа Оренбуржья»
на Kotlin + Jetpack Compose (Material 3). Приложение повторяет и расширяет
функциональность старого приложения: дневник, расписание, оценки, домашние задания,
заметки, аналитика, виджеты, напоминания, резервные копии и защита PIN.

### API

Базовый адрес: `https://mp.edu.orb.ru/api/v2/`.
Конверт ответа: `{ message, system, success, data }`.
Авторизация: статический `apikey` + `guid`, опционально `sid` (из ESIA).

Используемые методы: `journals/login`, `diaryday`, `teacher-schedule-day`,
`periodmarks`, `allperiods`, `marksbyperiod`, `get-lesson-times`,
`averagemarks`, `get-absence`, `assistant-tips`, `settings/version`,
`pda/getpdakey`. Даты — `dd.MM.yyyy`, все запросы POST JSON.

ESIA: WebView открывает `https://edu.orb.ru/auth/rsaag/redirect-mobile`,
перехватывается cookie `X1_SSO`, затем обменивается через `journals/login`.
