import { Alert, Box, Button, Chip, Stack, Typography } from '@mui/material';
import type { CustomerDetails, PaymentMethod } from '../shared/types';
import { formatDate, formatMoney, FORMAT_NAMES } from '../shared/format';

interface Props {
  details: CustomerDetails;
  onPayLateFees: (method: PaymentMethod) => void;
  paying: boolean;
}

/** Step 1 of UC-02: who the customer is and what can block the check-out. */
export function CustomerCard({ details, onPayLateFees, paying }: Props) {
  const c = details.customer;
  return (
    <Box sx={{ p: 2, border: 1, borderColor: 'divider', borderRadius: 2, bgcolor: 'background.paper' }}>
      <Stack direction="row" spacing={2} sx={{ alignItems: 'baseline', flexWrap: 'wrap' }}>
        <Typography variant="h6">{c.firstName} {c.lastName}</Typography>
        <Typography variant="body2" color="text.secondary">karta {c.cardNo}</Typography>
        <Typography variant="body2" color="text.secondary">{c.age} lat</Typography>
        {c.phoneNumber && <Typography variant="body2" color="text.secondary">tel. {c.phoneNumber}</Typography>}
        <Box sx={{ flexGrow: 1 }} />
        <Chip size="small" label={`Wypożyczone: ${c.openItems}`} />
        {c.blocked && <Chip size="small" color="error" label="Zablokowany" />}
      </Stack>

      {c.unpaidLateFees > 0 && (
        <Alert
          severity="warning"
          sx={{ mt: 1.5 }}
          action={(
            <Stack direction="row" spacing={1}>
              <Button size="small" disabled={paying} onClick={() => onPayLateFees('CASH')}>Gotówka</Button>
              <Button size="small" disabled={paying} onClick={() => onPayLateFees('CARD')}>Karta</Button>
            </Stack>
          )}
        >
          Nieopłacona kara: {formatMoney(c.unpaidLateFees)}. Wydanie będzie możliwe po wpłacie.
        </Alert>
      )}

      {details.readyReservations.length > 0 && (
        <Alert severity="info" sx={{ mt: 1.5 }}>
          Rezerwacje do odbioru:{' '}
          {details.readyReservations.map((r) => (
            <span key={r.reservationId}>
              <b>{r.title}</b> ({r.barcode}, {r.storeName}){' '}
            </span>
          ))}
        </Alert>
      )}

      {details.openItems.length > 0 && (
        <Box sx={{ mt: 1.5 }}>
          <Typography variant="caption" color="text.secondary">Filmy u klienta</Typography>
          {details.openItems.map((i) => (
            <Typography key={`${i.rentalId}-${i.copy.id}`} variant="body2">
              {i.title} · {FORMAT_NAMES[i.formatCode] ?? i.formatCode} · zwrot do {formatDate(i.dueDate)}
            </Typography>
          ))}
        </Box>
      )}
    </Box>
  );
}
