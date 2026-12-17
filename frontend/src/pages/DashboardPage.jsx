import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { API_URL, getHeaders, readResponse } from '../api';
import { useAuth } from '../context/AuthContext';
import LocationPicker from '../components/LocationPicker';

export default function DashboardPage() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [activeMode, setActiveMode] = useState('RECEIVER');
  const isDonor = activeMode === 'DONOR';

  const [activeTab, setActiveTab] = useState('browse');
  const [donations, setDonations] = useState([]);
  const [requests, setRequests] = useState([]);
  const [city, setCity] = useState('');
  const [showForm, setShowForm] = useState(false);
  const [message, setMessage] = useState('');
  const [editingDonation, setEditingDonation]=useState(null);

  function handleLogout() {
    logout();
    navigate('/login');
  }

  async function loadData() {
    const donationPath = isDonor ? '/donations/mine' : '/donations';
    const requestPath = isDonor ? '/requests/for-my-donations' : '/requests/mine';

    try {
      const donationResponse = await fetch(`${API_URL}${donationPath}`, {
        method: 'GET',
        headers: getHeaders(true)
      });
      const donationData = await readResponse(donationResponse);

      const requestResponse = await fetch(`${API_URL}${requestPath}`, {
        method: 'GET',
        headers: getHeaders(true)
      });
      const requestData = await readResponse(requestResponse);
               
      setDonations(donationData);
      setRequests(requestData);
    } catch (error) {
      setMessage(error.message || 'Could not load data. Check the backend and database.');
    }
  }    
         
  useEffect(() => {
    loadData();
  }, [isDonor]);

  async function searchDonations() {
    try {
      const response = await fetch(`${API_URL}/donations?city=${encodeURIComponent(city)}`, {
        method: 'GET',
        headers: getHeaders(true)
      });

      const data = await readResponse(response);
      setDonations(data);
    } catch (error) {
      setMessage(error.message || 'Could not search donations. Please try again.');
    } 
  }

  async function sendRequest(donationId) {
    try {
      const response = await fetch(`${API_URL}/donations/${donationId}/requests`, {
        method: 'POST',
        headers: getHeaders(true),
        body: JSON.stringify({
          message: 'I would like to request this food donation.'
        })
      });

      await readResponse(response);
      setMessage('Your request has been sent to the donor.');
      loadData();
    } catch (error) {
      setMessage(error.message || 'Request could not be sent.');
    }
  }

  async function updateRequest(requestId, status) {
    try {
      const response = await fetch(`${API_URL}/requests/${requestId}/status`, {
        method: 'PATCH',
        headers: getHeaders(true),
        body: JSON.stringify({ status })
      });

      await readResponse(response);
      setMessage(`Request ${status.toLowerCase()}.`);
      loadData();
    } catch (error) {
      setMessage(error.message || 'Could not update the request.');
    }
  }

  async function markUnavailable(donationId) {
    try {
      const response = await fetch(`${API_URL}/donations/${donationId}`, {
        method: 'DELETE',
        headers: getHeaders(true)
      });

      await readResponse(response);
      setMessage('Donation marked as unavailable.');
      loadData();
    } catch (error) {
      setMessage(error.message || 'Could not update this donation.');
    }
  }

  async function updateDonation(donationId, updatedData) {
  try {
    const response = await fetch(`${API_URL}/donations/${donationId}`, {
      method: 'PUT',
      headers: getHeaders(true),
      body: JSON.stringify({
        ...updatedData,
        quantity: Number(updatedData.quantity)
      })
    });

    await readResponse(response);

    setEditingDonation(null);
    setMessage('Donation updated successfully.');

    await loadData();
  } catch (error) {
    setMessage(error.message || 'Could not update this donation.');
  }
}

  return (
    <main className="dashboard-page">
      <header className="dashboard-header">
        <Link className="brand" to="/">♥ <span>FoodBridge</span></Link>
        <div className="user-area">
          <span>{user.fullName} · {user.role}</span>
          <Link className="button button-light" to="/profile">My Profile</Link>
          <button className="button button-light" onClick={handleLogout}>Logout</button>
        </div>
      </header>

      <section className="dashboard-content">
        <p className="eyebrow">YOUR FOODBRIDGE WORKSPACE</p>
        <h1>Hello, {user.fullName.split(' ')[0]}!</h1>
        <p className="muted">
          {isDonor
            ? 'Share surplus food and manage requests from receivers.'
            : 'Find available food in your community and track your requests.'}
        </p>

        <div className="mode-switch" aria-label="Choose dashboard mode">
          <button className={activeMode === 'DONOR' ? 'active' : ''} onClick={() => {
            setActiveMode('DONOR');
            setActiveTab('donations');
            setShowForm(false);
          }}>Donor mode</button>
          <button className={activeMode === 'RECEIVER' ? 'active' : ''} onClick={() => {
            setActiveMode('RECEIVER');
            setActiveTab('browse');
            setShowForm(false);
          }}>Receiver mode</button>
        </div>

        {message && <p className="notice">{message}</p>}

        <div className="dashboard-tabs">
          {isDonor ? (
            <>
              <button className={activeTab === 'donations' ? 'active' : ''} onClick={() => setActiveTab('donations')}>My donations</button>
              <button className={activeTab === 'requests' ? 'active' : ''} onClick={() => setActiveTab('requests')}>Incoming requests</button>
            </>
          ) : (
            <>
              <button className={activeTab === 'browse' ? 'active' : ''} onClick={() => setActiveTab('browse')}>Browse food</button>
              <button className={activeTab === 'requests' ? 'active' : ''} onClick={() => setActiveTab('requests')}>My requests</button>
            </>
          )}
        </div>

        {isDonor && activeTab === 'donations' && (
          <div className="section-heading">
            <h2>Food donations</h2>
            <button className="button" onClick={() => setShowForm(!showForm)}>
              {showForm ? 'Close form' : 'Add donation'}
            </button>
          </div>
        )}

        {!isDonor && activeTab === 'browse' && (
          <div className="search-row">
            <input value={city} onChange={(event) => setCity(event.target.value)} placeholder="Search by city" />
            <button className="button" onClick={searchDonations}>Search</button>
          </div>
        )}

        {showForm && (
  <DonationForm
    onSaved={() => {
      setShowForm(false);
      loadData();
      setMessage('Donation published.');
    }}
   />
 )}

{editingDonation && (
  <DonationForm
    initialDonation={editingDonation}
    isEditing={true}
    onCancel={() => setEditingDonation(null)}
    onSaved={(updatedData) =>
      updateDonation(editingDonation.id, updatedData)
    }
  />
)}

        {activeTab === 'requests' ? (
          <RequestList requests={requests} isDonor={isDonor} onUpdate={updateRequest} />
        ) : (
          <DonationList
            donations={donations}
            isDonor={isDonor}
            onRequest={sendRequest}
            onUnavailable={markUnavailable}
            onEdit={(donation) => {
                setShowForm(false);
                setEditingDonation(donation);
                window.scrollTo({ top: 0, behavior: 'smooth' });
  }}
/>
        )}
      </section>                                              
    </main>
  );
}

