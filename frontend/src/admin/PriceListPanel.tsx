import { useState } from 'react';
import type { FormEvent } from 'react';
import {
  Alert, Button, Checkbox, FormControlLabel, MenuItem, Paper, Stack, Table, TableBody, TableCell, TableHead,
  TableRow, TextField, Typography,
} from '@mui/material';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api, post } from '../shared/api';
import { userMessage } from '../shared/errors';
import { formatDate, formatMoney, FORMAT_NAMES } from '../shared/format';
import type { PriceVersion } from '../shared/types';

const today = () => new Date().toISOString().slice(0, 10);

/** FR-08, RB-10: the price list is versioned in time; a new version starts on a date, the old ones stay. */
export function PriceListPanel() {
  const queryClient = useQueryClient();
  const [form, setForm] = useState({
    formatCode: 'DVD', newRelease: false, validFrom: today(), dailyRate: '', dailyLateFee: '', rentalDays: '7',
  });
  const prices = useQuery({ queryKey: ['price-list'], queryFn: () => api<PriceVersion[]>('/api/inventory/price-list') });
  const add = useMutation({
    mutationFn: () => post<{ priceListId: number }>('/api/inventory/price-list', {
      ...form, dailyRate: Number(form.dailyRate), dailyLateFee: Number(form.dailyLateFee), rentalDays: Number(form.rentalDays),
    }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['price-list'] }),
  });
  const submit = (e: FormEvent) => { e.preventDefault(); add.mutate(); };

  return (
    <Stack spacing={3}>
      <Paper component="form" onSubmit={submit} sx={{ p: 2 }}>
        <Stack spacing={2}>
          <Typography variant="subtitle1">Nowa wersja cennika</Typography>
          {add.isError && <Alert severity="error">{userMessage(add.error)}</Alert>}
          {add.isSuccess && <Alert severity="success">Cennik zapisany. Wypożyczenia sprzed tej daty zachowują dawne stawki.</Alert>}
          <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ alignItems: { md: 'center' } }}>
            <TextField select label="Nośnik" value={form.formatCode} sx={{ minWidth: 120 }}
              onChange={(e) => setForm({ ...form, formatCode: e.target.value })}>
              {Object.entries(FORMAT_NAMES).map(([code, name]) => <MenuItem key={code} value={code}>{name}</MenuItem>)}
            </TextField>
            <FormControlLabel label="Nowość" control={<Checkbox checked={form.newRelease}
              onChange={(e) => setForm({ ...form, newRelease: e.target.checked, rentalDays: e.target.checked ? '2' : '7' })} />} />
            <TextField label="Obowiązuje od" type="date" value={form.validFrom} required
              onChange={(e) => setForm({ ...form, validFrom: e.target.value })} slotProps={{ inputLabel: { shrink: true } }} />
            <TextField label="Stawka za dobę" type="number" required value={form.dailyRate}
              onChange={(e) => setForm({ ...form, dailyRate: e.target.value })} />
            <TextField label="Kara za dobę" type="number" required value={form.dailyLateFee}
              onChange={(e) => setForm({ ...form, dailyLateFee: e.target.value })} />
            <TextField label="Doby" type="number" required value={form.rentalDays} sx={{ maxWidth: 90 }}
              onChange={(e) => setForm({ ...form, rentalDays: e.target.value })} />
            <Button type="submit" variant="contained" disabled={add.isPending}>Zapisz</Button>
          </Stack>
        </Stack>
      </Paper>
      {prices.isError && <Alert severity="error">{userMessage(prices.error)}</Alert>}
      <Table size="small">
        <TableHead>
          <TableRow>
            <TableCell>Nośnik</TableCell>
            <TableCell>Rodzaj</TableCell>
            <TableCell>Od</TableCell>
            <TableCell>Do</TableCell>
            <TableCell align="right">Stawka</TableCell>
            <TableCell align="right">Kara</TableCell>
            <TableCell align="right">Doby</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {(prices.data ?? []).map((p) => (
            <TableRow key={p.priceListId}>
              <TableCell>{FORMAT_NAMES[p.formatCode] ?? p.formatCode}</TableCell>
              <TableCell>{p.newRelease ? 'Nowość' : 'Pozostałe'}</TableCell>
              <TableCell>{formatDate(p.validFrom)}</TableCell>
              <TableCell>{p.validTo ? formatDate(p.validTo) : 'obecnie'}</TableCell>
              <TableCell align="right">{formatMoney(p.dailyRate)}</TableCell>
              <TableCell align="right">{formatMoney(p.dailyLateFee)}</TableCell>
              <TableCell align="right">{p.rentalDays}</TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </Stack>
  );
}
