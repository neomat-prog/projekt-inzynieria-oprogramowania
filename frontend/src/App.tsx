import { lazy, Suspense } from 'react';
import type { ReactNode } from 'react';
import { Box, CircularProgress } from '@mui/material';
import { Navigate, Route, Routes } from 'react-router';
import { homeOf, useAuth } from './shared/auth';
import { Layout } from './shared/Layout';
import { LoginPage } from './shared/LoginPage';
import type { Role } from './shared/types';

// pages are loaded on first visit, so the login screen does not download the whole application
const AdminPage = lazy(() => import('./admin/AdminPage').then((m) => ({ default: m.AdminPage })));
const CounterPage = lazy(() => import('./counter/CounterPage').then((m) => ({ default: m.CounterPage })));
const CompaniesPage = lazy(() => import('./operator/CompaniesPage').then((m) => ({ default: m.CompaniesPage })));
const CatalogPage = lazy(() => import('./portal/CatalogPage').then((m) => ({ default: m.CatalogPage })));
const RegisterPage = lazy(() => import('./portal/RegisterPage').then((m) => ({ default: m.RegisterPage })));
const ActivatePage = lazy(() => import('./portal/ActivatePage').then((m) => ({ default: m.ActivatePage })));
const MyReservationsPage = lazy(() => import('./portal/MyReservationsPage').then((m) => ({ default: m.MyReservationsPage })));

const spinner = <Box sx={{ display: 'grid', placeItems: 'center', height: '50vh' }}><CircularProgress /></Box>;

function RequireRole({ role, children }: { role?: Role; children: ReactNode }) {
  const { user, loading, hasRole } = useAuth();
  if (loading) return spinner;
  if (!user) return <Navigate to="/login" replace />;
  if (role && !hasRole(role)) return <Navigate to={homeOf(user)} replace />;
  return children;
}

function Home() {
  const { user, loading } = useAuth();
  if (loading) return null;
  return <Navigate to={user ? homeOf(user) : '/login'} replace />;
}

export function App() {
  return (
    <Suspense fallback={spinner}>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route element={<Layout />}>
          {/* public catalogue of a company (portal, without login) */}
          <Route path="/portal/:companyId" element={<CatalogPage />} />
          <Route path="/portal/:companyId/register" element={<RegisterPage />} />
          <Route path="/activate" element={<ActivatePage />} />
          <Route path="/my-reservations" element={<RequireRole role="CUSTOMER"><MyReservationsPage /></RequireRole>} />
          <Route path="/counter" element={<RequireRole role="CLERK"><CounterPage /></RequireRole>} />
          <Route path="/catalog" element={<RequireRole><CatalogPage /></RequireRole>} />
          <Route path="/admin" element={<RequireRole role="STORE_MANAGER"><AdminPage /></RequireRole>} />
          <Route path="/operator" element={<RequireRole role="PLATFORM_OPERATOR"><CompaniesPage /></RequireRole>} />
        </Route>
        <Route path="*" element={<Home />} />
      </Routes>
    </Suspense>
  );
}
