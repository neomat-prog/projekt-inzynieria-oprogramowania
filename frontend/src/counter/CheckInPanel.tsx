import { useState } from 'react';
import {
  Alert, Button, Checkbox, FormControlLabel, Paper, Stack, Table, TableBody, TableCell,
  TableHead, TableRow, TextField, Typography,
} from '@mui/material';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { post } from '../shared/api';
import { userMessage } from '../shared/errors';
import { COPY_STATUS, formatDate, formatMoney } from '../shared/format';
import type { CheckInResponse, PaymentMethod } from '../shared/types';

/** UC-03: return in any store of the company, late fee by RB-05. */
export function CheckInPanel() {
  const queryClient = useQueryClient();
  const [error, setError] = useState<string | null>(null);
  const [returns, setReturns] = useState<CheckInResponse[]>([]);
  const [paid, setPaid] = useState<number[]>([]);

  const checkIn = useMutation({
    mutationFn: (request: { barcode: string; damaged: boolean }) => post<CheckInResponse>('/api/returns', request),
    onSuccess: (data) => {
      setReturns((r) => [data, ...r]);
      setError(null);
      queryClient.invalidateQueries({ queryKey: ['overdue'] });
    },
    onError: (e) => setError(userMessage(e)),
  });

  const payLateFee = useMutation({
    mutationFn: ({ customerId, method }: { customerId: number; method: PaymentMethod }) =>
      post('/api/payments/late-fees', { customerId, method }),
    onSuccess: (_, v) => setPaid((p) => [...p, v.customerId]),
    onError: (e) => setError(userMessage(e)),
  });

  return (
    <Stack spacing={2}>
      {error && <Alert severity="error" onClose={() => setError(null)}>{error}</Alert>}
      <Paper variant="outlined" sx={{ p: 2 }}>
        {/* the form action resets the code and the checkbox for the next return */}
        <Stack direction="row" spacing={2} sx={{ alignItems: 'center', flexWrap: 'wrap' }} component="form"
          action={(form: FormData) => checkIn.mutate({
            barcode: String(form.get('code')).trim().toUpperCase(),
            damaged: form.get('damaged') === 'on',
          })}>
          <TextField name="code" label="Kod zwracanego egzemplarza" required autoFocus />
          <FormControlLabel control={<Checkbox name="damaged" />} label="Nośnik uszkodzony" />
          <Button type="submit" variant="contained" disabled={checkIn.isPending}>Przyjmij zwrot</Button>
        </Stack>
      </Paper>

      {returns.length > 0 && (
        <Paper variant="outlined">
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Film</TableCell>
                <TableCell>Klient</TableCell>
                <TableCell>Termin</TableCell>
                <TableCell align="right">Dni po terminie</TableCell>
                <TableCell align="right">Kara</TableCell>
                <TableCell>Egzemplarz</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {returns.map((r) => (
                <TableRow key={`${r.item.rentalId}-${r.item.copy.id}`}>
                  <TableCell>{r.item.title}<br /><Typography variant="caption">{r.item.copy.barcode}</Typography></TableCell>
                  <TableCell>{r.item.customerName}<br /><Typography variant="caption">{r.item.customerCardNo}</Typography></TableCell>
                  <TableCell>{formatDate(r.item.dueDate)}</TableCell>
                  <TableCell align="right">{r.item.daysLate ?? 0}</TableCell>
                  <TableCell align="right">
                    {formatMoney(r.lateFee)}
                    {r.lateFee > 0 && !paid.includes(r.item.customerId) && (
                      <Stack direction="row" spacing={0.5} sx={{ justifyContent: 'flex-end' }}>
                        <Button size="small" onClick={() => payLateFee.mutate({ customerId: r.item.customerId, method: 'CASH' })}>Gotówka</Button>
                        <Button size="small" onClick={() => payLateFee.mutate({ customerId: r.item.customerId, method: 'CARD' })}>Karta</Button>
                      </Stack>
                    )}
                    {paid.includes(r.item.customerId) && <Typography variant="caption" color="success.main">opłacono</Typography>}
                  </TableCell>
                  <TableCell>
                    {r.item.copy.status === 'RESERVED'
                      ? <b>Odłóż na półkę rezerwacji</b>
                      : COPY_STATUS[r.item.copy.status]}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </Paper>
      )}
    </Stack>
  );
}
