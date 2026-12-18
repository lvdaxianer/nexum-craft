import { beforeEach, describe, expect, it } from 'vitest'
import { en } from './en'
import { setLocale, translate, useI18n } from './index'
import { zh } from './zh'

describe('i18n', () => {
  beforeEach(() => {
    window.localStorage.clear()
    setLocale('zh')
  })

  it('keeps zh and en keys fully aligned', () => {
    expect(Object.keys(en).sort()).toEqual(Object.keys(zh).sort())
  })

  it('switches locale, translates keys, and persists the choice', () => {
    const { locale, t } = useI18n()
    expect(t('nav.projects')).toBe('项目')

    setLocale('en')
    expect(locale.value).toBe('en')
    expect(t('nav.projects')).toBe('Projects')
    expect(document.documentElement.lang).toBe('en')
    expect(window.localStorage.getItem('nexum-craft.locale')).toBe('en')

    setLocale('zh')
    expect(t('nav.projects')).toBe('项目')
  })

  it('falls back to zh or the key itself when a translation is missing', () => {
    setLocale('en')
    expect(translate('nonexistent.key')).toBe('nonexistent.key')
  })
})
