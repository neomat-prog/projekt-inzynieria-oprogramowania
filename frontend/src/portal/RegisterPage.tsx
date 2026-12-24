import { useState } from 'react';
import type { FormEvent } from 'react';
import {
  Alert, Button, Card, CardContent, Checkbox, FormControlLabel, Link, Stack, TextField, Typography,
} from '@mui/material';
import { Link as RouterLink, useParams } from 'react-router';
import { post } from '../shared/api';
import { userMessage } from '../shared/errors';

interface Registered {
  customerId: number;
  cardNo: string;
}

/** NFR-09: at least 10 characters with a letter and a digit, as checked by customer-service. */
export const passwordProblem = (password: string): string | null =>
  password.length < 10 ? 'Hasło musi mieć co najmniej 10 znaków'
    : !/\p{L}/u.test(password) || !/\d/.test(password) ? 'Hasło musi zawierać literę i cyfrę'
      : null;

/** FR-10 to FR-12: a customer creates an account in the portal of the company. */
export function RegisterPage() {
  const { companyId } = useParams();
  const [form, setForm] = useState({
    firstName: '', lastName: '', email: '', birthDate: '', phone: '', password: '',
    termsAccepted: false, privacyAccepted: false, marketing: false,
  });
  const [error, setError] = useState<string | null>(null);
  const [done, setDone] = useState<Registered | null>(null);
  const [sending, setSending] = useState(false);
  const set = (field: string, value: string | boolean) => setForm((f) => ({ ...f, [field]: value }));
  const passwordError = form.password ? passwordProblem(form.password) : null;

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setSending(true);
    try {
      setDone(await post<Registered>('/api/registrations', {
        ...form, companyId: Number(companyId), phone: form.phone.trim() || null,
      }));
    } catch (err) {
      setError(userMessage(err));
    } finally {
      setSending(false);
    }
  };

  if (done) {
    return (
      <Card sx={{ maxWidth: 560, mx: 'auto' }}>
        <CardContent>
          <Stack spacing={2}>
            <Typography variant="h5">Konto założone</Typography>
            <Alert severity="success">
              Numer Twojej karty klienta: <strong>{done.cardNo}</strong>. Wysłaliśmy e-mail z linkiem aktywacyjnym,
              który jest ważny 48 godzin. Po kliknięciu w link możesz się zalogować.
            </Alert>
            <Link component={RouterLink} to={`/portal/${companyId}`}>Wróć do katalogu</Link>
          </Stack>
        </CardContent>
      </Card>
    );
  }

  return (
    <Card sx={{ maxWidth: 560, mx: 'auto' }}>
      <CardContent>
        <Stack component="form" spacing={2} onSubmit={submit}>
          <Typography variant="h5">Załóż konto</Typography>
          {error && <Alert severity="error">{error}</Alert>}
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
            <TextField label="Imię" required fullWidth value={form.firstName}
              onChange={(e) => set('firstName', e.target.value)} />
            <TextField label="Nazwisko" required fullWidth value={form.lastName}
              onChange={(e) => set('lastName', e.target.value)} />
          </Stack>
          <TextField label="E-mail" type="email" required value={form.email}
            onChange={(e) => set('email', e.target.value)} />
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
            <TextField label="Data urodzenia" type="date" required fullWidth value={form.birthDate}
              onChange={(e) => set('birthDate', e.target.value)} slotProps={{ inputLabel: { shrink: true } }}
              helperText="Konto mogą założyć osoby, które mają co najmniej 16 lat" />
            <TextField label="Telefon" fullWidth value={form.phone} onChange={(e) => set('phone', e.target.value)} />
          </Stack>
          <TextField label="Hasło" type="password" required value={form.password}
            onChange={(e) => set('password', e.target.value)}
            error={passwordError !== null} helperText={passwordError ?? 'Co najmniej 10 znaków, litera i cyfra'} />
          <FormControlLabel control={<Checkbox checked={form.termsAccepted}
            onChange={(e) => set('termsAccepted', e.target.checked)} />} label="Akceptuję regulamin wypożyczalni (wymagane)" />
          <FormControlLabel control={<Checkbox checked={form.privacyAccepted}
            onChange={(e) => set('privacyAccepted', e.target.checked)} />}
            label="Zgadzam się na przetwarzanie danych osobowych w celu obsługi wypożyczeń (wymagane)" />
          <FormControlLabel control={<Checkbox checked={form.marketing}
            onChange={(e) => set('marketing', e.target.checked)} />} label="Chcę dostawać informacje o nowościach (opcjonalne)" />
          <Button type="submit" variant="contained" size="large"
            disabled={sending || passwordError !== null || !form.termsAccepted || !form.privacyAccepted}>
            Załóż konto
          </Button>
        </Stack>
      </CardContent>
    </Card>
  );
}
