import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import AuthLayout from '../components/AuthLayout';
import { API_URL, readResponse } from '../api';

export default function RegisterPage() {
  const [form, setForm] = useState({
    fullName: '', 
    email: '', 
    password: '', 
    confirmPassword: '',
    age: '', 
    phone: '', 
    address: ''
  });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();

  function handleChange(event) {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setError('');

    if (form.password.length <= 6) {
      setError('Password must contain more than 6 characters.');
      return;
    }
    if (form.password !== form.confirmPassword) {
      setError('Password and confirm password do not match.');
      return;
    }
    if (!/^\d{10}$/.test(form.phone)) {
      setError('Phone number must contain exactly 10 digits.');
      return;
    }

    setLoading(true);
    try {
      const response = await fetch(`${API_URL}/auth/register`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          fullName: form.fullName,
          email: form.email,
          password: form.password,
          age: Number(form.age),
          phone: form.phone,
          address: form.address
        })
      });
      const message=await response.text();
      
      if (!message.includes("Successfully".trim())) {
        setError(message);
        return;
      }
       // await readResponse(response);
      navigate('/verify-email', { state: { email: form.email } });
    } catch (requestError) {
      setError(requestError.message || 'Registration could not be completed.');
    } finally {
      setLoading(false);
    }
  }

  return (
    <AuthLayout title="Create your account" description="Join the FoodBridge food-sharing community. One account lets you donate and receive food.">
      <form onSubmit={handleSubmit}>
        <label>Full name<input name="fullName" value={form.fullName} onChange={handleChange} required/></label>
        <label>Email address<input type="email" name="email" value={form.email} onChange={handleChange} required /></label>
        <label>Password<input type="password" name="password" value={form.password} onChange={handleChange} minLength="7" required /></label>
        <label>Confirm password<input type="password" name="confirmPassword" value={form.confirmPassword} onChange={handleChange} minLength="7" required /></label>
        <label>Age<input type="number" name="age" min="18" value={form.age} onChange={handleChange} required /></label>
        <label>Phone number<input name="phone" inputMode="numeric" pattern="[0-9]{10}" maxLength="10" value={form.phone} onChange={handleChange} required /></label>
        <label>Address<textarea name="address" value={form.address} onChange={handleChange} rows="3" required /></label>
        {error && <p className="error-message">{error}</p>}
        <button className="button full-width" disabled={loading}>{loading ? 'Creating account...' : 'Register'}</button>
      </form>
      <p className="form-bottom">Already registered? <Link to="/login">Login</Link></p>
    </AuthLayout>
  );
}
