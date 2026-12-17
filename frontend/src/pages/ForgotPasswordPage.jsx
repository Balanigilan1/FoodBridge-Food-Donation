import { useState } from 'react';
import { Link } from 'react-router-dom';
import AuthLayout from '../components/AuthLayout';
import { API_URL, readResponse } from '../api';

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  async function handleSubmit(event) {
    event.preventDefault();
    setMessage('');
    setError('');
    setLoading(true);
    try {
      const response = await fetch(`${API_URL}/auth/forgot-password`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email })
      });
      const data = await readResponse(response);
      setMessage(data.message);
    } catch (requestError) {
      setError(requestError.message || 'Unable to send the reset link.');
    } finally {
      setLoading(false);
    }
  }

  return (
    <AuthLayout title="Forgot password?" description="Enter the email address registered with FoodBridge. If it exists, we will send you a password reset link.">
      <form onSubmit={handleSubmit}>
        <label>Email address<input type="email" value={email} onChange={(event) => setEmail(event.target.value)} required /></label>
        {message && <p className="success-message">{message}</p>}
        {error && <p className="error-message">{error}</p>}
        <button className="button full-width" disabled={loading}>{loading ? 'Sending...' : 'Send Reset Password Link'}</button>
      </form>
      <p className="form-bottom"><Link to="/login">Back to login</Link></p>
    </AuthLayout>
  );
}
