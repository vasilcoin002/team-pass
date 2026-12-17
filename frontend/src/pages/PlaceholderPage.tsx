interface PlaceholderPageProps {
  title: string;
  description: string;
  plannedEndpoint: string;
}

export function PlaceholderPage({
  title,
  description,
  plannedEndpoint,
}: PlaceholderPageProps) {
  return (
    <div>
      <div className="page-header">
        <h1>{title}</h1>
        <p>{description}</p>
      </div>

      <div className="card">
        <div className="card-label">API Integration Pending</div>
        <p style={{ margin: '8px 0 0', fontSize: 14, color: 'var(--text-muted)' }}>
          This view is scaffolded and protected by role-based routing. It will connect to{' '}
          <code>{plannedEndpoint}</code> once the backend REST controllers are implemented.
        </p>
      </div>
    </div>
  );
}
