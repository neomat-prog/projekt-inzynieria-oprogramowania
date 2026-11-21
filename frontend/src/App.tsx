import type { ReactNode } from 'react';
import { Box, CircularProgress } from '@mui/material';
import { Navigate, Route, Routes } from 'react-router-dom';
import { AdminPage } from './admin/AdminPage';
import { CounterPage } from './counter/CounterPage';
import { CompaniesPage } from './operator/CompaniesPage';
import { CatalogPage } from './portal/CatalogPage';
import { homeOf, useAuth } from './shared/auth';
import { Layout } from './shared/Layout';
import { LoginPage } from './shared/LoginPage';
import type { Role } from './shared/types';

function RequireRole({ role, children }: { role?: Role; children: ReactNode }) {
  const { user, loading, hasRole } = useAuth();
  if (loading) {
    return <Box sx={{ display: 'grid', placeItems: 'center', height: '50vh' }}><CircularProgress /></Box>;
  }
  if (!user) return <Navigate to="/login" replace />;
  if (role && !hasRole(role)) return <Navigate to={homeOf(user)} replace />;
  return <>{children}</>;
}

function Home() {
  const { user, loading } = useAuth();
  if (loading) return null;
  return <Navigate to={user ? homeOf(user) : '/login'} replace />;
}

export function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      {/* public catalogue of a company (portal, without login) */}
      <Route element={<Layout />}>
        <Route path="/portal/:companyId" element={<CatalogPage />} />
        <Route path="/counter" element={<RequireRole role="CLERK"><CounterPage /></RequireRole>} />
        <Route path="/catalog" element={<RequireRole><CatalogPage /></RequireRole>} />
        <Route path="/admin" element={<RequireRole role="STORE_MANAGER"><AdminPage /></RequireRole>} />
        <Route path="/operator" element={<RequireRole role="PLATFORM_OPERATOR"><CompaniesPage /></RequireRole>} />
      </Route>
      <Route path="*" element={<Home />} />
    </Routes>
  );
}
