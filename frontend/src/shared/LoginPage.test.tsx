import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router';
import { AuthProvider } from './auth';
import { LoginPage } from './LoginPage';

describe('LoginPage (FR-16)', () => {
  const fetchMock = vi.fn();
  beforeEach(() => { vi.stubGlobal('fetch', fetchMock); });
  afterEach(() => { vi.unstubAllGlobals(); fetchMock.mockReset(); });

  it('asks for the company when the e-mail is used in several companies and keeps the typed values', async () => {
    fetchMock.mockResolvedValue(new Response(JSON.stringify({
      code: 'AMBIGUOUS_LOGIN', detail: 'Choose the company',
      data: { companies: [{ companyId: 1, companyName: 'Wypożyczalnia Kadr' }, { companyId: 2, companyName: 'Filmoteka' }] },
    }), { status: 409, headers: { 'Content-Type': 'application/json' } }));
    const user = userEvent.setup();
    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter><AuthProvider><LoginPage /></AuthProvider></MemoryRouter>
      </QueryClientProvider>,
    );

    await user.type(screen.getByLabelText(/E-mail/), 'jan@example.com');
    await user.type(screen.getByLabelText(/Hasło/), 'secret');
    await user.click(screen.getByRole('button', { name: 'Zaloguj' }));

    expect(await screen.findByText('Ten e-mail jest używany w kilku firmach – wybierz firmę')).toBeInTheDocument();
    expect(screen.getByLabelText(/Firma/)).toBeInTheDocument();
    expect(screen.getByLabelText(/E-mail/)).toHaveValue('jan@example.com');
    expect(JSON.parse(fetchMock.mock.calls[0][1].body as string)).toEqual({ login: 'jan@example.com', password: 'secret' });
  });
});
