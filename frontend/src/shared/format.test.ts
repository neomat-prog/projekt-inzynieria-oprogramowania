import { describe, expect, it } from 'vitest';
import { formatDate, formatMoney } from './format';

describe('format', () => {
  it('formats a due date without a time zone shift', () => {
    expect(formatDate('2026-11-20')).toBe('20.11.2026');
    expect(formatDate(null)).toBe('–');
  });

  it('formats amounts in PLN', () => {
    expect(formatMoney(6).replace(/\s/g, ' ')).toBe('6,00 zł');
  });
});
