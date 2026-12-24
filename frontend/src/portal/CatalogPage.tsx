import { useState } from 'react';
import {
  Alert, Button, Card, CardActionArea, CardContent, Chip, FormControlLabel, Grid, MenuItem, Stack,
  Switch, TextField, Typography,
} from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { Link as RouterLink, useParams } from 'react-router';
import { useAuth } from '../shared/auth';
import { api } from '../shared/api';
import { userMessage } from '../shared/errors';
import type { Genre, MovieSummary, Store } from '../shared/types';
import { MovieDialog } from './MovieDialog';

/** Indentation of the genre hierarchy (RB-13: GENRE.parent_genre_id). */
function genreOptions(genres: Genre[]): { genre: Genre; depth: number }[] {
  const out: { genre: Genre; depth: number }[] = [];
  const walk = (parent: number | null, depth: number) => {
    genres.filter((g) => g.parentGenreId === parent)
      .sort((a, b) => a.name.localeCompare(b.name, 'pl'))
      .forEach((g) => { out.push({ genre: g, depth }); walk(g.genreId, depth + 1); });
  };
  walk(null, 0);
  return out;
}

/**
 * FR-01..FR-03: catalogue with search and availability. Employees use /api/catalog,
 * the public portal of a company uses /api/public/companies/{id}.
 */
export function CatalogPage() {
  const { companyId } = useParams();
  const { user } = useAuth();
  const basePath = companyId ? `/api/public/companies/${companyId}` : '/api/catalog';
  const [q, setQ] = useState('');
  const [genreId, setGenreId] = useState('');
  const [storeId, setStoreId] = useState('');
  const [available, setAvailable] = useState(false);
  const [selected, setSelected] = useState<number | null>(null);

  const params = new URLSearchParams();
  if (q.trim().length >= 2) params.set('q', q.trim());
  if (genreId) params.set('genreId', genreId);
  if (storeId) params.set('storeId', storeId);
  if (available) params.set('available', 'true');

  const genres = useQuery({ queryKey: ['genres', basePath], queryFn: () => api<Genre[]>(`${basePath}/genres`) });
  const stores = useQuery({ queryKey: ['stores', basePath], queryFn: () => api<Store[]>(`${basePath}/stores`) });
  const movies = useQuery({
    queryKey: ['movies', basePath, params.toString()],
    queryFn: () => api<MovieSummary[]>(`${basePath}/movies?${params}`),
  });

  return (
    <Stack spacing={2}>
      <Stack direction="row" spacing={2} sx={{ alignItems: 'center' }}>
        <Typography variant="h5" sx={{ flexGrow: 1 }}>Katalog filmów</Typography>
        {companyId && !user && (
          <>
            <Button component={RouterLink} to="/login">Zaloguj</Button>
            <Button component={RouterLink} to={`/portal/${companyId}/register`} variant="contained">Załóż konto</Button>
          </>
        )}
      </Stack>
      {companyId && user?.role === 'CUSTOMER' && (
        <Alert severity="info">Kliknij film, żeby zarezerwować egzemplarz w wybranym punkcie.</Alert>
      )}
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ alignItems: { md: 'center' } }}>
        <TextField label="Tytuł, reżyser lub aktor" value={q} onChange={(e) => setQ(e.target.value)}
          sx={{ minWidth: 280 }} />
        <TextField select label="Gatunek" value={genreId} onChange={(e) => setGenreId(e.target.value)}
          sx={{ minWidth: 200 }}>
          <MenuItem value="">Wszystkie</MenuItem>
          {genreOptions(genres.data ?? []).map(({ genre, depth }) => (
            <MenuItem key={genre.genreId} value={String(genre.genreId)} sx={{ pl: 2 + depth * 2 }}>
              {genre.name}
            </MenuItem>
          ))}
        </TextField>
        <TextField select label="Punkt" value={storeId} onChange={(e) => setStoreId(e.target.value)}
          sx={{ minWidth: 200 }}>
          <MenuItem value="">Wszystkie</MenuItem>
          {stores.data?.map((s) => (
            <MenuItem key={s.storeId} value={String(s.storeId)}>{s.name}</MenuItem>
          ))}
        </TextField>
        <FormControlLabel control={<Switch checked={available} onChange={(e) => setAvailable(e.target.checked)} />}
          label="Tylko dostępne" />
      </Stack>

      {movies.isError && <Alert severity="error">{userMessage(movies.error)}</Alert>}

      <Grid container spacing={2}>
        {movies.data?.map((m) => (
          <Grid key={m.movieId} size={{ xs: 12, sm: 6, md: 4, lg: 3 }}>
            <Card variant="outlined" sx={{ height: '100%' }}>
              <CardActionArea onClick={() => setSelected(m.movieId)} sx={{ height: '100%', alignItems: 'flex-start' }}>
                <CardContent>
                  <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>{m.title}</Typography>
                  <Typography variant="body2" color="text.secondary">
                    {m.releaseYear} · {m.runtimeMin} min · od {m.ageRating} lat
                  </Typography>
                  {m.directors && <Typography variant="body2">reż. {m.directors}</Typography>}
                  <Stack direction="row" spacing={1} sx={{ mt: 1, flexWrap: 'wrap' }} useFlexGap>
                    {m.newRelease && <Chip size="small" color="secondary" label="Nowość" />}
                    <Chip size="small" color={m.availableCopies > 0 ? 'success' : 'default'}
                      label={m.availableCopies > 0 ? `Dostępne: ${m.availableCopies}` : 'Brak wolnych'} />
                  </Stack>
                </CardContent>
              </CardActionArea>
            </Card>
          </Grid>
        ))}
      </Grid>
      {movies.data?.length === 0 && <Typography color="text.secondary">Nie znaleziono filmów.</Typography>}

      <MovieDialog movieId={selected} basePath={basePath} onClose={() => setSelected(null)} />
    </Stack>
  );
}
