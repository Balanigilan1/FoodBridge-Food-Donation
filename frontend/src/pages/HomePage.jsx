import { Link } from 'react-router-dom';
import Brand from '../components/Brand';

export default function HomePage() {
  return (
    <main className="home-page">
      <header className="top-nav">
        <Brand />
        <div className="nav-links">
          <Link to="/login">Login</Link>
          <Link className="button" to="/register">Create account</Link>
        </div>
      </header>
      <section className="hero">
        <div className="hero-copy">
          <p className="eyebrow">LESS FOOD WASTE. MORE COMMUNITY CARE.</p>
          <h1>Good food should reach people, not go to waste.</h1>
          <p>FoodBridge helps food donors share surplus food and helps receivers request food in their local community.</p>
          <div className="hero-actions">
            <Link className="button" to="/register">Get started</Link>
            <Link className="text-link" to="/login">I already have an account</Link>
          </div>
        </div>
        <div className="hero-picture" aria-label="Illustration of fresh food">🥗 🍎 🥖</div>
      </section>
      <section className="feature-list">
        <article>
          <h2>For donors</h2>
        <p>Publish details about surplus food and manage requests.</p>
        </article>
        <article>
          <h2>For receivers</h2>
          <p>Browse available food and send a request to the donor.</p>
          </article>
        <article>
          <h2>Local connection</h2>
          <p>Search food donations by city and arrange collection.</p>
          </article>
      </section>
      <footer>FoodBridge · Share food, spread hope.</footer>
    </main>
  );
}
