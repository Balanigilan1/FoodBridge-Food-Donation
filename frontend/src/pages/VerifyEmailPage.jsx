import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import AuthLayout from '../components/AuthLayout';
import { API_URL, readResponse } from '../api';

export default function VerifyEmailPage() {
  const location = useLocation();
  const navigate = useNavigate();
  const email = location.state?.email || sessionStorage.getItem('foodbridgePendingEmail')|| '';
  if (location.state?.email) {
    sessionStorage.setItem('foodbridgePendingEmail', location.state.email);
  }
  const [otp, setOtp] = useState('');
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [loading, setLoading] = useState(false);

  async function handleSubmit(event) {
    event.preventDefault();
    setError('');
    setMessage('');
    setLoading(true);
    try {
      const response = await fetch(`${API_URL}/auth/verify-email`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, otp })
      });
      const data = await readResponse(response);
      setMessage(data.message || 'Email verified. Please log in.');
      sessionStorage.removeItem('foodbridgePendingEmail');
      window.setTimeout(() => navigate('/login'), 1200);
    } catch (requestError) {
      setError(requestError.message || 'OTP verification failed.');
    } finally {
      setLoading(false);
    }
  }

  if (!email) {
    return <AuthLayout title="Verify your email" description="Register first to receive your verification code.">
      <p className="error-message">Registration email was not found. Please register again.</p>
      <p className="form-bottom"><Link to="/register">Go to registration</Link></p>
      </AuthLayout>;
  }

  return (
    <AuthLayout title="Verify your email" description="We sent a six-digit verification code to this email address.">
      <label>Email address<input value={email} readOnly /></label>
      <form onSubmit={handleSubmit}>
        <label>Six-digit OTP<input inputMode="numeric" pattern="[0-9]{6}" maxLength="6" value={otp} onChange={(event) => setOtp(event.target.value)} required /></label>
        <p className="muted">The code expires after 5 minutes.</p>
        {error && <p className="error-message">{error}</p>}
        {message && <p className="success-message">{message}</p>}
        <button className="button full-width" disabled={loading}>{loading ? 'Verifying...' : 'Verify email'}</button>
      </form>
      <p className="form-bottom"><Link to="/login">Back to login</Link></p>
    </AuthLayout>
  );
}
