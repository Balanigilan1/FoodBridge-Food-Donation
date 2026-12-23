import { useEffect ,useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { API_URL, getHeaders, readResponse } from '../api';
import { useAuth } from '../context/AuthContext';
import LocationPicker from '../components/LocationPicker';

const BUSINESS_TIME_ZONE = 'Asia/Kolkata';

function getBusinessDate(value = new Date()) {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: BUSINESS_TIME_ZONE,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit'
  }).formatToParts(value);
  const part = (type) => parts.find((item) => item.type === type)?.value || '';
  return `${part('year')}-${part('month')}-${part('day')}`;
}

function getBusinessTime(value = new Date()) {
  const parts = new Intl.DateTimeFormat('en-GB', {
    timeZone: BUSINESS_TIME_ZONE,
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23'
  }).formatToParts(value);
  const part = (type) => parts.find((item) => item.type === type)?.value || '00';
  return `${part('hour')}:${part('minute')}`;
}

function addMinutesToTime(time, minutes) {
  if (!time) return '';
  const [hours, mins] = time.slice(0, 5).split(':').map(Number);
  const total = Math.min(23 * 60 + 59, hours * 60 + mins + minutes);
  return `${String(Math.floor(total / 60)).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;
}

function subtractMinuteFromTime(time) {
  if (!time) return '';
  const [hours, mins] = time.slice(0, 5).split(':').map(Number);
  const total = Math.max(0, hours * 60 + mins - 1);
  return `${String(Math.floor(total / 60)).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;
}

function isPickupStartInFuture(date, time, now = new Date()) {
  if (!date || !time) return false;
  const today = getBusinessDate(now);
  if (date > today) return true;
  if (date < today) return false;
  return time.slice(0, 5) > getBusinessTime(now);
}

function isPickupWindowValid(startDate, startTime, endDate, endTime) {
  if (!startDate || !startTime || !endDate || !endTime) return false;
  return endDate > startDate || (endDate === startDate && endTime.slice(0, 5) > startTime.slice(0, 5));
}

export default function DashboardPage() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [activeMode, setActiveMode] = useState('RECEIVER');
  const isDonor = activeMode === 'DONOR';

  const [activeTab, setActiveTab] = useState('dashboard');
  const [donations, setDonations] = useState([]);
  const [requests, setRequests] = useState([]);
  const [city, setCity] = useState('');
  const [showForm, setShowForm] = useState(false);
  const [message, setMessage] = useState('');
  const [editingDonation, setEditingDonation]=useState(null);
  const [reschedulingDonation, setReschedulingDonation] = useState(null);
  const rescheduleFormRef = useRef(null);
  const [pickupOtps, setPickupOtps] = useState({});
  const [receiverLocation, setReceiverLocation] = useState(null);
  const [locationStatus, setLocationStatus] = useState('Waiting for location permission...');
  const [notifications, setNotifications] = useState([]);
  const [unreadNotificationCount, setUnreadNotificationCount] = useState(0);
  const [showNotifications, setShowNotifications] = useState(false);
  const notificationControlRef = useRef(null);
  const [clockNow, setClockNow] = useState(() => new Date());
  useEffect(() => {
  if (!showNotifications) return;

  function handleOutsideClick(event) {
    if (
      notificationControlRef.current &&
      !notificationControlRef.current.contains(event.target)
    ) {
      setShowNotifications(false);
    }
  }

  function handleEscapeKey(event) {
    if (event.key === 'Escape') {
      setShowNotifications(false);
    }
  }

  document.addEventListener('pointerdown', handleOutsideClick);
  document.addEventListener('keydown', handleEscapeKey);

  return () => {
    document.removeEventListener('pointerdown', handleOutsideClick);
    document.removeEventListener('keydown', handleEscapeKey);
  };
}, [showNotifications]);


async function loadNotifications() {
  try {
    const mode = activeMode;

    const [notificationResponse, countResponse] = await Promise.all([
      fetch(`${API_URL}/notifications?mode=${mode}`, {
        method: 'GET',
        headers: getHeaders(true)
      }),
      fetch(`${API_URL}/notifications/unread-count?mode=${mode}`, {
        method: 'GET',
        headers: getHeaders(true)
      })
    ]);

    const notificationData = await readResponse(notificationResponse);
    const countData = await readResponse(countResponse);

    // Prevent an old mode's response from replacing the current feed.
    if (mode !== activeMode) return;

    setNotifications(
      Array.isArray(notificationData) ? notificationData : []
    );

    setUnreadNotificationCount(
      Number(countData?.unreadCount || 0)
    );

  } catch (error) {
    console.error('Notification loading failed:', error);
  }
}



async function markNotificationRead(notificationId) {
  try {
    const mode = activeMode;

    const response = await fetch(
      `${API_URL}/notifications/${notificationId}/read?mode=${mode}`,
      {
        method: 'PATCH',
        headers: getHeaders(true)
      }
    );

    const updated = await readResponse(response);

    if (mode !== activeMode) return;

    setNotifications(previous =>
      previous.map(item =>
        item.id === notificationId ? updated : item
      )
    );

    setUnreadNotificationCount(previous =>
      Math.max(0, previous - 1)
    );

  } catch (error) {
    setMessage(error.message || 'Could not update the notification.');
  }
}



async function markAllNotificationsRead() {
  try {
    const mode = activeMode;

    const response = await fetch(
      `${API_URL}/notifications/read-all?mode=${mode}`,
      {
        method: 'PATCH',
        headers: getHeaders(true)
      }
    );

    await readResponse(response);

    if (mode !== activeMode) return;

    setNotifications(previous =>
      previous.map(item => ({ ...item, read: true }))
    );

    setUnreadNotificationCount(0);

  } catch (error) {
    setMessage(error.message || 'Could not mark notifications as read.');
  }
}


  function openNotification(notification) {
    if (!notification.read) {
      markNotificationRead(notification.id);
    }
    setShowNotifications(false);
    if (notification.foodRequestId) {
      openTab('requests');
    } else if (notification.donationId) {
      openTab(isDonor ? 'donations' : 'browse');
    }
  }

  useEffect(() => {
    const clockInterval = window.setInterval(() => setClockNow(new Date()), 15000);
    return () => window.clearInterval(clockInterval);
  }, []);
  useEffect(() => {
  if (!reschedulingDonation) return;

  rescheduleFormRef.current?.scrollIntoView({
    behavior: 'smooth',
    block: 'start'
  });
}, [reschedulingDonation]);

  useEffect(() => {
    loadNotifications();
    const notificationInterval = window.setInterval(loadNotifications, 30000);
    return () => window.clearInterval(notificationInterval);
  }, [isDonor]);

  function handleLogout() {
    logout();
    navigate('/login');
  }

  async function loadData() {
  const requestPath = isDonor
    ? '/requests/for-my-donations'
    : '/requests/mine';

  try {
    // Load donations
    if (isDonor) {
      const donationResponse = await fetch(`${API_URL}/donations/mine`, {
        method: 'GET',
        headers: getHeaders(true)
      });

      const donationData = await readResponse(donationResponse);
      setDonations(donationData);

    } else if (receiverLocation) {

      const params = new URLSearchParams({
        receiverLatitude: receiverLocation.latitude,
        receiverLongitude: receiverLocation.longitude
      });

      const donationResponse = await fetch(
        `${API_URL}/donations?${params.toString()}`,
        {
          method: 'GET',
          headers: getHeaders(true)
        }
      );

      const donationData = await readResponse(donationResponse);
      setDonations(donationData);

    } else {
      // Wait until receiver GPS location is available.
      setDonations([]);
    }

    // Load requests (existing functionality)
    const requestResponse = await fetch(`${API_URL}${requestPath}`, {
      method: 'GET',
      headers: getHeaders(true)
    });

    const requestData = await readResponse(requestResponse);
    setRequests(requestData);
    await loadNotifications();

  } catch (error) {
    setMessage(error.message || 'Could not load data. Check the backend and database.');
  }
}
  useEffect(() => {
  loadData();
}, [isDonor, receiverLocation]);

  useEffect(() => {
  // GPS tracking is only needed in Receiver mode.
  if (isDonor) {
    setReceiverLocation(null);
    return;
  }

  if (!navigator.geolocation) {
    setLocationStatus('Your browser does not support GPS location.');
    return;
  }

  setLocationStatus('Getting your current location...');

  const watchId = navigator.geolocation.watchPosition(
    (position) => {
      const latitude = position.coords.latitude;
      const longitude = position.coords.longitude;

      setReceiverLocation({
        latitude,
        longitude
      });

      setLocationStatus('Your live location is active.');
    },
    (error) => {
      setLocationStatus(
        'Location permission denied or unavailable. Please enable location access.'
      );
    },
    {
      enableHighAccuracy: true,
      maximumAge: 10000,
      timeout: 15000
    }
  );

  return () => {
    navigator.geolocation.clearWatch(watchId);
  };
}, [isDonor]);

  async function searchDonations() {
  if (!receiverLocation) {
    setMessage('Please enable your location to search for nearby donations.');
    return;
  }

  try {
    const params = new URLSearchParams({
      city: city,
      receiverLatitude: receiverLocation.latitude,
      receiverLongitude: receiverLocation.longitude
    });

    const response = await fetch(
      `${API_URL}/donations?${params.toString()}`,
      {
        method: 'GET',
        headers: getHeaders(true)
      }
    );

    const data = await readResponse(response);
    setDonations(data);

  } catch (error) {
    setMessage(error.message || 'Could not search donations. Please try again.');
  }
}

  async function sendRequest(donationId) {

  if (!receiverLocation) {
    setMessage('Please enable your location before requesting food.');
    return;
  }

  try {
    const response = await fetch(`${API_URL}/donations/${donationId}/requests`, {
      method: 'POST',
      headers: getHeaders(true),
      body: JSON.stringify({
        message: 'I would like to request this food donation.',
        receiverLatitude: receiverLocation.latitude,
        receiverLongitude: receiverLocation.longitude
      })
    });

    await readResponse(response);

    setMessage('Your request has been sent to the donor.');

    await loadData();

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

async function cancelRequest(requestId) {
  const confirmed = window.confirm(
    'Are you sure you want to cancel this food request?'
  );

  if (!confirmed) {
    return;
  }

  try {
    const response = await fetch(
      `${API_URL}/requests/${requestId}`,
      {
        method: 'DELETE',
        headers: getHeaders(true)
      }
    );

    await readResponse(response);

    setMessage('Your food request has been cancelled.');

    await loadData();

  } catch (error) {
    setMessage(error.message || 'Could not cancel the request.');
  }
}


  async function schedulePickup(requestId, pickupScheduledDate, pickupScheduledTime) {
  try {
    const response = await fetch(`${API_URL}/requests/${requestId}/schedule`, {
      method: 'POST',
      headers: getHeaders(true),
      body: JSON.stringify({
        pickupScheduledDate,
        pickupScheduledTime
      })
    });

    await readResponse(response);

    setMessage('Pickup appointment scheduled successfully.');

    await loadData();
  } catch (error) {
    setMessage(error.message || 'Could not schedule the pickup.');
  }
}

async function generatePickupOtp(requestId) {
  try {
    const response = await fetch(
      `${API_URL}/requests/${requestId}/generate-otp`,
      {
        method: 'POST',
        headers: getHeaders(true)
      }
    );

    const data = await readResponse(response);

    setPickupOtps(previous => ({
      ...previous,
      [requestId]: data
    }));

    setMessage('Pickup OTP generated successfully.');
  } catch (error) {
    setMessage(error.message || 'Could not generate pickup OTP.');
  }
}


async function getPickupOtpForReceiver(requestId) {
  try {
    const response = await fetch(
      `${API_URL}/requests/${requestId}/pickup-otp`,
      {
        method: 'GET',
        headers: getHeaders(true)
      }
    );

    const data = await readResponse(response);

    setPickupOtps(previous => ({
      ...previous,
      [requestId]: data
    }));

    setMessage('Pickup OTP retrieved successfully.');
    return data;
  } catch (error) {
    setMessage(error.message || 'Could not retrieve pickup OTP.');
  }
}


async function verifyPickupOtp(requestId, otp) {
  try {
    const response = await fetch(
      `${API_URL}/requests/${requestId}/verify-otp`,
      {
        method: 'POST',
        headers: getHeaders(true),
        body: JSON.stringify({ otp })
      }
    );

    await readResponse(response);

    setPickupOtps(previous => {
      const updated = { ...previous };
      delete updated[requestId];
      return updated;
    });

    setMessage('Pickup completed successfully! Food has been received.');

    await loadData();
  } catch (error) {
    setMessage(error.message || 'OTP verification failed.');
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
        quantity: Number(updatedData.quantity),
        pickupRadiusKm: Number(updatedData.pickupRadiusKm)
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
async function reschedulePickup(
  donationId,
  pickupAvailableDate,
  pickupStartTime,
  pickupEndTime
) {
  try {
    const response = await fetch(
      `${API_URL}/donations/${donationId}/reschedule-pickup`,
      {
        method: 'PUT',
        headers: getHeaders(true),
        body: JSON.stringify({
          pickupAvailableDate,
          pickupStartTime,
          pickupEndTime
        })
      }
    );

    await readResponse(response);

    setReschedulingDonation(null);
    setMessage('Pickup schedule updated successfully.');

    await loadData();
  } catch (error) {
    setMessage(error.message || 'Could not reschedule pickup.');
  }
}

  const pendingRequests = requests.filter(request => request.status === 'PENDING').length;
  const completedRequests = requests.filter(request => request.status === 'COMPLETED').length;
  const availableDonations = donations.filter(donation => donation.available).length;

  function openTab(tab) {
    setActiveTab(tab);
    setShowForm(false);
    setEditingDonation(null);
    setReschedulingDonation(null);
  }

  return (
    <main className="dashboard-page dashboard-shell">
      <aside className="dashboard-sidebar">
        <p className="brand sidebar-brand">♥<span>FoodBridge</span></p>
        <div className="sidebar-mode">
          <span className="sidebar-label">WORKSPACE MODE</span>
          <div className="sidebar-mode-buttons">
            <button className={isDonor ? 'active' : ''} onClick={() => {
              setActiveMode('DONOR');
              openTab('dashboard');
            }}>Donor</button>
            <button className={!isDonor ? 'active' : ''} onClick={() => {
              setActiveMode('RECEIVER');
              openTab('dashboard');
            }}>Receiver</button>
          </div>
        </div>

        <nav className="sidebar-nav" aria-label="Dashboard navigation">
          <span className="sidebar-label">MENU</span>
          <button className={activeTab === 'dashboard' ? 'active' : ''} onClick={() => openTab('dashboard')}>▦ <span>Dashboard</span></button>
          {!isDonor && <button className={activeTab === 'browse' ? 'active' : ''} onClick={() => openTab('browse')}>⌕ <span>Browse Food</span></button>}
          {isDonor && <button className={activeTab === 'donations' ? 'active' : ''} onClick={() => openTab('donations')}>♧ <span>My Donations</span></button>}
          <button className={activeTab === 'requests' ? 'active' : ''} onClick={() => openTab('requests')}>{isDonor ? '♧' : '☷'} <span>{isDonor ? 'Incoming Requests' : 'My Requests'}</span></button>
          <Link to="/profile">♙ <span>My Profile</span></Link>
        </nav>

        <div className="sidebar-bottom">
          <Link to="/profile">⚙ <span>Settings / Profile</span></Link>
          <div className="sidebar-user">
            <div className="sidebar-avatar">{user.fullName?.charAt(0)?.toUpperCase()}</div>
            <div className="sidebar-user-copy"><strong>{user.fullName}</strong><small>{user.role}</small></div>
          </div>
          <button className="sidebar-logout" onClick={handleLogout}>↪ Sign out</button>
        </div>
      </aside>

      <section className="dashboard-main">
        <header className="dashboard-topbar">
          <div><span className="topbar-kicker">FOOD SHARING COMMUNITY</span><strong>{isDonor ? 'Donor Workspace' : 'Receiver Workspace'}</strong></div>
          <div className="topbar-actions">
            <div className="notification-control" ref={notificationControlRef}>
              <button
                type="button"
                className="button button-light notification-toggle"
                aria-label={`Notifications${unreadNotificationCount ? `, ${unreadNotificationCount} unread` : ''}`}
                aria-expanded={showNotifications}
                onClick={() => {
                  setShowNotifications(previous => !previous);
                  if (!showNotifications) loadNotifications();
                }}
              >
                <span aria-hidden="true">♢</span> Notifications
                {unreadNotificationCount > 0 && <span className="notification-count">{unreadNotificationCount > 99 ? '99+' : unreadNotificationCount}</span>}
              </button>
              {showNotifications && (
                <section className="notification-panel" aria-label="Your notifications">
                  <div className="notification-panel-heading">
                    <strong>Notifications</strong>
                    {unreadNotificationCount > 0 && (
                      <button type="button" className="text-action" onClick={markAllNotificationsRead}>Mark all as read</button>
                    )}
                  </div>
                  {notifications.length === 0 ? (
                    <p className="empty-state">You have no notifications yet.</p>
                  ) : (
                    <div className="notification-items">
                      {notifications.map(notification => (
                        <button
                          type="button"
                          key={notification.id}
                         className={`notification-item${notification.read ? '' : ' unread'}${isDonor ? ' donor-notification' : ''}`}
                          onClick={() => openNotification(notification)}
                        >
                          <span className="notification-item-title">{notification.title}</span>
                          <span>{notification.message}</span>
                          <small>{notification.createdAt ? new Date(notification.createdAt).toLocaleString('en-IN', { timeZone: BUSINESS_TIME_ZONE }) : ''}</small>
                        </button>
                      ))}
                    </div>
                  )}
                </section>
              )}
            </div>
            <Link className="button button-light" to="/profile">My Profile</Link>
            <button className="button button-light" onClick={handleLogout}>Logout</button>
          </div>
        </header>

        <section className="dashboard-content dashboard-content-modern">
          {activeTab === 'dashboard' ? (
            <>
              <section className="dashboard-welcome">
                <div className="welcome-copy">
                  <p className="eyebrow">YOUR FOODBRIDGE WORKSPACE</p>
                  <h1>Welcome back, {user.fullName.split(' ')[0]}!</h1>
                  <p>{isDonor
                    ? 'Share surplus food, manage donations, and help your community.'
                    : 'Discover food donations nearby and track your requests.'}</p>
                  <div className="welcome-actions">
                    {isDonor
                      ? <button className="button" onClick={() => { openTab('donations'); setShowForm(true); }}>＋ Add Donation</button>
                      : <button className="button" onClick={() => openTab('browse')}>⌕ Browse Food</button>}
                    <button className="button button-light" onClick={() => openTab('requests')}>{isDonor ? 'Incoming Requests' : 'My Requests'}</button>
                  </div>
                </div>
                <div className="welcome-art" aria-hidden="true">🥗</div>
              </section>

              {message && <p className="notice">{message}</p>}

              {!isDonor && (
  <p className="notice">
    📍 {locationStatus}
  </p>
)}

              {isDonor && showForm && (
                <DonationForm
                  currentTime={clockNow}
                  onSaved={() => {
                    setShowForm(false);
                    loadData();
                    setMessage('Donation published.');
                  }}
                />
              )}
              {isDonor && editingDonation && (
                <DonationForm
                  currentTime={clockNow}
                  initialDonation={editingDonation}
                  isEditing={true}
                  onCancel={() => setEditingDonation(null)}
                  onSaved={(updatedData) => updateDonation(editingDonation.id, updatedData)}
                />
              )}
             {isDonor && reschedulingDonation && (
  <div
    ref={rescheduleFormRef}
    style={{ scrollMarginTop: '25px' }}
  >
    <PickupRescheduleForm
      donation={reschedulingDonation}
      onCancel={() => setReschedulingDonation(null)}
      onSaved={(pickupAvailableDate, pickupStartTime, pickupEndTime) =>
        reschedulePickup(
          reschedulingDonation.id,
          pickupAvailableDate,
          pickupStartTime,
          pickupEndTime
        )
      }
    />
  </div>
)}
              <section className="dashboard-stat-grid" aria-label="Dashboard statistics">
                <article className="stat-card stat-green"><span className="stat-icon">♧</span><p>{isDonor ? 'My Donations' : 'Available Food'}</p><strong>{isDonor ? donations.length : availableDonations}</strong><small>{isDonor ? 'Total listed donations' : 'Food listings available'}</small></article>
                <article className="stat-card stat-blue"><span className="stat-icon">◷</span><p>Pending Requests</p><strong>{pendingRequests}</strong><small>Waiting for a response</small></article>
                <article className="stat-card stat-purple"><span className="stat-icon">✓</span><p>Completed Requests</p><strong>{completedRequests}</strong><small>Successfully completed</small></article>
                <article className="stat-card stat-amber"><span className="stat-icon">♡</span><p>{isDonor ? 'Available Donations' : 'Food Requested'}</p><strong>{isDonor ? availableDonations : requests.length}</strong><small>{isDonor ? 'Currently available' : 'Your total requests'}</small></article>
              </section>

              <section className="dashboard-overview-grid">
                <article className="overview-panel">
                  <div className="overview-panel-heading"><div><h2>{isDonor ? 'My Food Donations' : 'Available Food'}</h2><p>{isDonor ? 'Your recently published food listings' : 'Food listings ready to be shared'}</p></div><button className="text-action" onClick={() => openTab(isDonor ? 'donations' : 'browse')}>View all →</button></div>
                  {isDonor ? (
                    <DonationList donations={donations.slice(0, 4)} isDonor={isDonor} onRequest={sendRequest} onUnavailable={markUnavailable} onEdit={(donation) => { setEditingDonation(donation); window.scrollTo({ top: 0, behavior: 'smooth' }); }} onStartReschedule={(donation) => setReschedulingDonation(donation)} completedDonationIds={requests.filter(request => request.status === 'COMPLETED').map(request => request.donationId)} />
                  ) : (
                    <DonationList donations={donations.slice(0, 4)} isDonor={isDonor} onRequest={sendRequest} onUnavailable={markUnavailable} onEdit={() => {}} completedDonationIds={[]} />
                  )}
                </article>
                <article className="overview-panel overview-requests">
                  <div className="overview-panel-heading"><div><h2>{isDonor ? 'Recent Incoming Requests' : 'My Recent Requests'}</h2><p>Recent activity and request status</p></div><button className="text-action" onClick={() => openTab('requests')}>View all →</button></div>
                  <RequestList
  requests={requests.slice(0, 4)}
  isDonor={isDonor}
  onUpdate={updateRequest}
  onSchedule={schedulePickup}
  pickupOtps={pickupOtps}
  onGenerateOtp={generatePickupOtp}
  onGetPickupOtp={getPickupOtpForReceiver}
  onVerifyPickupOtp={verifyPickupOtp}
  onCancel={cancelRequest}
/>
                </article>
              </section>

              <section className="quick-actions-panel">
                <div className="overview-panel-heading"><div><h2>Quick Actions</h2><p>Common tasks and shortcuts</p></div></div>
                <div className="quick-actions-grid">
                  <button onClick={() => { if (isDonor) { openTab('donations'); setShowForm(true); } else openTab('browse'); }}><span>＋</span><strong>{isDonor ? 'Add Donation' : 'Browse Food'}</strong><small>{isDonor ? 'Publish surplus food' : 'Find food nearby'}</small></button>
                  <button onClick={() => openTab('requests')}><span>☷</span><strong>{isDonor ? 'Manage Requests' : 'My Requests'}</strong><small>Check request updates</small></button>
                  <Link to="/profile"><span>♙</span><strong>My Profile</strong><small>Manage your account</small></Link>
                  <button onClick={() => openTab(isDonor ? 'donations' : 'browse')}><span>↗</span><strong>{isDonor ? 'My Donations' : 'Explore Food'}</strong><small>Open food listings</small></button>
                </div>
              </section>
            </>
          ) : (
            <>
              <p className="eyebrow">{isDonor ? 'DONOR WORKSPACE' : 'RECEIVER WORKSPACE'}</p>
              <h1>{activeTab === 'donations' ? 'My Food Donations' : activeTab === 'requests' ? (isDonor ? 'Incoming Requests' : 'My Requests') : 'Available Food Donations'}</h1>
              <p className="muted">{isDonor ? 'Manage your published donations and receiver requests.' : 'Find available food in your community and track your requests.'}</p>

              {message && <p className="notice">{message}</p>}

              {isDonor && activeTab === 'donations' && (
                <div className="section-heading">
                  <h2>Food donations</h2>
                  <button className="button" onClick={() => setShowForm(!showForm)}>{showForm ? 'Close form' : 'Add donation'}</button>
                </div>
              )}

              {!isDonor && activeTab === 'browse' && (
                <div className="search-row">
                  <input value={city} onChange={(event) => setCity(event.target.value)} placeholder="Search by city or district" />
                  <button className="button" onClick={searchDonations}>Search</button>
                </div>
              )}

              {showForm && <DonationForm currentTime={clockNow} onSaved={() => { setShowForm(false); loadData(); setMessage('Donation published.'); }} />}
              {editingDonation && <DonationForm currentTime={clockNow} initialDonation={editingDonation} isEditing={true} onCancel={() => setEditingDonation(null)} onSaved={(updatedData) => updateDonation(editingDonation.id, updatedData)} />}
            {reschedulingDonation && (
  <div
    ref={rescheduleFormRef}
    style={{ scrollMarginTop: '25px' }}
  >
    <PickupRescheduleForm
      donation={reschedulingDonation}
      onCancel={() => setReschedulingDonation(null)}
      onSaved={(pickupAvailableDate, pickupStartTime, pickupEndTime) =>
        reschedulePickup(
          reschedulingDonation.id,
          pickupAvailableDate,
          pickupStartTime,
          pickupEndTime
        )
      }
    />
  </div>
)}
              {activeTab === 'requests' ? (
                <RequestList requests={requests} isDonor={isDonor} onUpdate={updateRequest} onSchedule={schedulePickup} pickupOtps={pickupOtps} onGenerateOtp={generatePickupOtp} onGetPickupOtp={getPickupOtpForReceiver}
  onVerifyPickupOtp={verifyPickupOtp} onCancel={cancelRequest}
 />
              ) : (
                <DonationList donations={donations} isDonor={isDonor} onRequest={sendRequest} onUnavailable={markUnavailable} onEdit={(donation) => { setShowForm(false); setEditingDonation(donation); window.scrollTo({ top: 0, behavior: 'smooth' }); }} onStartReschedule={(donation) => setReschedulingDonation(donation)} completedDonationIds={isDonor ? requests.filter(request => request.status === 'COMPLETED').map(request => request.donationId) : []} />
              )}
            </>
          )}
        </section>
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
  'Kanchipuram',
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
  'Villupuram',
  'Virudhunagar'
];

function DonationForm({ onSaved, initialDonation = null, isEditing = false, onCancel, currentTime = new Date() }) {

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
pickupLongitude: initialDonation?.pickupLongitude ?? '',
pickupRadiusKm: initialDonation?.pickupRadiusKm ?? 20,
pickupAvailableDate: initialDonation?.pickupAvailableDate || '',
    pickupStartTime: initialDonation?.pickupStartTime?.slice(0, 5) || '',
    pickupEndTime: initialDonation?.pickupEndTime?.slice(0, 5) || ''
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


if (!form.pickupAvailableDate || !form.expiryDate) {
  setError('Please select both the available pickup date and expiry date.');
  return;
}

const today = getBusinessDate();
if (form.pickupAvailableDate < today) {
  setError('Available pickup date cannot be in the past.');
  return;
}

if (form.expiryDate < form.pickupAvailableDate) {
  setError('Expiry date must be the same as or later than the available pickup date.');
  return;
}

if (!form.pickupStartTime || !form.pickupEndTime) {
  setError('Please select both pickup start time and pickup end time.');
  return;
}

if (!isPickupStartInFuture(form.pickupAvailableDate, form.pickupStartTime)) {
  setError('If the available pickup date is today, pickup start time must be later than the current time.');
  return;
}

if (!isPickupWindowValid(form.pickupAvailableDate, form.pickupStartTime, form.expiryDate, form.pickupEndTime)) {
  setError('Pickup end date and time must be later than pickup start date and time.');
  return;
}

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
            quantity: Number(form.quantity),
            pickupRadiusKm: Number(form.pickupRadiusKm)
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
          Quantity
          <input type="number"  name="quantity" min="0.1" step="0.1" value={form.quantity} onChange={handleChange} required />
        </label>



        <label>
  Available pickup date
  <input
    type="date"
    name="pickupAvailableDate"
    min={getBusinessDate(currentTime)}
    max={form.expiryDate || undefined}
    value={form.pickupAvailableDate}
    onChange={handleChange}
    required
  />
</label>

 <label>
          Expiry date
          <input
            type="date"
            name="expiryDate"
            min={form.pickupAvailableDate || getBusinessDate(currentTime)}
            value={form.expiryDate}
            onChange={handleChange}
            required
          />
        </label>


<div className="pickup-time-window">
  <div className="pickup-time-heading">
    <div>
      <h3>Pickup Time Window</h3>
      <p>Set the time when receivers can collect the food.</p>
    </div>
    <span className="pickup-time-icon">◷</span>
  </div>

  <div className="pickup-time-fields">
    <label className="pickup-time-card pickup-start-card">
      <span className="pickup-time-label">◉ Pickup starts</span>
      <input
        type="time"
        name="pickupStartTime"
        min={form.pickupAvailableDate === getBusinessDate(currentTime) ? addMinutesToTime(getBusinessTime(currentTime), 1) : undefined}
        value={form.pickupStartTime}
        onChange={handleChange}
        required
      />
      <small>Receivers can start collecting from this time.</small>
    </label>

    <label className="pickup-time-card pickup-end-card">
      <span className="pickup-time-label">⚑ Pickup ends</span>
      <input
        type="time"
        name="pickupEndTime"
        min={form.expiryDate === form.pickupAvailableDate && form.pickupStartTime ? addMinutesToTime(form.pickupStartTime, 1) : undefined}
        value={form.pickupEndTime}
        onChange={handleChange}
        required
      />
      <small>Last available time for pickup.</small>
    </label>
  </div>
</div>


 <label>
  Receiver Distance Radius

  <select
    name="pickupRadiusKm"
    value={form.pickupRadiusKm}
    onChange={handleChange}
    required
  >
    <option value={10}>10 km</option>
    <option value={20}>20 km</option>
    <option value={30}>30 km</option>
  </select>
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
  onEdit,
  onStartReschedule,
  completedDonationIds = []

}) {
  if (!donations.length) {
    return <p className="empty-state">No food listings to show yet.</p>;
  }

  return (
    <div className="card-grid">
      {donations.map((donation) => {
        const createdTime = Number(donation.createdAtEpoch);
        const elapsedTime = Date.now() - createdTime;
        const isCompleted = completedDonationIds.includes(donation.id);
        const canEdit =
          !donation.pickupScheduleUpdatedAt &&
          !donation.expired &&
          !isCompleted &&
          Number.isFinite(createdTime) &&
          elapsedTime >= 0 &&
          elapsedTime < 20 * 60 * 1000;
        const canEditReschedule =
          !donation.expired &&
          !isCompleted &&
          Boolean(donation.canReschedulePickup || donation.pickupTimeEnded || donation.scheduleEditWindowActive);
        const editingPeriodEnded =
          !donation.pickupScheduleUpdatedAt &&
          !canEdit &&
          !donation.pickupTimeEnded &&
          !donation.expired &&
          !isCompleted;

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

              {!isDonor && (
  <div className="receiver-pickup-info">
    <p>
      <strong>Pickup available date:</strong>{' '}
      {donation.pickupAvailableDate || 'Not specified'}
    </p>

    <p>
      <strong>Pickup time:</strong>{' '}
      {donation.pickupStartTime
        ? donation.pickupStartTime.slice(0, 5)
        : '--'}
      {' - '}
      {donation.pickupEndTime
        ? donation.pickupEndTime.slice(0, 5)
        : '--'}
    </p>
  </div>
)}

             {isDonor ? (
                <>
                  {donation.pickupTimeEnded && !donation.expired && !isCompleted && (
                    <p className="notice">
                      Pickup time ended. You can reschedule before the food expiry date.
                    </p>
                  )}
                  {isCompleted && <p className="notice">This donation has been completed and cannot be reopened.</p>}
                  {donation.expired && <p className="notice">Food expired. This donation is permanently unavailable.</p>}
                  {donation.scheduleEditWindowActive && !isCompleted && !donation.expired && (
                    <p className="notice">Your 2-minute pickup schedule editing period is active.</p>
                  )}



<div className="donation-actions">

  {isCompleted ? (

    /* Completed donation: show only one button */
    <button
      type="button"
      className="button donation-edit-status status-completed"
      disabled
    >
      Completed
    </button>

  ) : donation.expired ? (

    /* Expired donation: show only one button */
    <button
      type="button"
      className="button donation-edit-status status-expired"
      disabled
    >
      Expired
    </button>

  ) : !donation.available ? (

    /* Manually unavailable: show only one button */
    <button
      type="button"
      className="button donation-availability-status status-unavailable"
      disabled
    >
      Unavailable
    </button>

  ) : donation.pickupTimeEnded ? (

    /* Pickup time ended: show only one button */
    <button
      type="button"
      className="button donation-availability-status status-pickup-ended"
      disabled
    >
      Unavailable
    </button>

  ) : (

    /* Active donation: retain existing actions */
    <>

      <button
        type="button"
        className={`button donation-edit-status ${
          canEdit ? 'status-editable' : ''
        }`}
        onClick={() => onEdit(donation)}
        disabled={!canEdit}
        title={
          canEdit
            ? 'Edit this donation during the initial 20-minute period'
            : 'Editing is no longer available'
        }
      >
        {canEdit
          ? 'Edit Donation'
          : donation.pickupScheduleUpdatedAt || editingPeriodEnded
            ? 'Editing period ended'
            : 'Edit unavailable'}
      </button>

      {canEditReschedule && (
        <button
          type="button"
          className="button button-light"
          onClick={() => onStartReschedule?.(donation)}
        >
          {donation.scheduleEditWindowActive
            ? 'Edit Pickup Schedule'
            : 'Reschedule Pickup'}
        </button>
      )}

      <button
        type="button"
        className="button donation-availability-status status-mark-unavailable"
        onClick={() => {
          const confirmed = window.confirm(
            'Are you sure you want to mark this donation as unavailable?'
          );

          if (confirmed) {
            onUnavailable(donation.id);
          }
        }}
      >
        Mark unavailable
      </button>

    </>
  )}

</div>


</>
) : (
                <button className="button" onClick={() => onRequest(donation.id)}> Request this food </button> )}
            </div>
          </article>
        );
      })}
    </div>
  );
}


function RequestList({
  requests,
  isDonor,
  onUpdate,
  onSchedule,
  onCancel,
  pickupOtps,
  onGenerateOtp,
  onGetPickupOtp,
  onVerifyPickupOtp
}) {
  const [pickupDates, setPickupDates] = useState({});
  const [pickupTimes, setPickupTimes] = useState({});
  const [enteredOtps, setEnteredOtps] = useState({});
  const [rejectingRequestId, setRejectingRequestId] = useState(null);
  const currentBusinessDate = getBusinessDate();
  const currentBusinessTime = getBusinessTime();

  if (!requests.length) {
    return <p className="empty-state">No requests to show yet.</p>;
  }

  return (
    <div className="request-list">
      {requests.map((request) => {
        const pickupScheduleStarted = Boolean(
  request.pickupScheduledDate || request.pickupScheduledTime
);
        const hasPickupAvailability =
          request.pickupAvailableDate &&
          request.pickupStartTime &&
          request.pickupEndTime;

        const selectedDate =
          pickupDates[request.id] ??
          request.pickupAvailableDate ??
          '';

        const requestedStartTime = request.pickupStartTime
          ? request.pickupStartTime.slice(0, 5)
          : '';
        const selectedTime =
          pickupTimes[request.id] ??
          (selectedDate === currentBusinessDate && requestedStartTime <= currentBusinessTime
            ? addMinutesToTime(currentBusinessTime, 1)
            : requestedStartTime);

        const scheduleMinTime = selectedDate === request.pickupAvailableDate
          ? requestedStartTime
          : undefined;
        const effectiveMinTime = selectedDate === currentBusinessDate
          ? [scheduleMinTime, addMinutesToTime(currentBusinessTime, 1)].filter(Boolean).sort().at(-1)
          : scheduleMinTime;
        const scheduleMaxTime = selectedDate === request.expiryDate
          ? subtractMinuteFromTime(request.pickupEndTime)
          : undefined;
        const scheduleIsValid =
          Boolean(selectedDate && selectedTime) &&
          selectedDate >= request.pickupAvailableDate &&
          selectedDate <= request.expiryDate &&
          (selectedDate !== request.pickupAvailableDate || selectedTime >= requestedStartTime) &&
          (selectedDate !== request.expiryDate || selectedTime < request.pickupEndTime.slice(0, 5)) &&
          (selectedDate > currentBusinessDate || (selectedDate === currentBusinessDate && selectedTime > currentBusinessTime));

        return (
          <article className="request-card" key={request.id}>
            <div>
              <h2>{request.donationTitle}</h2>

              <p>
                {isDonor
                  ? `Requested by ${request.receiverName}`
                  : `Quantity: ${request.quantity} ${request.unit}`}
              </p>

              <p>
                Status: <strong>{request.status}</strong>
              </p>
              {isDonor &&
 request.status === 'APPROVED' &&
 request.pickupScheduledDate &&
 request.pickupScheduledTime &&
 request.canGeneratePickupOtp !== false && (
  <div className="pickup-otp-section">
    <h3>Pickup Verification</h3>

    <p>
      The receiver has scheduled the pickup.
      Generate an OTP when the receiver arrives at your location.
    </p>

    <button
  type="button"
  className="button"
  onClick={() => onGenerateOtp(request.id)}
>
  {pickupOtps?.[request.id] || request.otpGenerated
    ? 'Generate New OTP'
    : 'Generate Pickup OTP'}
</button>

    {pickupOtps?.[request.id] && (
      <div className="generated-otp">
        <p>Your Pickup OTP:</p>

        <h2>{pickupOtps[request.id].pickupOtp}</h2>

        <p>
          Valid until: {pickupOtps[request.id].expiresAt}
        </p>

        <small>
          Share this OTP with the receiver only when they arrive.
        </small>
      </div>
    )}
  </div>
)}
            </div>
{isDonor && request.status === 'PENDING' && (
  <div className="request-actions">
    {request.canApprove !== false && (
      <button
        type="button"
        className="button"
        onClick={() => onUpdate(request.id, 'APPROVED')}
      >
        Approve
      </button>
    )}

    {request.canReject !== false && (
      <button
        type="button"
        className="button button-danger"
        onClick={() => setRejectingRequestId(request.id)}
      >
        Reject
      </button>
    )}
  </div>
)}
{isDonor && rejectingRequestId === request.id && (
  <div className="reject-confirmation" role="alertdialog" aria-label="Confirm request rejection">
    <p>Are you sure you want to reject this food request?</p>
    <div className="request-actions">
      <button
        type="button"
        className="button button-danger"
        onClick={() => {
          setRejectingRequestId(null);
          onUpdate(request.id, 'REJECTED');
        }}
      >
        Yes, Reject Request
      </button>
      <button
        type="button"
        className="button button-light"
        onClick={() => setRejectingRequestId(null)}
      >
        No, Keep Pending
      </button>
    </div>
  </div>
)}

{!isDonor &&
  (request.status === 'PENDING' || request.status === 'APPROVED') && (
    <div className="request-actions">
      <button
        type="button"
        className="button button-danger"
        disabled={pickupScheduleStarted || request.canCancel === false}
        title={
          pickupScheduleStarted
            ? 'You cannot cancel after confirming the pickup schedule.'
            : 'Cancel this food request'
        }
        onClick={() => onCancel(request.id)}
      >
        Cancel Request
      </button>
    </div>
  )}
            {!isDonor && request.status === 'APPROVED' && (
              <div className="pickup-schedule">
                <h3>Schedule Your Pickup</h3>

                {request.pickupScheduledDate &&
                 request.pickupScheduledTime ? (
                  <div>
                    <p>
                      <strong>Pickup appointment confirmed!</strong>
                    </p>

                    <p>
                      Date: {request.pickupScheduledDate}
                    </p>

                    <p>
                      Time: {request.pickupScheduledTime.slice(0, 5)}
                    </p>
                    {request.canGetDirections && (
  <button
    type="button"
    className="button"
    onClick={() => {
      const hasCoordinates =
        request.pickupLatitude !== null &&
        request.pickupLatitude !== undefined &&
        request.pickupLongitude !== null &&
        request.pickupLongitude !== undefined &&
        Number.isFinite(Number(request.pickupLatitude)) &&
        Number.isFinite(Number(request.pickupLongitude));

      const destination = hasCoordinates
        ? `${request.pickupLatitude},${request.pickupLongitude}`
        : [request.pickupAddress, request.pickupCity]
            .filter(Boolean)
            .join(', ');

      if (!destination.trim()) {
        window.alert(
          'Pickup location is not available yet. Please contact the donor.'
        );
        return;
      }

      const mapsUrl =
        `https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(destination)}&travelmode=driving`;

      window.open(mapsUrl, '_blank', 'noopener,noreferrer');
    }}
  >
    Get Directions
  </button>
)}
                  </div>
                ) : request.canConfirmPickupSchedule === false ? (
                  <p>The pickup window has ended or is no longer available. This request cannot be scheduled.</p>
                ) : !hasPickupAvailability ? (
                  <p>
                    The donor has not configured pickup availability yet.
                  </p>
                ) : (
                  <>
                    <p>
                      Visit the donor's location during the available
                      pickup period.
                    </p>

                    <p>
                      Available date: {request.pickupAvailableDate}
                    </p>

                    <p>
                      Available time: {request.pickupStartTime.slice(0, 5)}
                      {' - '}
                      {request.pickupEndTime.slice(0, 5)}
                    </p>

                    <label>
                      Choose pickup date
                    </label>

                    <input
                      type="date"
                      value={selectedDate}
                      min={request.pickupAvailableDate > currentBusinessDate ? request.pickupAvailableDate : currentBusinessDate}
                      max={request.expiryDate}
                      onChange={(event) => {
                        setPickupDates((previous) => ({
                          ...previous,
                          [request.id]: event.target.value
                        }));
                        setPickupTimes((previous) => ({ ...previous, [request.id]: undefined }));
                      }}
                    />

                    <label>
                      Choose pickup time
                    </label>

                    <input
                      type="time"
                      value={selectedTime}
                      min={effectiveMinTime}
                      max={scheduleMaxTime}
                      onChange={(event) =>
                        setPickupTimes((previous) => ({
                          ...previous,
                          [request.id]: event.target.value
                        }))
                      }
                    />

                    <button
                      disabled={!scheduleIsValid}
                      onClick={() =>
                        onSchedule(
                          request.id,
                          selectedDate,
                          selectedTime
                        )
                      }
                    >
                      Confirm Pickup Schedule
                    </button>
                  </>
                )}
              </div>
            )}
            {!isDonor &&
  request.status === 'APPROVED' &&
  request.pickupScheduledDate &&
  request.pickupScheduledTime && (
    <div className="pickup-otp-section">
      <h3>Pickup Verification</h3>

      <p>
  When you arrive at the donor's location, ask the donor
  to tell you the OTP. Enter it manually below.
</p>

{request.otpGenerated ? (
  <button
    type="button"
    className="button"
    onClick={async () => {
      const data = await onGetPickupOtp(request.id);

      if (data?.otpAvailable) {
        // Always open with an empty OTP input.
        setEnteredOtps(previous => ({
          ...previous,
          [request.id]: ''
        }));
      }
    }}
  >
    Get Pickup OTP
  </button>
) : (
  <p>Waiting for the donor to generate the pickup OTP.</p>
)}

      {pickupOtps?.[request.id] && (
        <div className="receiver-otp-verification">
          <label>
            Enter Pickup OTP

            <input
              type="text"
              inputMode="numeric"
              maxLength="6"
              placeholder="Enter 6-digit OTP"
              value={enteredOtps[request.id] || ''}
              onChange={(event) =>
                setEnteredOtps(previous => ({
                  ...previous,
                  [request.id]: event.target.value.replace(/\D/g, '').slice(0, 6)
                }))
              }
            />
          </label>

          <button
  type="button"
  className="button"
  disabled={
    (enteredOtps[request.id] || '').length !== 6
  }
  onClick={() =>
    onVerifyPickupOtp(
      request.id,
      enteredOtps[request.id]
    )
  }
>
  Verify OTP
</button>
        </div>
      )}
    </div>
  )}
          </article>
        );
      })}
    </div>
  );
}
function PickupRescheduleForm({ donation, onCancel, onSaved }) {
  const [pickupAvailableDate, setPickupAvailableDate] = useState(
    donation.pickupAvailableDate || ''
  );

  const [pickupStartTime, setPickupStartTime] = useState(
    donation.pickupStartTime?.slice(0, 5) || ''
  );

  const [pickupEndTime, setPickupEndTime] = useState(
    donation.pickupEndTime?.slice(0, 5) || ''
  );

  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const today = getBusinessDate();
  const nowTime = getBusinessTime();

  function handleSubmit(event) {
    event.preventDefault();
    setError('');

    if (!pickupAvailableDate || !pickupStartTime || !pickupEndTime) {
      setError('Please select the pickup date, start time, and end time.');
      return;
    }

    if (pickupAvailableDate < today || pickupAvailableDate > donation.expiryDate) {
      setError('New pickup date must be today or later and cannot be after the food expiry date.');
      return;
    }

    if (!isPickupStartInFuture(pickupAvailableDate, pickupStartTime)) {
      setError('New pickup start date and time must be later than the current time.');
      return;
    }

    if (!isPickupWindowValid(pickupAvailableDate, pickupStartTime, donation.expiryDate, pickupEndTime)) {
      setError('Pickup end date and time must be later than pickup start date and time.');
      return;
    }

    setSaving(true);
    Promise.resolve(onSaved(
      pickupAvailableDate,
      pickupStartTime,
      pickupEndTime
    )).catch((saveError) => {
      setError(saveError.message || 'Could not reschedule pickup.');
    }).finally(() => setSaving(false));
  }

  return (
    <form className="donation-form" onSubmit={handleSubmit}>
      <h2>Reschedule Pickup</h2>

      <p className="muted">
        Donation: {donation.title}
      </p>
      <p className="muted">
        Food expiry date remains {donation.expiryDate}. Choose a new pickup start date and time before that expiry.
      </p>

      <label>
        New pickup available date
        <input
          type="date"
          value={pickupAvailableDate}
          min={today}
          max={donation.expiryDate}
          onChange={(event) => setPickupAvailableDate(event.target.value)}
          required
        />
      </label>


<div className="pickup-time-window">
  <div className="pickup-time-heading">
    <div>
      <h3>New Pickup Time Window</h3>
      <p>Choose the updated collection time.</p>
    </div>
    <span className="pickup-time-icon">◷</span>
  </div>

  <div className="pickup-time-fields">
    <label className="pickup-time-card pickup-start-card">
      <span className="pickup-time-label">◉ New pickup starts</span>
      <input
        type="time"
        value={pickupStartTime}
        min={pickupAvailableDate === today ? addMinutesToTime(nowTime, 1) : undefined}
        onChange={(event) => setPickupStartTime(event.target.value)}
        required
      />
      <small>New collection starting time.</small>
    </label>

    <label className="pickup-time-card pickup-end-card">
      <span className="pickup-time-label">⚑ New pickup ends</span>
      <input
        type="time"
        value={pickupEndTime}
        min={pickupAvailableDate === donation.expiryDate && pickupStartTime ? addMinutesToTime(pickupStartTime, 1) : undefined}
        onChange={(event) => setPickupEndTime(event.target.value)}
        required
      />
      <small>Last available collection time.</small>
    </label>
  </div>
</div>


      {error && <p className="error-message">{error}</p>}

      <div className="edit-form-actions">
        <button className="button" type="submit" disabled={saving}>
          {saving ? 'Saving...' : 'Save New Pickup Schedule'}
        </button>

        <button
          className="button button-light"
          type="button"
          onClick={onCancel}
          disabled={saving}
        >
          Cancel
        </button>
      </div>
    </form>
  );
}
