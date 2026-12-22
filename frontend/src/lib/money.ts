/**
 * Money arrives and leaves as strings ("2400.50"). Where the screen has to add amounts up it
 * uses whole paise, never fractions of a rupee. The server still does every calculation that
 * counts; this is only for display and for hints while typing.
 */
const DECIMAL = /^\d{1,10}(\.\d{1,2})?$/

/** Whole hundredths (paise, or hundredths of a percent), or null if that is not a number we accept. */
export function toHundredths(text: string): number | null {
  const trimmed = text.trim()
  if (!DECIMAL.test(trimmed)) return null
  const [whole, fraction = ''] = trimmed.split('.')
  return Number(whole) * 100 + Number(fraction.padEnd(2, '0'))
}

export function fromHundredths(value: number): string {
  const size = Math.abs(value)
  const sign = value < 0 ? '-' : ''
  return `${sign}${Math.floor(size / 100)}.${String(size % 100).padStart(2, '0')}`
}

/** "-123456.50" becomes "−₹1,23,456.50", grouped the Indian way. */
export function rupees(amount: string): string {
  const negative = amount.startsWith('-')
  const [whole, fraction = '00'] = amount.replace('-', '').split('.')
  const grouped = whole.replace(/(\d)(?=(\d\d)+\d$)/g, '$1,')
  return `${negative ? '−' : ''}₹${grouped}.${fraction.padEnd(2, '0')}`
}

export const isNegative = (amount: string) => amount.startsWith('-')
export const isZero = (amount: string) => /^-?0+(\.0+)?$/.test(amount)
/** The size of a balance, for sentences that already say which way it goes. */
export const unsigned = (amount: string) => amount.replace('-', '')
