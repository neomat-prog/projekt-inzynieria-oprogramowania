import type { ApiErrorBody } from './types';

/**
 * Polish messages for error codes of the API. The database returns a code
 * (RAISE_APPLICATION_ERROR -200xx), the service maps it to a name, and the
 * user sees the message below (IP report, section 7.3).
 */
const MESSAGES: Record<string, string> = {
  NOT_AVAILABLE: 'Egzemplarz nie jest dostępny do wypożyczenia',
  LIMIT_EXCEEDED: 'Przekroczony limit wypożyczeń',
  UNPAID_BALANCE: 'Klient ma nieopłaconą karę',
  AGE_RATING: 'Film ma kategorię wiekową wyższą niż wiek klienta',
  RESERVED_FOR_OTHER: 'Egzemplarz jest zarezerwowany dla innego klienta',
  CUSTOMER_BLOCKED: 'Klient jest zablokowany przez kierownika',
  NOT_FOUND: 'Nie znaleziono',
  NOT_RENTED: 'Ten egzemplarz nie jest wypożyczony',
  NO_PRICE: 'Brak cennika dla tego nośnika',
  CANNOT_EXTEND: 'Nie można przedłużyć wypożyczenia',
  INVALID_STATE: 'Operacja niedozwolona w obecnym stanie',
  TOO_YOUNG: 'Klient musi mieć co najmniej 16 lat',
  BUSINESS_RULE: 'Operacja narusza regułę biznesową',
  ROW_LOCKED: 'Ten rekord jest właśnie zmieniany przy innym stanowisku – spróbuj ponownie',
  DUPLICATE: 'Taki rekord już istnieje',
  CONSTRAINT_VIOLATION: 'Dane nie spełniają reguł bazy danych',
  VALIDATION: 'Popraw dane w formularzu',
  INVALID_CREDENTIALS: 'Nieprawidłowy e-mail lub hasło',
  ACCOUNT_LOCKED: 'Konto zablokowane na 15 minut po 5 nieudanych logowaniach',
  ACCOUNT_NOT_CONFIRMED: 'Konto nie zostało aktywowane – sprawdź e-mail',
  ACCOUNT_DISABLED: 'Konto jest nieaktywne',
  AMBIGUOUS_LOGIN: 'Ten e-mail jest używany w kilku firmach – wybierz firmę',
  FORBIDDEN: 'Brak uprawnień do tej operacji',
  DATABASE_ERROR: 'Błąd serwera – spróbuj ponownie za chwilę',
  TOO_MANY_REQUESTS: 'Za dużo prób z tego komputera, spróbuj ponownie za minutę',
  NETWORK: 'Brak połączenia z serwerem',
};

export class ApiError extends Error {
  readonly status: number;
  readonly body: ApiErrorBody;

  constructor(status: number, body: ApiErrorBody) {
    super(body.detail || body.code);
    this.status = status;
    this.body = body;
  }
}

/** Message for the user: Polish text plus the detail of the rule (e.g. the limit or the amount). */
export function userMessage(error: unknown): string {
  if (error instanceof ApiError) {
    const base = MESSAGES[error.body.code] ?? MESSAGES.BUSINESS_RULE;
    const extra = detailInPolish(error.body);
    return extra ? `${base} (${extra})` : base;
  }
  return MESSAGES.NETWORK;
}

/** Numbers from the technical detail, e.g. "Rental limit exceeded (5)" -> "limit: 5". */
function detailInPolish(body: ApiErrorBody): string | null {
  const detail = body.detail ?? '';
  switch (body.code) {
    case 'LIMIT_EXCEEDED': {
      const m = detail.match(/\((\d+)\)/);
      return m ? `limit: ${m[1]}` : null;
    }
    case 'UNPAID_BALANCE': {
      const m = detail.match(/([\d]+[.,]\d{2})/);
      return m ? `${m[1].replace('.', ',')} zł` : null;
    }
    case 'AGE_RATING': {
      const m = detail.match(/(\d+)\+.*is (\d+)/);
      return m ? `kategoria ${m[1]}+, klient ma ${m[2]} lat` : null;
    }
    case 'NOT_AVAILABLE':
    case 'RESERVED_FOR_OTHER':
    case 'NOT_RENTED':
    case 'NOT_FOUND': {
      const m = detail.match(/: ([A-Z0-9-]+)$/);
      return m ? m[1] : null;
    }
    default:
      return null;
  }
}
