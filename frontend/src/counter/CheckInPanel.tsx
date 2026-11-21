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
  const [code, setCode] = useState('');
  const [damaged, setDamaged] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [returns, setReturns] = useState<CheckInResponse[]>([]);
  const [paid, setPaid] = useState<number[]>([]);

  const checkIn = useMutation({
    mutationFn: (barcode: string) => post<CheckInResponse>('/api/returns', { barcode, damaged }),
    onSuccess: (data) => {
      setReturns((r) => [data, ...r]);
      setError(null);
      setCode('');
      setDamaged(false);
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
        <Stack direction="row" spacing={2} alignItems="center" component="form" flexWrap="wrap"
          onSubmit={(e) => { e.preventDefault(); if (code.trim()) checkIn.mutate(code.trim().toUpperCase()); }}>
          <TextField
            label="Kod zwracanego egzemplarza"
            value={code}
            onChange={(e) => setCode(e.target.value)}
            autoFocus
            inputProps={{ 'aria-label': 'Kod zwracanego egzemplarza' }}
          />
          <FormControlLabel
            control={<Checkbox checked={damaged} onChange={(e) => setDamaged(e.target.checked)} />}
            label="Nośnik uszkodzony"
          />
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
                      <Stack direction="row" spacing={0.5} justifyContent="flex-end">
                        <Button size="small" onClick={() => payLateFee.mutate({ customerId: r.item.customerId, method: 'CASH' })}>Gotówka</Button>
                        <Button size="small" onClick={() => payLateFee.mutate({ customerId: r.item.customerId, method: 'CARD' })}>Karta</Button>
                      </Stack>
                    )}
                    {paid.includes(r.item.customerId) && <Typography variant="caption" color="success.main">opłacono</Typography>}
                  </TableCell>
                  <TableCell>
                    {r.copyStatus === 'RESERVED'
                      ? <b>Odłóż na półkę rezerwacji</b>
                      : COPY_STATUS[r.copyStatus]}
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
