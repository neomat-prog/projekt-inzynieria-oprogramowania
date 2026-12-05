import { useActionState } from 'react';
import { Alert, Box, Button, Card, CardContent, MenuItem, Stack, TextField, Typography } from '@mui/material';
import { Navigate } from 'react-router';
import { homeOf, useAuth } from './auth';
import { ApiError, userMessage } from './errors';

interface CompanyChoice {
  companyId: number;
  companyName: string;
}

interface LoginState {
  error: string | null;
  /** companies to choose from when the e-mail is used in several of them */
  companies: CompanyChoice[];
  /** typed values, restored after React resets the form */
  login: string;
  password: string;
}

export function LoginPage() {
  const { user, login } = useAuth();
  const [state, submit, pending] = useActionState(async (_: LoginState, form: FormData): Promise<LoginState> => {
    const values = { login: String(form.get('login')).trim(), password: String(form.get('password')) };
    const companyId = form.get('companyId');
    try {
      await login(values.login, values.password, companyId ? Number(companyId) : undefined);
      return { error: null, companies: [], ...values };   // the user is set: <Navigate> below takes over
    } catch (e) {
      const companies = e instanceof ApiError && e.body.code === 'AMBIGUOUS_LOGIN'
        ? (e.body.data.companies as CompanyChoice[]) : [];
      return { error: userMessage(e), companies, ...values };
    }
  }, { error: null, companies: [], login: '', password: '' });

  if (user) return <Navigate to={homeOf(user)} replace />;

  return (
    <Box sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center', bgcolor: 'background.default', p: 2 }}>
      <Card sx={{ width: '100%', maxWidth: 420 }} variant="outlined">
        <CardContent>
          <Stack spacing={2} component="form" action={submit}>
            <Box>
              <Typography variant="h5">CineRent</Typography>
              <Typography variant="body2" color="text.secondary">
                System dla wypożyczalni filmów – zaloguj się
              </Typography>
            </Box>
            {state.error && <Alert severity="error">{state.error}</Alert>}
            <TextField name="login" label="E-mail" type="email" autoComplete="username" autoFocus required
              defaultValue={state.login} />
            <TextField name="password" label="Hasło" type="password" autoComplete="current-password" required
              defaultValue={state.password} />
            {state.companies.length > 0 && (
              <TextField name="companyId" select label="Firma" defaultValue="" required>
                {state.companies.map((c) => (
                  <MenuItem key={c.companyId} value={String(c.companyId)}>{c.companyName}</MenuItem>
                ))}
              </TextField>
            )}
            <Button type="submit" variant="contained" size="large" loading={pending}>Zaloguj</Button>
            <Typography variant="caption" color="text.secondary">
              Konta demonstracyjne (hasło Cinerent2026!): lada.centrum@kadr.pl, kierownik.centrum@kadr.pl,
              admin@kadr.pl, lada@filmoteka.pl, operator@cinerent.pl
            </Typography>
          </Stack>
        </CardContent>
      </Card>
    </Box>
  );
}
