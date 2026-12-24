import { useState } from 'react';
import type { FormEvent } from 'react';
import {
  Alert, Autocomplete, Button, MenuItem, Paper, Stack, Table, TableBody, TableCell, TableHead, TableRow,
  TextField, Typography,
} from '@mui/material';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api, post } from '../shared/api';
import { userMessage } from '../shared/errors';
import { COPY_STATUS, FORMAT_NAMES } from '../shared/format';
import type { InventoryCopy, InventoryStore, MovieSummary } from '../shared/types';

/** FR-07: copies of the company, purchase of a new copy and moving a copy to another store. */
export function CopiesPanel() {
  const queryClient = useQueryClient();
  const [storeId, setStoreId] = useState('');
  const [q, setQ] = useState('');
  const [movieQuery, setMovieQuery] = useState('');
  const [movie, setMovie] = useState<MovieSummary | null>(null);
  const [copy, setCopy] = useState({ barcode: '', storeId: '', formatCode: 'DVD', purchasePrice: '' });
  const [move, setMove] = useState({ barcode: '', storeId: '' });

  const stores = useQuery({ queryKey: ['inventory-stores'], queryFn: () => api<InventoryStore[]>('/api/inventory/stores') });
  const params = new URLSearchParams();
  if (storeId) params.set('storeId', storeId);
  if (q.trim()) params.set('q', q.trim());
  const copies = useQuery({
    queryKey: ['inventory-copies', params.toString()],
    queryFn: () => api<InventoryCopy[]>(`/api/inventory/copies?${params}`),
  });
  const movies = useQuery({
    queryKey: ['movies-for-copy', movieQuery],
    queryFn: () => api<MovieSummary[]>(`/api/catalog/movies?q=${encodeURIComponent(movieQuery)}`),
    enabled: movieQuery.trim().length >= 2,
  });

  const refresh = () => queryClient.invalidateQueries({ queryKey: ['inventory-copies'] });
  const add = useMutation({
    mutationFn: () => post<InventoryCopy>('/api/inventory/copies', {
      barcode: copy.barcode.trim().toUpperCase(), movieId: movie?.movieId, storeId: Number(copy.storeId),
      formatCode: copy.formatCode, purchasePrice: copy.purchasePrice ? Number(copy.purchasePrice) : null,
    }),
    onSuccess: () => { setCopy((c) => ({ ...c, barcode: '' })); refresh(); },
  });
  const moveCopy = useMutation({
    mutationFn: () => post<InventoryCopy>(`/api/inventory/copies/${encodeURIComponent(move.barcode.trim().toUpperCase())}/move`,
      { storeId: Number(move.storeId) }),
    onSuccess: () => { setMove({ barcode: '', storeId: '' }); refresh(); },
  });

  const submitAdd = (e: FormEvent) => { e.preventDefault(); add.mutate(); };
  const submitMove = (e: FormEvent) => { e.preventDefault(); moveCopy.mutate(); };
  const storeOptions = (stores.data ?? []).map((s) => <MenuItem key={s.storeId} value={String(s.storeId)}>{s.name}</MenuItem>);

  return (
    <Stack spacing={3}>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={3}>
        <Paper component="form" onSubmit={submitAdd} sx={{ p: 2, flex: 2 }}>
          <Stack spacing={2}>
            <Typography variant="subtitle1">Nowy egzemplarz</Typography>
            {add.isError && <Alert severity="error">{userMessage(add.error)}</Alert>}
            {add.isSuccess && <Alert severity="success">Dodano egzemplarz {add.data.barcode} ({add.data.title})</Alert>}
            <Autocomplete
              options={movies.data ?? []}
              getOptionLabel={(m) => `${m.title} (${m.releaseYear})`}
              filterOptions={(x) => x}
              value={movie}
              onChange={(_, m) => setMovie(m)}
              onInputChange={(_, v) => setMovieQuery(v)}
              renderInput={(p) => <TextField {...p} label="Film" required />}
            />
            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
              <TextField label="Kod kreskowy" required value={copy.barcode} placeholder="KDR10013"
                onChange={(e) => setCopy({ ...copy, barcode: e.target.value })} />
              <TextField select label="Punkt" required value={copy.storeId} sx={{ minWidth: 180 }}
                onChange={(e) => setCopy({ ...copy, storeId: e.target.value })}>{storeOptions}</TextField>
              <TextField select label="Nośnik" value={copy.formatCode} sx={{ minWidth: 120 }}
                onChange={(e) => setCopy({ ...copy, formatCode: e.target.value })}>
                {Object.entries(FORMAT_NAMES).map(([code, name]) => <MenuItem key={code} value={code}>{name}</MenuItem>)}
              </TextField>
              <TextField label="Cena zakupu" type="number" value={copy.purchasePrice}
                onChange={(e) => setCopy({ ...copy, purchasePrice: e.target.value })} />
            </Stack>
            <Button type="submit" variant="contained" disabled={!movie || !copy.storeId || add.isPending}>Dodaj</Button>
          </Stack>
        </Paper>
        <Paper component="form" onSubmit={submitMove} sx={{ p: 2, flex: 1 }}>
          <Stack spacing={2}>
            <Typography variant="subtitle1">Przeniesienie do innego punktu</Typography>
            {moveCopy.isError && <Alert severity="error">{userMessage(moveCopy.error)}</Alert>}
            {moveCopy.isSuccess && <Alert severity="success">{moveCopy.data.barcode} jest teraz w punkcie {moveCopy.data.storeName}</Alert>}
            <TextField label="Kod kreskowy" required value={move.barcode}
              onChange={(e) => setMove({ ...move, barcode: e.target.value })} />
            <TextField select label="Punkt docelowy" required value={move.storeId}
              onChange={(e) => setMove({ ...move, storeId: e.target.value })}>{storeOptions}</TextField>
            <Button type="submit" variant="contained" disabled={!move.barcode || !move.storeId || moveCopy.isPending}>Przenieś</Button>
          </Stack>
        </Paper>
      </Stack>

      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
        <TextField select label="Punkt" value={storeId} onChange={(e) => setStoreId(e.target.value)} sx={{ minWidth: 200 }}>
          <MenuItem value="">Wszystkie</MenuItem>{storeOptions}
        </TextField>
        <TextField label="Tytuł albo kod kreskowy" value={q} onChange={(e) => setQ(e.target.value)} sx={{ minWidth: 260 }} />
      </Stack>
      {copies.isError && <Alert severity="error">{userMessage(copies.error)}</Alert>}
      <Table size="small">
        <TableHead>
          <TableRow>
            <TableCell>Kod</TableCell>
            <TableCell>Film</TableCell>
            <TableCell>Nośnik</TableCell>
            <TableCell>Punkt</TableCell>
            <TableCell>Status</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {(copies.data ?? []).map((c) => (
            <TableRow key={c.copyId}>
              <TableCell>{c.barcode}</TableCell>
              <TableCell>{c.title}</TableCell>
              <TableCell>{FORMAT_NAMES[c.formatCode] ?? c.formatCode}</TableCell>
              <TableCell>{c.storeName}</TableCell>
              <TableCell>{COPY_STATUS[c.status] ?? c.status}</TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </Stack>
  );
}
