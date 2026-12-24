import {
  Alert, Box, Button, Chip, CircularProgress, Dialog, DialogContent, DialogTitle, Stack, Table, TableBody,
  TableCell, TableHead, TableRow, Typography,
} from '@mui/material';
import { useMutation, useQuery } from '@tanstack/react-query';
import { api, post } from '../shared/api';
import { useAuth } from '../shared/auth';
import { userMessage } from '../shared/errors';
import { FORMAT_NAMES } from '../shared/format';
import type { Availability, MovieDetails, ReservationView } from '../shared/types';

interface Props {
  movieId: number | null;
  basePath: string;
  onClose: () => void;
}

const ROLE_LABEL: Record<string, string> = { DIRECTOR: 'Reżyseria', ACTOR: 'Obsada', WRITER: 'Scenariusz' };

/** FR-03: movie details with availability in every store of the company. */
export function MovieDialog({ movieId, basePath, onClose }: Props) {
  const query = useQuery({
    queryKey: ['movie', basePath, movieId],
    queryFn: () => api<MovieDetails>(`${basePath}/movies/${movieId}`),
    enabled: movieId !== null,
  });
  const d = query.data;
  const { user } = useAuth();
  const canReserve = user?.role === 'CUSTOMER';
  // FR-17: a free copy is put aside at once (READY), otherwise the customer joins the queue (PENDING)
  const reserve = useMutation({
    mutationFn: (a: Availability) =>
      post<ReservationView>('/api/reservations', { movieId, storeId: a.storeId, formatCode: a.formatCode }),
  });
  const byRole = (role: string) => d?.credits.filter((c) => c.role === role) ?? [];

  return (
    <Dialog open={movieId !== null} onClose={onClose} maxWidth="md" fullWidth>
      <DialogTitle>
        {d ? `${d.movie.title} (${d.movie.releaseYear})` : 'Film'}
      </DialogTitle>
      <DialogContent dividers>
        {query.isPending && <CircularProgress />}
        {query.isError && <Alert severity="error">{userMessage(query.error)}</Alert>}
        {d && (
          <Stack spacing={2}>
            <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap' }} useFlexGap>
              <Chip size="small" label={`${d.movie.runtimeMin} min`} />
              <Chip size="small" label={`od ${d.movie.ageRating} lat`} />
              {d.movie.newRelease && <Chip size="small" color="secondary" label="Nowość" />}
              {d.movie.genres && <Chip size="small" variant="outlined" label={d.movie.genres} />}
            </Stack>
            {d.movie.originalTitle && d.movie.originalTitle !== d.movie.title && (
              <Typography variant="body2" color="text.secondary">Tytuł oryginalny: {d.movie.originalTitle}</Typography>
            )}
            {d.description && <Typography>{d.description}</Typography>}
            {['DIRECTOR', 'ACTOR'].map((role) => byRole(role).length > 0 && (
              <Box key={role}>
                <Typography variant="subtitle2">{ROLE_LABEL[role]}</Typography>
                <Typography variant="body2">
                  {byRole(role).map((c) => c.characterName ? `${c.name} (${c.characterName})` : c.name).join(', ')}
                </Typography>
              </Box>
            ))}
            {reserve.isSuccess && (
              <Alert severity="success">
                {reserve.data.status === 'READY'
                  ? `Egzemplarz czeka na Ciebie w punkcie ${reserve.data.storeName} przez 48 godzin. Szczegóły wysłaliśmy e-mailem.`
                  : `Jesteś w kolejce w punkcie ${reserve.data.storeName}. Napiszemy, gdy film będzie do odbioru.`}
              </Alert>
            )}
            {reserve.isError && <Alert severity="error">{userMessage(reserve.error)}</Alert>}
            <Box>
              <Typography variant="subtitle2" gutterBottom>Dostępność w punktach</Typography>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Punkt</TableCell>
                    <TableCell>Nośnik</TableCell>
                    <TableCell align="right">Wolne / wszystkie</TableCell>
                    {canReserve && <TableCell />}
                  </TableRow>
                </TableHead>
                <TableBody>
                  {d.availability.map((a) => (
                    <TableRow key={`${a.storeId}-${a.formatCode}`}>
                      <TableCell>{a.storeName}</TableCell>
                      <TableCell>{FORMAT_NAMES[a.formatCode] ?? a.formatCode}</TableCell>
                      <TableCell align="right">
                        <Typography component="span" color={a.availableCopies > 0 ? 'success.main' : 'text.secondary'}
                          sx={{ fontWeight: 600 }}>
                          {a.availableCopies}
                        </Typography>{' '}/ {a.totalCopies}
                      </TableCell>
                      {canReserve && (
                        <TableCell align="right">
                          <Button size="small" variant="outlined" disabled={reserve.isPending}
                            onClick={() => reserve.mutate(a)}>
                            {a.availableCopies > 0 ? 'Zarezerwuj' : 'Dołącz do kolejki'}
                          </Button>
                        </TableCell>
                      )}
                    </TableRow>
                  ))}
                  {d.availability.length === 0 && (
                    <TableRow><TableCell colSpan={canReserve ? 4 : 3}>Brak egzemplarzy</TableCell></TableRow>
                  )}
                </TableBody>
              </Table>
            </Box>
          </Stack>
        )}
      </DialogContent>
    </Dialog>
  );
}
