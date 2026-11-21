import { useRef, useState } from 'react';
import {
  Alert, Box, Button, Chip, FormControlLabel, Paper, Radio, RadioGroup, Stack,
  Table, TableBody, TableCell, TableHead, TableRow, TextField, Typography,
} from '@mui/material';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { api, post } from '../shared/api';
import { userMessage } from '../shared/errors';
import { formatDate, formatMoney, FORMAT_NAMES } from '../shared/format';
import { addCodes } from '../shared/scanner';
import type { CheckOutResponse, CustomerDetails, PaymentMethod } from '../shared/types';
import { CustomerCard } from './CustomerCard';

type Payment = PaymentMethod | 'NONE';

/** UC-02: check-out at the counter, operated with a barcode scanner. */
export function CheckOutPanel() {
  const queryClient = useQueryClient();
  const [card, setCard] = useState('');
  const [customer, setCustomer] = useState<CustomerDetails | null>(null);
  const [codes, setCodes] = useState<string[]>([]);
  const [scan, setScan] = useState('');
  const [payment, setPayment] = useState<Payment>('CASH');
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<CheckOutResponse | null>(null);
  const scanRef = useRef<HTMLInputElement>(null);

  const findCustomer = useMutation({
    mutationFn: (cardNo: string) =>
      api<CustomerDetails>(`/api/customers/by-card/${encodeURIComponent(cardNo.trim().toUpperCase())}`),
    onSuccess: (data) => {
      setCustomer(data);
      setError(null);
      setTimeout(() => scanRef.current?.focus(), 0);
    },
    onError: (e) => setError(userMessage(e)),
  });

  const payLateFees = useMutation({
    mutationFn: (method: PaymentMethod) =>
      post('/api/payments/late-fees', { customerId: customer!.customer.customerId, method }),
    onSuccess: () => findCustomer.mutate(customer!.customer.cardNo),
    onError: (e) => setError(userMessage(e)),
  });

  const checkOut = useMutation({
    mutationFn: () => post<CheckOutResponse>('/api/rentals', {
      customerId: customer!.customer.customerId,
      barcodes: codes,
      paymentMethod: payment === 'NONE' ? null : payment,
    }),
    onSuccess: (data) => {
      setResult(data);
      setError(null);
      queryClient.invalidateQueries({ queryKey: ['overdue'] });
    },
    onError: (e) => setError(userMessage(e)),
  });

  const reset = () => {
    setCard('');
    setCustomer(null);
    setCodes([]);
    setScan('');
    setResult(null);
    setError(null);
  };

  if (result) {
    return (
      <Paper variant="outlined" sx={{ p: 2 }}>
        <Stack spacing={2}>
          <Alert severity="success">
            Wydano {result.items.length} {result.items.length === 1 ? 'film' : 'filmy'} – wypożyczenie nr {result.rental.id}.
            {' '}Do zapłaty {formatMoney(result.rental.amountDue)}, zapłacono {formatMoney(result.amountPaid)}.
          </Alert>
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Film</TableCell>
                <TableCell>Nośnik</TableCell>
                <TableCell>Kod</TableCell>
                <TableCell>Termin zwrotu</TableCell>
                <TableCell align="right">Opłata</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {result.items.map((i) => (
                <TableRow key={i.copy.id}>
                  <TableCell>{i.title}</TableCell>
                  <TableCell>{FORMAT_NAMES[i.formatCode] ?? i.formatCode}</TableCell>
                  <TableCell>{i.copy.barcode}</TableCell>
                  <TableCell><b>{formatDate(i.dueDate)}</b></TableCell>
                  <TableCell align="right">{formatMoney(i.fee)}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
          <Box>
            <Button variant="contained" onClick={reset} autoFocus>Następny klient</Button>
          </Box>
        </Stack>
      </Paper>
    );
  }

  return (
    <Stack spacing={2}>
      {error && <Alert severity="error" onClose={() => setError(null)}>{error}</Alert>}

      <Paper variant="outlined" sx={{ p: 2 }}>
        <Typography variant="subtitle2" gutterBottom>1. Karta klienta</Typography>
        <Stack direction="row" spacing={1} component="form"
          onSubmit={(e) => { e.preventDefault(); if (card.trim()) findCustomer.mutate(card); }}>
          <TextField
            label="Numer karty (zeskanuj)"
            value={card}
            onChange={(e) => setCard(e.target.value)}
            autoFocus
            inputProps={{ 'aria-label': 'Numer karty' }}
          />
          <Button type="submit" variant="outlined" disabled={findCustomer.isPending}>Szukaj</Button>
          {customer && <Button onClick={reset}>Zmień klienta</Button>}
        </Stack>
      </Paper>

      {customer && (
        <>
          <CustomerCard
            details={customer}
            onPayLateFees={(m) => payLateFees.mutate(m)}
            paying={payLateFees.isPending}
          />

          <Paper variant="outlined" sx={{ p: 2 }}>
            <Typography variant="subtitle2" gutterBottom>2. Egzemplarze</Typography>
            <Stack direction="row" spacing={1} component="form"
              onSubmit={(e) => { e.preventDefault(); setCodes((c) => addCodes(c, scan)); setScan(''); }}>
              <TextField
                label="Kod egzemplarza (zeskanuj)"
                value={scan}
                onChange={(e) => setScan(e.target.value)}
                inputRef={scanRef}
                inputProps={{ 'aria-label': 'Kod egzemplarza' }}
              />
              <Button type="submit" variant="outlined">Dodaj</Button>
            </Stack>
            <Stack direction="row" spacing={1} sx={{ mt: 1.5 }} flexWrap="wrap" useFlexGap>
              {codes.map((code) => (
                <Chip
                  key={code}
                  label={code}
                  onDelete={() => setCodes((c) => c.filter((x) => x !== code))}
                />
              ))}
              {codes.length === 0 && (
                <Typography variant="body2" color="text.secondary">Brak zeskanowanych egzemplarzy</Typography>
              )}
            </Stack>
          </Paper>

          <Paper variant="outlined" sx={{ p: 2 }}>
            <Typography variant="subtitle2" gutterBottom>3. Płatność</Typography>
            <RadioGroup row value={payment} onChange={(e) => setPayment(e.target.value as Payment)}>
              <FormControlLabel value="CASH" control={<Radio />} label="Gotówka" />
              <FormControlLabel value="CARD" control={<Radio />} label="Karta" />
              <FormControlLabel value="NONE" control={<Radio />} label="Później" />
            </RadioGroup>
            <Button
              variant="contained"
              size="large"
              sx={{ mt: 1 }}
              disabled={codes.length === 0 || checkOut.isPending}
              onClick={() => checkOut.mutate()}
            >
              Wydaj ({codes.length})
            </Button>
          </Paper>
        </>
      )}
    </Stack>
  );
}
