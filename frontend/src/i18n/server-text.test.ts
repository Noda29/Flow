import { LANGUAGES, MESSAGES, type Language } from './messages'
import { localizeCommand, localizeFactor, localizeReason, localizeReply } from './server-text'

type Row = [ru: string, en: string, ky: string]

function check(fn: (text: string, lang: Language) => string, rows: Row[]) {
  for (const [ru, en, ky] of rows) {
    expect(fn(ru, 'ru'), `ru: ${ru}`).toBe(ru)
    expect(fn(ru, 'en'), `en: ${ru}`).toBe(en)
    expect(fn(ru, 'ky'), `ky: ${ru}`).toBe(ky)
  }
}

describe('server text localisation', () => {
  it('should_translate_every_risk_reason_when_language_changes', () => {
    check(localizeReason, [
      ['Дедлайн уже прошёл', 'The deadline has already passed', 'Мөөнөт өтүп кетти'],
      ['До дедлайна менее 24 ч', 'Less than 24 h until the deadline', 'Мөөнөткө 24 сааттан аз калды'],
      ['Задача ещё не взята в работу', 'The task has not been started yet', 'Тапшырма али башталган жок'],
      ['Возвращалась на доработку (2)', 'Sent back for revision (2)', 'Оңдоого кайтарылган (2)'],
      ['Посещаемость 60% за 30 дней', 'Attendance 60% over 30 days', '30 күндө катышуу 60%'],
      ['1 прогул за 2 недели', '1 absence in 2 weeks', '2 жумада 1 сабак калтыруу'],
      ['2 прогула за 2 недели', '2 absences in 2 weeks', '2 жумада 2 сабак калтыруу'],
      ['5 прогулов за 2 недели', '5 absences in 2 weeks', '2 жумада 5 сабак калтыруу'],
      ['Частые опоздания в прошлых работах', 'Often late with past work', 'Мурунку жумуштарда көп кечигүү'],
      ['Низкий средний балл по курсу', 'Low average score in the course', 'Курс боюнча орточо балл төмөн'],
      ['Высокая нагрузка: ещё 1 задача рядом', 'High workload: 1 more task nearby', 'Жогорку жүктөм: жанында дагы 1 тапшырма'],
      ['Высокая нагрузка: ещё 3 задачи рядом', 'High workload: 3 more tasks nearby', 'Жогорку жүктөм: жанында дагы 3 тапшырма'],
      ['Высокая нагрузка: ещё 7 задач рядом', 'High workload: 7 more tasks nearby', 'Жогорку жүктөм: жанында дагы 7 тапшырма'],
      ['Плотное расписание: 21 пара до дедлайна', 'Busy schedule: 21 classes before the deadline', 'Тыгыз расписание: мөөнөткө чейин 21 сабак'],
      ['Плотное расписание: 6 пар до дедлайна', 'Busy schedule: 6 classes before the deadline', 'Тыгыз расписание: мөөнөткө чейин 6 сабак'],
    ])
  })

  it('should_translate_every_radar_factor_when_language_changes', () => {
    check(localizeFactor, [
      ['1 задача с высоким риском', '1 task at high risk', 'Жогорку коркунучтагы тапшырмалар: 1'],
      ['3 задачи с высоким риском', '3 tasks at high risk', 'Жогорку коркунучтагы тапшырмалар: 3'],
      ['5 задач с высоким риском', '5 tasks at high risk', 'Жогорку коркунучтагы тапшырмалар: 5'],
      ['Риск срыва дедлайна 82%', 'Risk of missing the deadline 82%', 'Мөөнөттү өткөрүү коркунучу 82%'],
      ['Посещаемость 58%', 'Attendance 58%', 'Катышуу 58%'],
      ['Долг 30 000 KGS', 'Debt 30 000 KGS', 'Карыз 30 000 KGS'],
      ['Долг 1 250,5 KGS', 'Debt 1 250,5 KGS', 'Карыз 1 250,5 KGS'],
    ])
  })

  it('should_translate_assistant_replies_when_language_changes', () => {
    check(localizeReply, [
      ['Оценка обновлена, задач: 4', 'Estimates updated, tasks: 4', 'Баа жаңыртылды, тапшырмалар: 4'],
      [
        'Открытых задач с дедлайном нет, рисковать нечем',
        'No open tasks with a deadline, nothing to be at risk',
        'Мөөнөтү бар ачык тапшырмалар жок, коркунуч жок',
      ],
      ['Задач с высоким риском: 2 из 5', 'High-risk tasks: 2 of 5', 'Жогорку коркунучтагы тапшырмалар: 2 / 5'],
      [
        'Открытых задач с дедлайном нет, план пуст',
        'No open tasks with a deadline, the plan is empty',
        'Мөөнөтү бар ачык тапшырмалар жок, план бош',
      ],
      ['План на 7 дн.: задач 5', 'Plan for 7 days: tasks 5', '7 күнгө план: тапшырмалар 5'],
      [
        'План на 7 дн.: задач 5, не поместилось 2',
        'Plan for 7 days: tasks 5, did not fit 2',
        '7 күнгө план: тапшырмалар 5, батпай калды 2',
      ],
      ['Срок: 21.12 18:00', 'Due: 21.12 18:00', 'Мөөнөтү: 21.12 18:00'],
      ['не поместилось в план', 'did not fit into the plan', 'планга батпай калды'],
    ])
  })

  it('should_translate_plan_day_with_weekday_when_language_changes', () => {
    expect(localizeReply('21.12, пн', 'ru')).toBe('21.12, пн')
    expect(localizeReply('21.12, пн', 'en')).toBe('21.12, Mon')
    expect(localizeReply('21.12, вс', 'en')).toBe('21.12, Sun')
    expect(localizeReply('21.12, пн', 'ky')).not.toBe('21.12, пн')
    expect(localizeReply('22.12, вт · впритык к сроку или позже', 'en')).toBe('22.12, Tue · right at the deadline or later')
    expect(localizeReply('22.12, вт · впритык к сроку или позже', 'ru')).toBe('22.12, вт · впритык к сроку или позже')
  })

  it('should_take_kyrgyz_weekday_from_dictionary_when_browser_has_no_kyrgyz_icu', () => {
    // Chrome without Kyrgyz ICU data formats `ky-KG` weekdays in Russian; the dictionary must not depend on it.
    const icu = vi.spyOn(Intl, 'DateTimeFormat').mockImplementation(() => {
      throw new Error('Intl.DateTimeFormat must not be used for plan weekdays')
    })
    try {
      expect(localizeReply('21.12, пн', 'ky')).toBe('21.12, Дш')
      expect(localizeReply('27.12, вс', 'ky')).toBe('27.12, Жш')
      expect(localizeReply('21.12, пн', 'en')).toBe('21.12, Mon')
    } finally {
      icu.mockRestore()
    }
  })

  it('should_translate_command_title_and_description_by_code_when_known', () => {
    expect(localizeCommand('make-plan', 'title', 'Составить план', 'en')).toBe('Make a plan')
    expect(localizeCommand('show-risks', 'title', 'x', 'ky')).toBe('Кайда үлгүрбөй калышым мүмкүн')
    expect(localizeCommand('recalculate-risks', 'description', 'x', 'en')).toContain('Recalculates')
    expect(localizeCommand('make-plan', 'title', 'x', 'ru')).toBe('Составить план')
  })

  it('should_fall_back_to_server_text_when_string_or_command_is_unknown', () => {
    for (const lang of LANGUAGES) {
      expect(localizeReason('Что-то новое от сервера', lang)).toBe('Что-то новое от сервера')
      expect(localizeFactor('Посещаемость около 60%', lang)).toBe('Посещаемость около 60%')
      expect(localizeReply('Начни с курсовой', lang)).toBe('Начни с курсовой')
      expect(localizeCommand('new-command', 'title', 'Новая команда', lang)).toBe('Новая команда')
      expect(localizeCommand(undefined, 'description', 'Описание', lang)).toBe('Описание')
    }
  })

  it('should_have_same_assistant_keys_and_placeholders_in_every_language_when_compared', () => {
    const keys = Object.keys(MESSAGES.ru).filter((k) => /^(cmd|reply|reason|factor)\./.test(k))
    expect(keys.length).toBe(29)
    for (const lang of LANGUAGES) {
      const own = Object.keys(MESSAGES[lang]).filter((k) => /^(cmd|reply|reason|factor)\./.test(k))
      expect(own.sort()).toEqual([...keys].sort())
    }
  })
})
