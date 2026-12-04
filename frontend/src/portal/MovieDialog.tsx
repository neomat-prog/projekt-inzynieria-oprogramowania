import {
  Alert, Box, Chip, CircularProgress, Dialog, DialogContent, DialogTitle, Stack, Table, TableBody,
  TableCell, TableHead, TableRow, Typography,
} from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { api } from '../shared/api';
import { userMessage } from '../shared/errors';
import { FORMAT_NAMES } from '../shared/format';
import type { MovieDetails } from '../shared/types';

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
            <Box>
              <Typography variant="subtitle2" gutterBottom>Dostępność w punktach</Typography>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Punkt</TableCell>
                    <TableCell>Nośnik</TableCell>
                    <TableCell align="right">Wolne / wszystkie</TableCell>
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
                    </TableRow>
                  ))}
                  {d.availability.length === 0 && (
                    <TableRow><TableCell colSpan={3}>Brak egzemplarzy</TableCell></TableRow>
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
