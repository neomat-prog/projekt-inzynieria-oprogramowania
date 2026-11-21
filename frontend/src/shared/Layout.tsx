import { AppBar, Box, Button, Container, Stack, Toolbar, Typography } from '@mui/material';
import LogoutIcon from '@mui/icons-material/Logout';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from './auth';
import { ROLE_NAMES } from './format';

export function Layout() {
  const { user, hasRole, logout } = useAuth();
  const navigate = useNavigate();

  const links = [
    hasRole('CLERK') && { to: '/counter', label: 'Lada' },
    user && user.role !== 'PLATFORM_OPERATOR' && { to: '/catalog', label: 'Katalog' },
    hasRole('STORE_MANAGER') && { to: '/admin', label: 'Administracja' },
    hasRole('PLATFORM_OPERATOR') && { to: '/operator', label: 'Firmy' },
  ].filter(Boolean) as { to: string; label: string }[];

  return (
    <Box sx={{ minHeight: '100vh', bgcolor: 'background.default' }}>
      <AppBar position="sticky" color="primary">
        <Toolbar sx={{ gap: 2, flexWrap: 'wrap' }}>
          <Typography variant="h6" component="div" sx={{ letterSpacing: 0.5 }}>
            CineRent
          </Typography>
          <Stack direction="row" spacing={0.5} sx={{ flexGrow: 1 }}>
            {links.map((l) => (
              <Button
                key={l.to}
                component={NavLink}
                to={l.to}
                color="inherit"
                sx={{ '&.active': { bgcolor: 'rgba(255,255,255,0.16)' } }}
              >
                {l.label}
              </Button>
            ))}
          </Stack>
          {user && (
            <Stack direction="row" spacing={2} alignItems="center">
              <Box sx={{ textAlign: 'right', lineHeight: 1.2 }}>
                <Typography variant="body2" sx={{ fontWeight: 600 }}>{user.displayName}</Typography>
                <Typography variant="caption" sx={{ opacity: 0.85 }}>
                  {ROLE_NAMES[user.role]}
                  {user.storeName ? ` · ${user.storeName}` : user.companyName ? ` · ${user.companyName}` : ''}
                </Typography>
              </Box>
              <Button
                color="inherit"
                startIcon={<LogoutIcon />}
                onClick={() => {
                  logout();
                  navigate('/login');
                }}
              >
                Wyloguj
              </Button>
            </Stack>
          )}
        </Toolbar>
      </AppBar>
      <Container maxWidth="lg" sx={{ py: 3 }}>
        <Outlet />
      </Container>
    </Box>
  );
}