const TAMIL_NADU_DISTRICTS = [
  'Ariyalur',
  'Chengalpattu',
  'Chennai',
  'Coimbatore',
  'Cuddalore',
  'Dharmapuri',
  'Dindigul',
  'Erode',
  'Kallakurichi',
  'Kancheepuram',
  'Kanniyakumari',
  'Karur',
  'Krishnagiri',
  'Madurai',
  'Mayiladuthurai',
  'Nagapattinam',
  'Namakkal',
  'Nilgiris',
  'Perambalur',
  'Pudukkottai',
  'Ramanathapuram',
  'Ranipet',
  'Salem',
  'Sivaganga',
  'Tenkasi',
  'Thanjavur',
  'Theni',
  'Thoothukudi',
  'Tiruchirappalli',
  'Tirunelveli',
  'Tirupathur',
  'Tiruppur',
  'Tiruvallur',
  'Tiruvannamalai',
  'Tiruvarur',
  'Vellore',
  'Viluppuram',
  'Virudhunagar'
];

function DonationForm({ onSaved , initialDonation = null , isEditing = false , onCancel }) {

  const [form, setForm] = useState({
    title: initialDonation?.title || '',
    description: initialDonation?.description || '',
    category: initialDonation?.category || 'Cooked meals',
    quantity: initialDonation?.quantity || '1',
    unit: initialDonation?.unit || 'kg',
    expiryDate: initialDonation?.expiryDate || '',
    pickupAddress: initialDonation?.pickupAddress || '',
    city: initialDonation?.city || '',
    pickupLatitude: initialDonation?.pickupLatitude ?? '',
    pickupLongitude: initialDonation?.pickupLongitude ?? ''
  });


  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  
  const [locationMessage, setLocationMessage] = useState('');

  const [districtQuery, setDistrictQuery] = useState(
  initialDonation?.city || ''
);

const [showDistrictOptions, setShowDistrictOptions] = useState(false);
  function handleChange(event) {
    const { name, value } = event.target;

    setForm(previous => ({
      ...previous,
      [name]: value
    }));
  }
     
  async function handleSubmit(event) {
   event.preventDefault();
setError('');

if (!TAMIL_NADU_DISTRICTS.includes(form.city)) {
  setError('Please select a valid Tamil Nadu district from the list.');
  return;
}

setSaving(true);

    try {
      if (isEditing) {
        await onSaved(form);
      } else {
        const response = await fetch(`${API_URL}/donations`, {
          method: 'POST',
          headers: getHeaders(true),
          body: JSON.stringify({
            ...form,
            quantity: Number(form.quantity)
          })
        });

        await readResponse(response);
        onSaved();
      }
    } catch (error) {
      setError(error.message || 'Donation could not be saved.');
    } finally {
      setSaving(false);
    }
  }
  return (
    <form className="donation-form" onSubmit={handleSubmit}>
      <h2>{isEditing ? 'Edit food donation' : 'Add a food donation'}</h2>

      {isEditing && (
        <p className="muted">
          You can edit this donation within 20 minutes of publishing it.
        </p>
      )}
        <div className="location-section">
  <h3>Select your pickup location</h3>

  <p className="muted">
    Move the map and click the exact place where receivers
    should collect the food.
  </p>

  <LocationPicker
  onLocationSelect={(location) => {
    setForm(previous => ({
      ...previous,
      city: location.city,
      pickupAddress: location.pickupAddress,
      pickupLatitude: location.latitude,
      pickupLongitude: location.longitude
    }));

    setDistrictQuery(location.city);
    setShowDistrictOptions(false);

    setLocationMessage(
      'Pickup location selected. Please verify the address.'
    );
  }}
/>

  {locationMessage && (
    <p className="muted">{locationMessage}</p>
  )}
</div>
      <div className="form-grid">
        <label>
          Food name
          <input name="title" value={form.title} onChange={handleChange}  required/>
        </label>

        <label>
          Category
          <select name="category" value={form.category} onChange={handleChange} required>

            <option>Cooked meals</option>
            <option>Fruits</option>
            <option>Vegetables</option>
            <option>Bakery</option>
            <option>Groceries</option>
            <option>Dairy</option>
          </select>
        </label>

        <label>
          Quantity
          <input type="number"  name="quantity" min="0.1" step="0.1" value={form.quantity} onChange={handleChange} required />
        </label>

        <label>
          Unit
          <select name="unit" value={form.unit} onChange={handleChange} required>
            <option>kg</option>
            <option>packs</option>
            <option>meals</option>
            <option>boxes</option>
            <option>litres</option>
          </select>
        </label>

        <label>
          Expiry date
          <input type="date" name="expiryDate" min={new Date().toISOString().slice(0, 10)} value={form.expiryDate} onChange={handleChange} required/>
        </label>

        <label className="district-field">
  Tamil Nadu District

  <input
    type="text"
    value={districtQuery}
    placeholder="Search or select your district..."
    autoComplete="off"
    required
    onFocus={() => setShowDistrictOptions(true)}
    
    
onBlur={() => {
  setTimeout(() => {
    setShowDistrictOptions(false);
  }, 150);
}}
    onChange={(event) => {
      setDistrictQuery(event.target.value);

      setForm(previous => ({
        ...previous,
        city: ''
      }));

      setShowDistrictOptions(true);
    }}
  />

  {showDistrictOptions && (
    <div className="district-options">
      {TAMIL_NADU_DISTRICTS
        .filter(district =>
          district.toLowerCase().includes(
            districtQuery.trim().toLowerCase()
          )
        )
        .map(district => (
          <button
            type="button"
            key={district}
            onMouseDown={(event) => event.preventDefault()}
            onClick={() => {
              setForm(previous => ({
                ...previous,
                city: district
              }));

              setDistrictQuery(district);
              setShowDistrictOptions(false);
            }}
          >
            {district}
          </button>
        ))}

      {TAMIL_NADU_DISTRICTS.filter(district =>
        district.toLowerCase().includes(
          districtQuery.trim().toLowerCase()
        )
      ).length === 0 && (
        <p>No matching Tamil Nadu district found.</p>
      )}
    </div>
  )}
</label>

        <label className="wide-field">
          Pickup address
          <input name="pickupAddress" value={form.pickupAddress} onChange={handleChange} required/>
        </label>

        <label className="wide-field">
          Description
          <textarea name="description" value={form.description} onChange={handleChange} rows="3"/>
        </label>
      </div>

      {error && <p className="error-message">{error}</p>}

      <div className="edit-form-actions">
        <button className="button" type="submit" disabled={saving}>
           {saving ? 'Saving...' : isEditing ? 'Save changes' : 'Publish donation'}
        </button>

        {isEditing && (
          <button className="button button-light" type="button"onClick={onCancel} disabled={saving}>
            Cancel
          </button>
        )}
      </div>
    </form>
  );
}

