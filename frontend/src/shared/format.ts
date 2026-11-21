const money = new Intl.NumberFormat('pl-PL', { style: 'currency', currency: 'PLN' });
const date = new Intl.DateTimeFormat('pl-PL', { day: '2-digit', month: '2-digit', year: 'numeric' });
const dateTime = new Intl.DateTimeFormat('pl-PL', {
  day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit',
});

export const formatMoney = (value: number | null | undefined): string => money.format(value ?? 0);

/** ISO date "2026-11-20" -> "20.11.2026" (no time zone shift). */
export function formatDate(iso: string | null | undefined): string {
  if (!iso) return '–';
  const [y, m, d] = iso.slice(0, 10).split('-').map(Number);
  return date.format(new Date(y, m - 1, d));
}

export const formatDateTime = (iso: string | null | undefined): string =>
  iso ? dateTime.format(new Date(iso)) : '–';

export const FORMAT_NAMES: Record<string, string> = {
  DVD: 'DVD',
  BLU: 'Blu-ray',
  UHD: '4K UHD',
};

export const COPY_STATUS: Record<string, string> = {
  AVAILABLE: 'Dostępny',
  RESERVED: 'Zarezerwowany',
  RENTED: 'Wypożyczony',
  DAMAGED: 'Uszkodzony',
  IN_REPAIR: 'W naprawie',
  WITHDRAWN: 'Wycofany',
};

export const ROLE_NAMES: Record<string, string> = {
  CLERK: 'Pracownik punktu',
  STORE_MANAGER: 'Kierownik punktu',
  COMPANY_ADMIN: 'Administrator firmy',
  CUSTOMER: 'Klient',
  PLATFORM_OPERATOR: 'Operator platformy',
};
