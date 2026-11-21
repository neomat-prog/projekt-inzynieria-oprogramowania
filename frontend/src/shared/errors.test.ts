import { describe, expect, it } from 'vitest';
import { ApiError, userMessage } from './errors';
import type { ApiErrorBody } from './types';

const error = (code: string, detail: string, oracleCode: number | null = null) =>
  new ApiError(409, { code, detail, oracleCode, data: {}, timestamp: '' } satisfies ApiErrorBody);

describe('userMessage', () => {
  it('translates the rental limit (ORA-20011) with the limit value', () => {
    expect(userMessage(error('LIMIT_EXCEEDED', 'Rental limit exceeded (5)', 20011)))
      .toBe('Przekroczony limit wypożyczeń (limit: 5)');
  });

  it('shows the unpaid amount (ORA-20012)', () => {
    expect(userMessage(error('UNPAID_BALANCE', 'Unpaid late fees: 6.00', 20012)))
      .toBe('Klient ma nieopłaconą karę (6,00 zł)');
  });

  it('explains the age rating rule (ORA-20013)', () => {
    expect(userMessage(error('AGE_RATING', 'Age rating 18+ for "Joker", customer is 17', 20013)))
      .toBe('Film ma kategorię wiekową wyższą niż wiek klienta (kategoria 18+, klient ma 17 lat)');
  });

  it('names the barcode of an unavailable copy', () => {
    expect(userMessage(error('NOT_AVAILABLE', 'Copy is not available (RENTED): KDR10003', 20010)))
      .toBe('Egzemplarz nie jest dostępny do wypożyczenia (KDR10003)');
  });

  it('falls back to a generic message for unknown codes and network errors', () => {
    expect(userMessage(error('SOMETHING_NEW', ''))).toBe('Operacja narusza regułę biznesową');
    expect(userMessage(new TypeError('Failed to fetch'))).toBe('Brak połączenia z serwerem');
  });
});
