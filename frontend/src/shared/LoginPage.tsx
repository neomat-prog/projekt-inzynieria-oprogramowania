import { useState } from 'react';
import {
  Alert, Box, Button, Card, CardContent, MenuItem, Stack, TextField, Typography,
} from '@mui/material';
import { useForm } from 'react-hook-form';
import { Navigate, useNavigate } from 'react-router-dom';
import { homeOf, useAuth } from './auth';
import { ApiError, userMessage } from './errors';

interface FormValues {
  login: string;
  password: string;
  companyId: string;
}

interface CompanyChoice {
  companyId: number;
  companyName: string;
}

export function LoginPage() {
  const { user, login } = useAuth();
  const navigate = useNavigate();
  const [error, setError] = useState<string | null>(null);
  const [companies, setCompanies] = useState<CompanyChoice[]>([]);
  const { register, handleSubmit, formState } = useForm<FormValues>({
    defaultValues: { login: '', password: '', companyId: '' },
  });

  if (user) return <Navigate to={homeOf(user)} replace />;

  const onSubmit = async (values: FormValues) => {
    setError(null);
    try {
      const u = await login(values.login.trim(), values.password,
        values.companyId ? Number(values.companyId) : undefined);
      navigate(homeOf(u), { replace: true });
    } catch (e) {
      if (e instanceof ApiError && e.body.code === 'AMBIGUOUS_LOGIN') {
        setCompanies((e.body.data.companies as CompanyChoice[]) ?? []);
      }
      setError(userMessage(e));
    }
  };

  return (
    <Box sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center', bgcolor: 'background.default', p: 2 }}>
      <Card sx={{ width: '100%', maxWidth: 420 }} variant="outlined">
        <CardContent>
          <Stack spacing={2} component="form" onSubmit={handleSubmit(onSubmit)} noValidate>
            <Box>
              <Typography variant="h5">CineRent</Typography>
              <Typography variant="body2" color="text.secondary">
                System dla wypożyczalni filmów – zaloguj się
              </Typography>
            </Box>
            {error && <Alert severity="error">{error}</Alert>}
            <TextField
              label="E-mail"
              type="email"
              autoComplete="username"
              autoFocus
              {...register('login', { required: true })}
            />
            <TextField
              label="Hasło"
              type="password"
              autoComplete="current-password"
              {...register('password', { required: true })}
            />
            {companies.length > 0 && (
              <TextField select label="Firma" defaultValue="" {...register('companyId', { required: true })}>
                {companies.map((c) => (
                  <MenuItem key={c.companyId} value={String(c.companyId)}>{c.companyName}</MenuItem>
                ))}
              </TextField>
            )}
            <Button type="submit" variant="contained" size="large" disabled={formState.isSubmitting}>
              Zaloguj
            </Button>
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
