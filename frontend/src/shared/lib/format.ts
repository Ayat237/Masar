import { useTranslation } from 'react-i18next'

/** Western digits in both languages, as agreed in the plan. */
const locale = (lang: string) => (lang === 'ar' ? 'ar-EG-u-nu-latn' : 'en-GB')

export function useFormat() {
  const { t, i18n } = useTranslation()
  const lang = i18n.language === 'ar' ? 'ar' : 'en'
  const num = (n: number) => new Intl.NumberFormat(locale(lang)).format(n)
  return {
    lang,
    num,
    name: (x: { nameEn: string; nameAr: string }) => (lang === 'ar' ? x.nameAr : x.nameEn),
    /** Unknown prices stay unknown: never show 0. */
    price: (egp: number | null) => (egp === null ? t('fare.unavailable') : t('fare.egp', { value: num(egp) })),
    distance: (m: number) =>
      m < 1000 ? t('distance.m', { value: num(Math.round(m)) }) : t('distance.km', { value: num(Math.round(m / 100) / 10) }),
    date: (iso: string) => new Intl.DateTimeFormat(locale(lang), { dateStyle: 'medium' }).format(new Date(iso)),
  } as const
}
