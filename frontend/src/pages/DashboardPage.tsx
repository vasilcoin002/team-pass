import { useAuth } from '../auth/AuthContext';

export function DashboardPage() {
  const { user } = useAuth();

  if (!user) return null;

  const expiresAt = new Date(user.exp * 1000).toLocaleString();

  return (
    <div>
      <div className="page-header">
        <h1>Welcome to TeamPass</h1>
        <p>Authenticated FinOps session is active and connected to Spring Security JWT.</p>
      </div>

      <div className="card-grid">
        <div className="card">
          <div className="card-label">Signed-in Account</div>
          <div className="card-value" style={{ fontSize: 18 }}>{user.email}</div>
        </div>

        <div className="card">
          <div className="card-label">Active Role</div>
          <div className="card-value" style={{ fontSize: 18 }}>{user.role}</div>
        </div>

        <div className="card">
          <div className="card-label">User ID (from JWT)</div>
          <div className="card-value">#{user.userId}</div>
        </div>
      </div>

      <div className="card">
        <div className="status-badge">JWT Session Verified</div>
        <p style={{ marginTop: 12, marginBottom: 0, color: 'var(--text-muted)', fontSize: 14 }}>
          Token expires at <strong>{expiresAt}</strong>. Domain modules in the sidebar are ready
          to be wired once the REST controllers for Products, Licenses, Requests, Budgets, and Users
          are merged.
        </p>
      </div>
    </div>
  );
}
