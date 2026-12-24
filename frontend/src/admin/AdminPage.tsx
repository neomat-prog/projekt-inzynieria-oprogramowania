import { useState } from 'react';
import { Stack, Tab, Tabs, Typography } from '@mui/material';
import { CopiesPanel } from './CopiesPanel';
import { PriceListPanel } from './PriceListPanel';

/** Administration panel of a store manager (process P8): copies and the price list. */
export function AdminPage() {
  const [tab, setTab] = useState(0);
  return (
    <Stack spacing={2}>
      <Typography variant="h5">Administracja</Typography>
      <Tabs value={tab} onChange={(_, v: number) => setTab(v)}>
        <Tab label="Egzemplarze" />
        <Tab label="Cennik" />
      </Tabs>
      {tab === 0 ? <CopiesPanel /> : <PriceListPanel />}
    </Stack>
  );
}
