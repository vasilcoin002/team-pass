import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from './auth/AuthContext';
import { AppLayout } from './components/AppLayout';
import { DashboardPage } from './pages/DashboardPage';
import { LoginPage } from './pages/LoginPage';
import { PlaceholderPage } from './pages/PlaceholderPage';
import type { UserRole } from './types/auth';
import type { ReactNode } from 'react';

function RequireAuth({
  children,
  roles,
}: {
  children: ReactNode;
  roles?: UserRole[];
}) {
  const { user, hasRole } = useAuth();

  if (!user) {
    return <Navigate to="/login" replace />;
  }
  if (roles && !hasRole(...roles)) {
    return <Navigate to="/" replace />;
  }
  return <>{children}</>;
}

function GuestOnly({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  if (user) {
    return <Navigate to="/" replace />;
  }
  return <>{children}</>;
}

export function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route
            path="/login"
            element={
              <GuestOnly>
                <LoginPage />
              </GuestOnly>
            }
          />

          <Route
            element={
              <RequireAuth>
                <AppLayout />
              </RequireAuth>
            }
          >
            <Route path="/" element={<DashboardPage />} />
            <Route
              path="/catalog"
              element={
                <PlaceholderPage
                  title="SaaS Catalog"
                  description="Browse approved SaaS tools, seat availability, and pricing."
                  plannedEndpoint="/api/products"
                />
              }
            />
            <Route
              path="/licenses"
              element={
                <PlaceholderPage
                  title="Licenses"
                  description="View active assignments, release seats, or revoke department licenses."
                  plannedEndpoint="/api/licenses"
                />
              }
            />
            <Route
              path="/requests"
              element={
                <PlaceholderPage
                  title="License Requests"
                  description="Track pending requests and approve or reject within your department."
                  plannedEndpoint="/api/license-requests"
                />
              }
            />
            <Route
              path="/departments"
              element={
                <RequireAuth roles={['ADMIN', 'DEPARTMENT_MANAGER']}>
                  <PlaceholderPage
                    title="Departments & Monthly Budgets"
                    description="Monitor monthly CZK budgets, allocations, and currency revaluation."
                    plannedEndpoint="/api/departments"
                  />
                </RequireAuth>
              }
            />
            <Route
              path="/users"
              element={
                <RequireAuth roles={['ADMIN']}>
                  <PlaceholderPage
                    title="Users & Lifecycle"
                    description="Manage employees, department transfers, and offboarding."
                    plannedEndpoint="/api/users"
                  />
                </RequireAuth>
              }
            />
          </Route>

          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
