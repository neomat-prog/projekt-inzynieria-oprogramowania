import { Alert, Stack, Typography } from '@mui/material';

/**
 * Administration panel – price lists, inventory, employees and reports are
 * delivered in increments 2 and 3 (IP report, section 9, release plan).
 */
export function AdminPage() {
  return (
    <Stack spacing={2}>
      <Typography variant="h5">Administracja</Typography>
      <Alert severity="info">
        Cenniki, inwentarz, pracownicy i raporty są zaplanowane w przyrostach 2 i 3.
        Przyrost 1 obejmuje logowanie, wydanie i zwrot przy ladzie, zaległości oraz katalog.
      </Alert>
    </Stack>
  );
}
