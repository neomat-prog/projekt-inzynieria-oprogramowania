import { useState } from 'react';
import {
  Alert, MenuItem, Paper, Stack, Table, TableBody, TableCell, TableHead, TableRow, TextField, Typography,
} from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { api } from '../shared/api';
import { useAuth } from '../shared/auth';
import { userMessage } from '../shared/errors';
import { formatDate, formatMoney, FORMAT_NAMES } from '../shared/format';
import type { OverdueItem } from '../shared/types';

/** Items after the due date – the list the store calls customers from. */
export function OverduePanel() {
  const { user } = useAuth();
  const [scope, setScope] = useState<'store' | 'all'>('store');
  const storeId = scope === 'store' ? user?.storeId : null;
  const query = useQuery({
    queryKey: ['overdue', storeId],
    queryFn: () => api<OverdueItem[]>(`/api/overdue${storeId ? `?storeId=${storeId}` : ''}`),
  });

  return (
    <Stack spacing={2}>
      <Stack direction="row" spacing={2} sx={{ alignItems: 'center' }}>
        <TextField select label="Zakres" value={scope} onChange={(e) => setScope(e.target.value as 'store' | 'all')}
          sx={{ minWidth: 220 }}>
          <MenuItem value="store">Mój punkt ({user?.storeName})</MenuItem>
          <MenuItem value="all">Wszystkie punkty firmy</MenuItem>
        </TextField>
        {query.data && (
          <Typography variant="body2" color="text.secondary">
            {query.data.length} pozycji, naliczone kary {formatMoney(query.data.reduce((s, i) => s + i.lateFeeSoFar, 0))}
          </Typography>
        )}
      </Stack>
      {query.isError && <Alert severity="error">{userMessage(query.error)}</Alert>}
      <Paper variant="outlined">
        <Table size="small">
          <TableHead>
            <TableRow>
              <TableCell>Klient</TableCell>
              <TableCell>Telefon</TableCell>
              <TableCell>Film</TableCell>
              <TableCell>Termin</TableCell>
              <TableCell align="right">Dni</TableCell>
              <TableCell align="right">Kara do dziś</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {query.data?.map((i) => (
              <TableRow key={`${i.rentalId}-${i.barcode}`}>
                <TableCell>{i.customerName}<br /><Typography variant="caption">{i.cardNo}</Typography></TableCell>
                <TableCell>{i.phoneNumber ?? '–'}</TableCell>
                <TableCell>{i.title} · {FORMAT_NAMES[i.formatCode] ?? i.formatCode}<br />
                  <Typography variant="caption">{i.barcode}</Typography></TableCell>
                <TableCell>{formatDate(i.dueDate)}</TableCell>
                <TableCell align="right">{i.daysOverdue}</TableCell>
                <TableCell align="right">{formatMoney(i.lateFeeSoFar)}</TableCell>
              </TableRow>
            ))}
            {query.data?.length === 0 && (
              <TableRow><TableCell colSpan={6}>Brak zaległości</TableCell></TableRow>
            )}
          </TableBody>
        </Table>
      </Paper>
    </Stack>
  );
}
