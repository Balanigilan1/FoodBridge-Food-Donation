import { Link } from 'react-router-dom';

export default function NotFoundPage() {
  return <main className="not-found">
    <h1>Page not found</h1>
    <p>The page you are looking for does not exist.</p>
    <Link className="button" to="/">Go to home</Link>
    </main>;
}
