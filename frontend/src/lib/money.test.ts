import { describe, expect, it } from 'vitest'
import { fromHundredths, rupees, toHundredths } from './money'

describe('toHundredths', () => {
  it.each([
    ['100', 10000],
    ['0.1', 10],
    ['19.99', 1999],
    [' 5 ', 500],
  ])('reads %s exactly', (text, expected) => expect(toHundredths(text)).toBe(expected))

  it.each(['', '1.234', '-5', '1,000', '1e3', 'abc', '.5'])('refuses %j', (text) =>
    expect(toHundredths(text)).toBeNull(),
  )
})

describe('rupees', () => {
  it.each([
    ['0.00', '₹0.00'],
    ['999.50', '₹999.50'],
    ['1000.00', '₹1,000.00'],
    ['123456.78', '₹1,23,456.78'],
    ['12345678.00', '₹1,23,45,678.00'],
    ['-63.33', '−₹63.33'],
  ])('shows %s as %s', (amount, expected) => expect(rupees(amount)).toBe(expected))
})

it('writes hundredths back without rounding', () => {
  expect([1, 10, 1999, -350].map(fromHundredths)).toEqual(['0.01', '0.10', '19.99', '-3.50'])
})
