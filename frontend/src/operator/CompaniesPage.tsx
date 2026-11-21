import {
  Alert, Paper, Stack, Table, TableBody, TableCell, TableHead, TableRow, Typography,
} from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { api } from '../shared/api';
import { userMessage } from '../shared/errors';
import { formatDate } from '../shared/format';
import type { CompanyView } from '../shared/types';

/** Platform operator: tenant companies and their limits (FR-31). */
export function CompaniesPage() {
  const query = useQuery({ queryKey: ['companies'], queryFn: () => api<CompanyView[]>('/api/platform/companies') });
  return (
    <Stack spacing={2}>
      <Typography variant="h5">Firmy na platformie</Typography>
      {query.isError && <Alert severity="error">{userMessage(query.error)}</Alert>}
      <Paper variant="outlined">
        <Table size="small">
          <TableHead>
            <TableRow>
              <TableCell>Firma</TableCell>
              <TableCell>NIP</TableCell>
              <TableCell>Model wdrożenia</TableCell>
              <TableCell align="right">Limit wypożyczeń</TableCell>
              <TableCell align="right">Limit rezerwacji</TableCell>
              <TableCell>Od</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {query.data?.map((c) => (
              <TableRow key={c.companyId}>
                <TableCell>{c.name}</TableCell>
                <TableCell>{c.taxId}</TableCell>
                <TableCell>{c.deploymentModel}</TableCell>
                <TableCell align="right">{c.rentalLimit}</TableCell>
                <TableCell align="right">{c.reservationLimit}</TableCell>
                <TableCell>{formatDate(c.createdOn)}</TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </Paper>
    </Stack>
  );
}
