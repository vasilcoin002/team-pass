import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { ApiError } from '../api/client';

const DEMO_ACCOUNTS = [
  { label: 'Admin', email: 'admin@teampass.dev', password: 'password123' },
  { label: 'Manager', email: 'manager@teampass.dev', password: 'password123' },
  { label: 'Employee', email: 'employee@teampass.dev', password: 'password123' },
] as const;

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const performLogin = async (targetEmail: string, targetPassword: string) => {
    setError(null);
    setSubmitting(true);
    try {
      await login(targetEmail, targetPassword);
      navigate('/', { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
      } else {
        setError('Unable to reach backend. Make sure Spring Boot is running.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    void performLogin(email, password);
  };

  return (
    <div className="login-shell">
      <div className="login-card">
        <div className="brand-row">
          <div className="brand-badge">TP</div>
          <h1 className="brand-title">TeamPass</h1>
        </div>
        <p className="login-subtitle">
          Corporate SaaS Subscription &amp; Department Budget Tracker
        </p>

        {error && <div className="error-banner">{error}</div>}

        <form onSubmit={handleSubmit}>
          <div className="field">
            <label htmlFor="email">Email</label>
            <input
              id="email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="employee@teampass.dev"
              required
            />
          </div>

          <div className="field">
            <label htmlFor="password">Password</label>
            <input
              id="password"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Enter your password"
              required
            />
          </div>

          <button className="btn-primary" type="submit" disabled={submitting}>
            {submitting ? 'Signing in...' : 'Sign in'}
          </button>
        </form>

        <div className="demo-section">
          <p className="demo-label">Quick Demo Sign-In (dev profile)</p>
          <div className="demo-grid">
            {DEMO_ACCOUNTS.map((account) => (
              <button
                key={account.email}
                type="button"
                className="btn-demo"
                disabled={submitting}
                onClick={() => {
                  setEmail(account.email);
                  setPassword(account.password);
                  void performLogin(account.email, account.password);
                }}
              >
                {account.label}
              </button>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
