import Brand from './Brand';

export default function AuthLayout({ title, description, children }) {
  return (
    <main className="auth-page">
      <Brand />
      <section className="auth-card">
        <div className="auth-intro">
          <p className="eyebrow">FOODBRIDGE COMMUNITY</p>
          <h1>{title}</h1>
          <p>{description}</p>
        </div>
        {children}
      </section>
    </main>
  );
}
