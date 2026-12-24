import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router';
import { passwordProblem, RegisterPage } from './RegisterPage';

describe('RegisterPage (FR-10 to FR-12)', () => {
  const fetchMock = vi.fn();
  beforeEach(() => { vi.stubGlobal('fetch', fetchMock); });
  afterEach(() => { vi.unstubAllGlobals(); fetchMock.mockReset(); });

  it('checks the password rule of NFR-09', () => {
    expect(passwordProblem('krotkie1')).toBe('Hasło musi mieć co najmniej 10 znaków');
    expect(passwordProblem('bezcyfrdlugie')).toBe('Hasło musi zawierać literę i cyfrę');
    expect(passwordProblem('Kinomaniak2026')).toBeNull();
  });

  it('sends the registration with the company of the portal and shows the card number', async () => {
    fetchMock.mockResolvedValue(new Response(JSON.stringify({ customerId: 31, cardNo: 'K100031' }),
      { status: 201, headers: { 'Content-Type': 'application/json' } }));
    const user = userEvent.setup();
    render(
      <MemoryRouter initialEntries={['/portal/1/register']}>
        <Routes><Route path="/portal/:companyId/register" element={<RegisterPage />} /></Routes>
      </MemoryRouter>,
    );

    const button = screen.getByRole('button', { name: 'Załóż konto' });
    await user.type(screen.getByLabelText(/Imię/), 'Ola');
    await user.type(screen.getByLabelText(/Nazwisko/), 'Lis');
    await user.type(screen.getByLabelText(/E-mail/), 'ola.lis@example.com');
    await user.type(screen.getByLabelText(/Data urodzenia/), '2001-05-17');
    await user.type(screen.getByLabelText(/Hasło/), 'Kinomaniak2026');
    expect(button).toBeDisabled();   // terms and privacy are required
    await user.click(screen.getByLabelText(/regulamin/));
    await user.click(screen.getByLabelText(/przetwarzanie danych/));
    await user.click(button);

    expect(await screen.findByText('K100031')).toBeInTheDocument();
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe('/api/registrations');
    expect(JSON.parse(init.body as string)).toMatchObject({
      companyId: 1, email: 'ola.lis@example.com', birthDate: '2001-05-17',
      termsAccepted: true, privacyAccepted: true, marketing: false, phone: null,
    });
  });
});
