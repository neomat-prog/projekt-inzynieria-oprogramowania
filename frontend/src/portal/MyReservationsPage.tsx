import {
  Alert, Button, Chip, CircularProgress, Stack, Table, TableBody, TableCell, TableHead, TableRow, Typography,
} from '@mui/material';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api, post } from '../shared/api';
import { userMessage } from '../shared/errors';
import { formatDateTime, FORMAT_NAMES } from '../shared/format';
import type { ReservationView } from '../shared/types';

const STATUS: Record<string, { label: string; color: 'success' | 'warning' | 'default' }> = {
  READY: { label: 'Do odbioru', color: 'success' },
  PENDING: { label: 'W kolejce', color: 'warning' },
  COLLECTED: { label: 'Odebrana', color: 'default' },
  CANCELLED: { label: 'Anulowana', color: 'default' },
  EXPIRED: { label: 'Wygasła', color: 'default' },
};

/** FR-17 to FR-20 seen by the customer: own reservations, cancelling a waiting or ready one. */
export function MyReservationsPage() {
  const queryClient = useQueryClient();
  const reservations = useQuery({
    queryKey: ['my-reservations'],
    queryFn: () => api<ReservationView[]>('/api/reservations'),
  });
  const cancel = useMutation({
    mutationFn: (id: number) => post<ReservationView>(`/api/reservations/${id}/cancel`, {}),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['my-reservations'] }),
  });

  return (
    <Stack spacing={2}>
      <Typography variant="h5">Moje rezerwacje</Typography>
      {cancel.isError && <Alert severity="error">{userMessage(cancel.error)}</Alert>}
      {reservations.isPending && <CircularProgress />}
      {reservations.isError && <Alert severity="error">{userMessage(reservations.error)}</Alert>}
      {reservations.data?.length === 0 && <Alert severity="info">Nie masz rezerwacji.</Alert>}
      {reservations.data && reservations.data.length > 0 && (
        <Table size="small">
          <TableHead>
            <TableRow>
              <TableCell>Film</TableCell>
              <TableCell>Punkt</TableCell>
              <TableCell>Nośnik</TableCell>
              <TableCell>Status</TableCell>
              <TableCell>Odbiór do</TableCell>
              <TableCell />
            </TableRow>
          </TableHead>
          <TableBody>
            {reservations.data.map((r) => (
              <TableRow key={r.reservationId}>
                <TableCell>{r.title}</TableCell>
                <TableCell>{r.storeName}</TableCell>
                <TableCell>{r.formatCode ? FORMAT_NAMES[r.formatCode] ?? r.formatCode : 'Dowolny'}</TableCell>
                <TableCell>
                  <Chip size="small" label={STATUS[r.status]?.label ?? r.status} color={STATUS[r.status]?.color ?? 'default'} />
                </TableCell>
                <TableCell>{r.expiresAt ? formatDateTime(r.expiresAt) : ''}</TableCell>
                <TableCell align="right">
                  {(r.status === 'READY' || r.status === 'PENDING') && (
                    <Button size="small" color="error" disabled={cancel.isPending}
                      onClick={() => cancel.mutate(r.reservationId)}>Anuluj</Button>
                  )}
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}
    </Stack>
  );
}
