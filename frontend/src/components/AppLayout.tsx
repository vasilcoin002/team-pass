import {
  Building2,
  ClipboardList,
  KeyRound,
  LayoutDashboard,
  LogOut,
  Package,
  Users,
} from 'lucide-react';
import { NavLink, Outlet } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import type { UserRole } from '../types/auth';

interface NavItem {
  to: string;
  label: string;
  icon: typeof LayoutDashboard;
  roles?: UserRole[];
}

const NAV_ITEMS: NavItem[] = [
  { to: '/', label: 'Dashboard', icon: LayoutDashboard },
  { to: '/catalog', label: 'SaaS Catalog', icon: Package },
  { to: '/licenses', label: 'Licenses', icon: KeyRound },
  { to: '/requests', label: 'Requests', icon: ClipboardList },
  {
    to: '/departments',
    label: 'Departments & Budgets',
    icon: Building2,
    roles: ['ADMIN', 'DEPARTMENT_MANAGER'],
  },
  { to: '/users', label: 'Users', icon: Users, roles: ['ADMIN'] },
];

export function AppLayout() {
  const { user, logout, hasRole } = useAuth();

  if (!user) return null;

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="sidebar-brand">
          <div className="brand-badge">TP</div>
          <strong>TeamPass</strong>
        </div>

        <nav className="nav-list">
          {NAV_ITEMS.filter((item) => !item.roles || hasRole(...item.roles)).map(
            (item) => {
              const Icon = item.icon;
              return (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.to === '/'}
                  className={({ isActive }) =>
                    isActive ? 'nav-link active' : 'nav-link'
                  }
                >
                  <Icon size={18} />
                  <span>{item.label}</span>
                </NavLink>
              );
            }
          )}
        </nav>
      </aside>

      <div className="main-area">
        <header className="topbar">
          <span className="topbar-title">FinOps Governance Portal</span>

          <div className="user-menu">
            <span className="role-pill">{user.role}</span>
            <span className="user-email">{user.email}</span>
            <button type="button" className="btn-logout" onClick={logout}>
              <LogOut size={15} />
              <span>Logout</span>
            </button>
          </div>
        </header>

        <main className="page-content">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
