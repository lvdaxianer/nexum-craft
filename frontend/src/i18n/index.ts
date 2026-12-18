import { readonly, ref } from 'vue'
import { zh } from './zh'
import { en } from './en'

export type Locale = 'zh' | 'en'

const LOCALE_STORAGE_KEY = 'nexum-craft.locale'
const dictionaries: Record<Locale, Record<string, string>> = { zh, en }

function readInitialLocale(): Locale {
  if (typeof window === 'undefined') return 'zh'
  const stored = window.localStorage.getItem(LOCALE_STORAGE_KEY)
  return stored === 'en' || stored === 'zh' ? stored : 'zh'
}

const locale = ref<Locale>(readInitialLocale())

function applyDocumentLang(value: Locale): void {
  if (typeof document !== 'undefined') document.documentElement.lang = value === 'zh' ? 'zh-CN' : 'en'
}

applyDocumentLang(locale.value)

export function setLocale(next: Locale): void {
  locale.value = next
  if (typeof window !== 'undefined') window.localStorage.setItem(LOCALE_STORAGE_KEY, next)
  applyDocumentLang(next)
}

export function translate(key: string, params?: Record<string, string | number>): string {
  const template = dictionaries[locale.value][key] ?? dictionaries.zh[key] ?? key
  if (!params) return template
  return Object.entries(params).reduce(
    (result, [name, value]) => result.replaceAll(`{${name}}`, String(value)),
    template,
  )
}

export function useI18n() {
  return {
    locale: readonly(locale),
    setLocale,
    t: translate,
  }
}
