import { useEffect, useRef, useState } from 'react';
import { Alert, Button, Card, CardContent, CircularProgress, Stack, Typography } from '@mui/material';
import { Link as RouterLink, useSearchParams } from 'react-router';
import { api } from '../shared/api';
import { ApiError, userMessage } from '../shared/errors';

/** FR-10: the link from the activation e-mail confirms the address of the account. */
export function ActivatePage() {
  const [params] = useSearchParams();
  const [state, setState] = useState<'sending' | 'done' | string>('sending');
  const sent = useRef(false);

  useEffect(() => {
    if (sent.current) return;   // StrictMode runs effects twice in development
    sent.current = true;
    api<void>('/api/auth/activate', { method: 'POST', body: JSON.stringify({ token: params.get('token') ?? '' }) })
      .then(() => setState('done'))
      .catch((e: unknown) => setState(e instanceof ApiError && e.body.code === 'VALIDATION'
        ? 'Link aktywacyjny jest nieprawidłowy albo wygasł (jest ważny 48 godzin). Skontaktuj się z punktem wypożyczalni.'
        : userMessage(e)));
  }, [params]);

  return (
    <Card sx={{ maxWidth: 480, mx: 'auto' }}>
      <CardContent>
        <Stack spacing={2}>
          <Typography variant="h5">Aktywacja konta</Typography>
          {state === 'sending' && <CircularProgress />}
          {state === 'done' && <Alert severity="success">Konto jest aktywne. Możesz się zalogować.</Alert>}
          {state !== 'sending' && state !== 'done' && <Alert severity="error">{state}</Alert>}
          <Button component={RouterLink} to="/login" variant="contained">Przejdź do logowania</Button>
        </Stack>
      </CardContent>
    </Card>
  );
}
