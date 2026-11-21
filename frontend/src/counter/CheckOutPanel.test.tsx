import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { CheckOutPanel } from './CheckOutPanel';
import type { CustomerDetails } from '../shared/types';

const anna: CustomerDetails = {
  customer: {
    customerId: 1, cardNo: 'K100017', firstName: 'Anna', lastName: 'Nowak', email: 'a.nowak@example.com',
    phoneNumber: '600100200', birthDate: '1990-04-12', age: 36, blocked: false,
    unpaidLateFees: 0, outstandingBalance: 0, openItems: 0, readyReservations: 0,
  },
  openItems: [],
  readyReservations: [],
};

function json(status: number, body: unknown) {
  return Promise.resolve(new Response(JSON.stringify(body), {
    status, headers: { 'Content-Type': 'application/json' },
  }));
}

function renderPanel() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  return render(<QueryClientProvider client={client}><CheckOutPanel /></QueryClientProvider>);
}

describe('CheckOutPanel (UC-02)', () => {
  const fetchMock = vi.fn();
  beforeEach(() => { vi.stubGlobal('fetch', fetchMock); });
  afterEach(() => { vi.unstubAllGlobals(); fetchMock.mockReset(); });

  it('shows the Polish message when the database rejects the check-out (limit, ORA-20011)', async () => {
    fetchMock.mockImplementation((url: string) => {
      if (url.startsWith('/api/customers/by-card/')) return json(200, anna);
      return json(409, { code: 'LIMIT_EXCEEDED', oracleCode: 20011, detail: 'Rental limit exceeded (5)', data: {}, timestamp: '' });
    });
    const user = userEvent.setup();
    renderPanel();

    await user.type(screen.getByLabelText('Numer karty'), 'k100017{Enter}');
    expect(await screen.findByText('Anna Nowak')).toBeInTheDocument();

    await user.type(screen.getByLabelText('Kod egzemplarza'), 'kdr10001{Enter}');
    expect(screen.getByText('KDR10001')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Wydaj (1)' }));
    expect(await screen.findByText('Przekroczony limit wypożyczeń (limit: 5)')).toBeInTheDocument();

    const [, init] = fetchMock.mock.calls[1] as [string, RequestInit];
    expect(JSON.parse(init.body as string)).toEqual({ customerId: 1, barcodes: ['KDR10001'], paymentMethod: 'CASH' });
  });

  it('shows the receipt with the due date after a successful check-out', async () => {
    fetchMock.mockImplementation((url: string) => {
      if (url.startsWith('/api/customers/by-card/')) return json(200, anna);
      return json(201, {
        rental: { id: 41, rentedAt: '2026-11-21T10:00:00', amountDue: 1.5 },
        amountPaid: 1.5,
        items: [{
          rentalId: 41, copy: { id: 7, barcode: 'KDR10007', status: 'RENTED' }, movieId: 3, title: 'Shrek',
          formatCode: 'BLU', rentedAt: '2026-11-21T10:00:00', dueDate: '2026-11-28', returnedAt: null,
          fee: 1.5, lateFee: 0, daysLate: null, customerId: 1, customerCardNo: 'K100017', customerName: 'Anna Nowak',
        }],
      });
    });
    const user = userEvent.setup();
    renderPanel();

    await user.type(screen.getByLabelText('Numer karty'), 'K100017{Enter}');
    await screen.findByText('Anna Nowak');
    await user.type(screen.getByLabelText('Kod egzemplarza'), 'KDR10007{Enter}');
    await user.click(screen.getByRole('button', { name: 'Wydaj (1)' }));

    expect(await screen.findByText(/wypożyczenie nr 41/)).toBeInTheDocument();
    expect(screen.getByText('28.11.2026')).toBeInTheDocument();
    expect(screen.getByText('Blu-ray')).toBeInTheDocument();
  });
});
