import { useState } from 'react';
import { Box, Tab, Tabs, Typography } from '@mui/material';
import { CheckInPanel } from './CheckInPanel';
import { CheckOutPanel } from './CheckOutPanel';
import { OverduePanel } from './OverduePanel';

/** Counter panel, version 1 (IP report, increment 1). */
export function CounterPage() {
  const [tab, setTab] = useState(0);
  return (
    <Box>
      <Typography variant="h5" sx={{ mb: 1 }}>Lada</Typography>
      <Tabs value={tab} onChange={(_, v: number) => setTab(v)} sx={{ mb: 2 }}>
        <Tab label="Wydanie" />
        <Tab label="Zwrot" />
        <Tab label="Zaległości" />
      </Tabs>
      {tab === 0 && <CheckOutPanel />}
      {tab === 1 && <CheckInPanel />}
      {tab === 2 && <OverduePanel />}
    </Box>
  );
}
