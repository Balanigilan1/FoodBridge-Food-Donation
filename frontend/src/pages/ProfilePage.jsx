
import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { API_URL, getHeaders, readResponse } from '../api';
import { useAuth } from '../context/AuthContext';
import Brand from '../components/Brand';

export default function ProfilePage() {
  const { user, updateUser, logout } = useAuth();
  const navigate = useNavigate();

  const [profile, setProfile] = useState(null);
  const [form, setForm] = useState({
    fullName: '',
    age: '',
    phone: '',
    address: ''
  });

  const [editing, setEditing] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function loadProfile() {
    try {
      const response = await fetch(`${API_URL}/users/me`, {
        headers: getHeaders(true)
      });

      const data = await readResponse(response);

      setProfile(data);

      setForm({
        fullName: data.fullName || '',
        age: data.age ?? '',
        phone: data.phone || '',
        address: data.address || ''
      });

      updateUser({ ...user, ...data });
    } catch (loadError) {
      setError(loadError.message || 'Could not load your profile.');
    }
  }

  useEffect(() => {
    loadProfile();
  }, []);

  function changeField(event) {
    setForm({
      ...form,
      [event.target.name]: event.target.value
    });
  }

  async function saveProfile(event) {
    event.preventDefault();

    setError('');
    setMessage('');
    setBusy(true);

    try {
      const response = await fetch(`${API_URL}/users/me`, {
        method: 'PUT',
        headers: getHeaders(true),
        body: JSON.stringify({
          ...form,
          age: Number(form.age)
        })
      });

      const data = await readResponse(response);

      setProfile(data);
      updateUser({ ...user, ...data });
      setEditing(false);

      setMessage('Your profile has been updated successfully.');
    } catch (saveError) {
      setError(saveError.message || 'Could not update your profile.');
    } finally {
      setBusy(false);
    }
  }

  async function requestDeactivation() {
    const confirmed = window.confirm(
      'Do you want to deactivate your FoodBridge account? Your account will remain active for 24 hours. You can cancel deactivation during that period.'
    );

    if (!confirmed) return;

    setError('');
    setMessage('');
    setBusy(true);

    try {
      const response = await fetch(`${API_URL}/users/me/deactivation`, {
        method: 'POST',
        headers: getHeaders(true)
      });

      const data = await readResponse(response);

      setProfile(data);

      setMessage(
        'Deactivation scheduled. You can cancel it before the 24-hour deadline.'
      );
    } catch (deactivationError) {
      setError(
        deactivationError.message || 'Could not schedule deactivation.'
      );
    } finally {
      setBusy(false);
    }
  }

  async function cancelDeactivation() {
    setError('');
    setMessage('');
    setBusy(true);

    try {
      const response = await fetch(`${API_URL}/users/me/deactivation`, {
        method: 'DELETE',
        headers: getHeaders(true)
      });

      const data = await readResponse(response);

      setProfile(data);

      setMessage('Your account deactivation has been cancelled.');
    } catch (cancelError) {
      setError(
        cancelError.message || 'Could not cancel deactivation.'
      );
    } finally {
      setBusy(false);
    }
  }

  function handleLogout() {
    logout();
    navigate('/login');
  }

  if (!profile) {
    return (
      <main className="profile-page profile-loading">
        <p>{error || 'Loading profile...'}</p>
        <Link to="/dashboard">Back to dashboard</Link>
      </main>
    );
  }

  const pending = profile.accountStatus === 'DEACTIVATION_PENDING';

  return (
    <main className="profile-page">

      {/* Profile Header */}
      <header className="dashboard-header profile-header">

        <Brand />

        <div className="user-area profile-header-actions">
          <Link
            className="button button-light"
            to="/dashboard"
          >
            Dashboard
          </Link>

          <button
            className="button button-light"
            onClick={handleLogout}
          >
            Logout
          </button>
        </div>

      </header>

      {/* Profile Content */}
      <section className="profile-content">

        <div className="profile-intro">
          <p className="eyebrow">ACCOUNT SETTINGS</p>

          <h1>My Profile</h1>

          <p className="muted">
            View and manage your FoodBridge account information.
          </p>
        </div>

        {message && (
          <p className="success-message" role="status">
            {message}
          </p>
        )}

        {error && (
          <p className="error-message" role="alert">
            {error}
          </p>
        )}

        {/* Personal Information */}
        <section className="profile-card">

          {!editing ? (
            <>
              <div className="profile-title-row">

                <div>
                  <span className="profile-section-label">
                    YOUR ACCOUNT
                  </span>

                  <h2>Personal Information</h2>
                </div>

                <button
                  className="button profile-edit-button"
                  onClick={() => {
                    setEditing(true);
                    setError('');
                  }}
                >
                  Edit Profile
                </button>

              </div>

              <dl className="profile-details">

                <div>
                  <dt>Full name</dt>
                  <dd>{profile.fullName}</dd>
                </div>

                <div>
                  <dt>Email address</dt>
                  <dd>{profile.email}</dd>
                </div>

                <div>
                  <dt>Age</dt>
                  <dd>{profile.age ?? 'Not provided'}</dd>
                </div>

                <div>
                  <dt>Phone number</dt>
                  <dd>{profile.phone || 'Not provided'}</dd>
                </div>

                <div className="profile-address">
                  <dt>Address</dt>
                  <dd>{profile.address || 'Not provided'}</dd>
                </div>

              </dl>
            </>
          ) : (

            <form onSubmit={saveProfile}>

              <div className="profile-title-row">
                <div>
                  <span className="profile-section-label">
                    ACCOUNT DETAILS
                  </span>

                  <h2>Edit Profile</h2>
                </div>
              </div>

              <label>
                Email address

                <input
                  value={profile.email}
                  readOnly
                />
              </label>

              <p className="muted small-note">
                Your registered email address cannot be changed here.
              </p>

              <label>
                Full name

                <input
                  name="fullName"
                  value={form.fullName}
                  onChange={changeField}
                  required
                />
              </label>

              <label>
                Age

                <input
                  type="number"
                  name="age"
                  min="1"
                  max="120"
                  value={form.age}
                  onChange={changeField}
                  required
                />
              </label>

              <label>
                Phone number

                <input
                  name="phone"
                  inputMode="numeric"
                  pattern="[0-9]{10}"
                  maxLength="10"
                  value={form.phone}
                  onChange={changeField}
                  required
                />
              </label>

              <label>
                Address

                <textarea
                  name="address"
                  rows="3"
                  value={form.address}
                  onChange={changeField}
                  required
                />
              </label>

              <div className="profile-actions">

                <button
                  className="button"
                  disabled={busy}
                >
                  {busy ? 'Saving...' : 'Save Changes'}
                </button>

                <button
                  type="button"
                  className="button button-light"
                  onClick={() => setEditing(false)}
                >
                  Cancel
                </button>

              </div>

            </form>
          )}

        </section>

        {/* Account Deactivation */}
        <section className="profile-card danger-card">

          <div className="profile-title-row">
            <div>
              <span className="profile-section-label">
                ACCOUNT CONTROL
              </span>

              <h2>Deactivate Account</h2>
            </div>

            <span className="profile-danger-icon">
              !
            </span>
          </div>

          {pending ? (
            <>
              <p>
                Your account is scheduled for deactivation at:
              </p>

              <p className="deadline">
                {profile.deactivationAt
                  ? new Date(profile.deactivationAt).toLocaleString()
                  : 'Within 24 hours'}
              </p>

              <p className="muted">
                You can cancel this request before the deadline.
                After the deadline, your account details will be
                moved to the deactivated accounts archive and
                your account will be closed.
              </p>

              <button
                className="button"
                disabled={busy}
                onClick={cancelDeactivation}
              >
                {busy ? 'Please wait...' : 'Cancel Deactivation'}
              </button>
            </>
          ) : (
            <>
              <p className="muted">
                Requesting deactivation starts a 24-hour grace
                period. You can cancel at any time before it ends.
              </p>

              <button
                className="button button-danger"
                disabled={busy}
                onClick={requestDeactivation}
              >
                {busy ? 'Please wait...' : 'Deactivate Account'}
              </button>
            </>
          )}

        </section>

      </section>

    </main>
  );
}