function DonationList({ 
  donations,
  isDonor,
  onRequest,
  onUnavailable,
  onEdit
}) {
  if (!donations.length) {
    return <p className="empty-state">No food listings to show yet.</p>;
  }

  return (
    <div className="card-grid">
      {donations.map((donation) => {
       const createdTime = Number(donation.createdAtEpoch);
        const elapsedTime = Date.now() - createdTime;

        const canEdit =
          Number.isFinite(createdTime) &&
          elapsedTime >= 0 &&
          elapsedTime <= 20 * 60 * 1000;

        return (
          <article className="food-card" key={donation.id}>
            <div className="food-emoji">
              {donation.category === 'Fruits'? '🍎': donation.category === 'Vegetables' ? '🥬': donation.category === 'Bakery' ? '🥖': '🥘'}
            </div>

            <div className="food-card-body">
              <p className="eyebrow">{donation.category}</p>
              <h2>{donation.title}</h2>
              <p>
                {donation.description || 'Food shared with care.'}
              </p>
              <p>
                <strong>Quantity:</strong> {donation.quantity} {donation.unit}
              </p>

              <p><strong>City:</strong> {donation.city}</p>

              <p><strong>Pickup:</strong> {donation.pickupAddress}</p>

              <p><strong>Use before:</strong> {donation.expiryDate}</p>

              {isDonor ? (
                <div className="donation-actions">
                  <button className="button" onClick={() => onEdit(donation)} disabled={!canEdit || !donation.available}
                    title={
                     !donation.available ? 'Unavailable donations cannot be edited': canEdit ? 'Edit this donation' : 'The 20-minute editing period has ended'
                     }>
                        {donation.available ? canEdit ? 'Edit' : 'Editing period ended' : 'Edit'}
                  </button>

                <button
                      className={`button ${donation.available ? 'button-light' : 'button-danger'}`} onClick={() => {
                         if (donation.available) {
                            const confirmed = window.confirm('Are you sure you want to mark this donation as unavailable?');

                             if (confirmed) {
                               onUnavailable(donation.id);
                               }
                            }
                        }} disabled={!donation.available}>

                    {donation.available ? 'Mark unavailable' : 'Unavailable'}
                </button>
                </div>
              ) : (
                <button className="button" onClick={() => onRequest(donation.id)}> Request this food </button> )}
            </div>
          </article>
        );
      })}
    </div>
  );
}

function RequestList({ requests, isDonor, onUpdate }) {
  if (!requests.length) {
    return <p className="empty-state">No requests to show yet.</p>;
  }

  return (
    <div className="request-list">
      {requests.map((request) => (
        <article className="request-card" key={request.id}>
          <div>
            <h2>{request.donationTitle}</h2>
            <p>{isDonor ? `Requested by ${request.receiverName}` : `Quantity: ${request.quantity} ${request.unit}`}</p>
            <p>Status: <strong>{request.status}</strong></p>
          </div>

          {isDonor && request.status === 'PENDING' && (
            <div className="request-actions">
              <button onClick={() => onUpdate(request.id, 'APPROVED')}>Approve</button>
              <button onClick={() => onUpdate(request.id, 'REJECTED')}>Reject</button>
            </div>
          )}
        </article>
      ))}
    </div>
  );
}
