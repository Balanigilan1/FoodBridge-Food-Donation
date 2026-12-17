import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import AuthLayout from '../components/AuthLayout';
import { API_URL, readResponse } from '../api';

export default function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') || '';
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();

  async function handleSubmit(event) {
    event.preventDefault();
    setError('');
    setMessage('');
    if (password.length <= 6) {
      setError('Password must contain more than 6 characters.');
      return;
    }
    if (password !== confirmPassword) {
      setError('Passwords do not match.');
      return;
    }
    setLoading(true);
    try {
      const response = await fetch(`${API_URL}/auth/reset-password`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ token, password })
      });
      const data = await readResponse(response);
      setMessage(data.message || 'Password updated successfully.');
      window.setTimeout(() => navigate('/login'), 1400);
    } catch (requestError) {
      setError(requestError.message || 'Password could not be reset.');
    } finally {
      setLoading(false);
    }
  }
  
  return (
    <AuthLayout title="Create a new password" description="Choose a new password for your FoodBridge account.">
      <form onSubmit={handleSubmit}>
        <label>New password<input type="password" value={password} onChange={(event) => setPassword(event.target.value)} minLength="7" required /></label>
        <label>Confirm new password<input type="password" value={confirmPassword} onChange={(event) => setConfirmPassword(event.target.value)} minLength="7" required /></label>
        {message && <p className="success-message">{message}</p>}
        {error && <p className="error-message">{error}</p>}
        <button className="button full-width" disabled={loading || !token}>{loading ? 'Updating...' : 'Update password'}</button>
      </form>
      <p className="form-bottom"><Link to="/login">Back to login</Link></p>
    </AuthLayout>
  );
}
