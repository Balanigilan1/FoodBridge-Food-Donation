
// ============================================================
// FoodBridge - Central API Configuration and API Functions
// ============================================================

// Keep the backend address in one place.
// In production, the frontend uses the configured /api base URL.
export const API_URL =
  import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';


// ============================================================
// AUTHENTICATION HELPERS
// ============================================================

// Retrieve the existing FoodBridge JWT token.
export function getToken() {
  return localStorage.getItem('foodbridgeToken');
}


// Create request headers.
// includeToken = true adds the JWT Authorization header.
export function getHeaders(includeToken = false) {
  const headers = {
    'Content-Type': 'application/json'
  };

  if (includeToken) {
    const token = getToken();

    if (token) {
      headers.Authorization = `Bearer ${token}`;
    }
  }

  return headers;
}


// ============================================================
// COMMON RESPONSE HANDLER
// ============================================================

// Read backend responses safely.
// Supports JSON responses, empty responses and plain-text errors.
export async function readResponse(response) {
  const responseText = await response.text();

  let data = null;

  if (responseText) {
    try {
      data = JSON.parse(responseText);
    } catch {
      data = responseText;
    }
  }

  if (!response.ok) {
    const errorMessage =
      data?.message ||
      data?.detail ||
      data?.error ||
      (typeof data === 'string' ? data : null) ||
      `Request failed (${response.status})`;

    throw new Error(errorMessage);
  }

  return data;
}


// ============================================================
// COMMON API REQUEST FUNCTION
// ============================================================

// All reusable API functions use this function.
// Authentication is enabled by default.
async function apiRequest(
  endpoint,
  {
    method = 'GET',
    body,
    includeToken = true
  } = {}
) {
  const options = {
    method,
    headers: getHeaders(includeToken)
  };

  if (body !== undefined) {
    options.body = JSON.stringify(body);
  }

  const response = await fetch(`${API_URL}${endpoint}`, options);

  return readResponse(response);
}


// ============================================================
// DONATION API FUNCTIONS
// ============================================================


// Get all donations belonging to the logged-in donor.
export function getMyDonations() {
  return apiRequest('/donations/mine');
}


// Get nearby donations for the receiver.
//
// receiverLatitude and receiverLongitude are required
// by the existing DonationController.
export function getAvailableDonations({
  receiverLatitude,
  receiverLongitude,
  city
}) {
  const params = new URLSearchParams();

  params.set('receiverLatitude', receiverLatitude);
  params.set('receiverLongitude', receiverLongitude);

  if (city && city.trim()) {
    params.set('city', city.trim());
  }

  return apiRequest(`/donations?${params.toString()}`);
}


// Publish a new food donation.
export function createDonation(donationData) {
  return apiRequest('/donations', {
    method: 'POST',
    body: {
      ...donationData,
      quantity: Number(donationData.quantity),
      pickupRadiusKm: Number(donationData.pickupRadiusKm)
    }
  });
}


// Update an existing donation.
export function updateDonation(donationId, donationData) {
  return apiRequest(`/donations/${donationId}`, {
    method: 'PUT',
    body: {
      ...donationData,
      quantity: Number(donationData.quantity),
      pickupRadiusKm: Number(donationData.pickupRadiusKm)
    }
  });
}


// Mark a donation unavailable using the existing DELETE endpoint.
export function markDonationUnavailable(donationId) {
  return apiRequest(`/donations/${donationId}`, {
    method: 'DELETE'
  });
}


// Reschedule the pickup date and times.
//
// The existing backend keeps the original food expiry date.
// Only the pickup availability date and times are submitted.
export function rescheduleDonationPickup(
  donationId,
  pickupAvailableDate,
  pickupStartTime,
  pickupEndTime
) {
  return apiRequest(
    `/donations/${donationId}/reschedule-pickup`,
    {
      method: 'PUT',
      body: {
        pickupAvailableDate,
        pickupStartTime,
        pickupEndTime
      }
    }
  );
}


// ============================================================
// FOOD REQUEST API FUNCTIONS
// ============================================================


// Get requests made by the logged-in receiver.
export function getMyRequests() {
  return apiRequest('/requests/mine');
}


// Get incoming requests for the logged-in donor.
export function getIncomingRequests() {
  return apiRequest('/requests/for-my-donations');
}


// Receiver requests a food donation.
export function requestDonation(
  donationId,
  message,
  receiverLatitude,
  receiverLongitude
) {
  return apiRequest(`/donations/${donationId}/requests`, {
    method: 'POST',
    body: {
      message:
        message || 'I would like to request this food donation.',
      receiverLatitude,
      receiverLongitude
    }
  });
}


// Donor approves or rejects a pending request.
export function updateRequestStatus(requestId, status) {
  return apiRequest(`/requests/${requestId}/status`, {
    method: 'PATCH',
    body: {
      status
    }
  });
}


// Receiver cancels a request before pickup schedule confirmation.
export function cancelFoodRequest(requestId) {
  return apiRequest(`/requests/${requestId}`, {
    method: 'DELETE'
  });
}


// ============================================================
// PICKUP SCHEDULING API FUNCTIONS
// ============================================================


// Receiver confirms the pickup appointment.
export function schedulePickup(
  requestId,
  pickupScheduledDate,
  pickupScheduledTime
) {
  return apiRequest(`/requests/${requestId}/schedule`, {
    method: 'POST',
    body: {
      pickupScheduledDate,
      pickupScheduledTime
    }
  });
}


// ============================================================
// PICKUP OTP API FUNCTIONS
// ============================================================


// Donor generates the pickup OTP after schedule confirmation.
export function generatePickupOtp(requestId) {
  return apiRequest(`/requests/${requestId}/generate-otp`, {
    method: 'POST'
  });
}


// Receiver retrieves the generated OTP using the existing endpoint.
//
// Note: Actual permission and OTP security must be enforced
// by the backend RequestService and RequestController.
export function getPickupOtpForReceiver(requestId) {
  return apiRequest(`/requests/${requestId}/pickup-otp`);
}


// Receiver submits the OTP for verification.
export function verifyPickupOtp(requestId, otp) {
  return apiRequest(`/requests/${requestId}/verify-otp`, {
    method: 'POST',
    body: {
      otp
    }
  });
}


// ============================================================
// NOTIFICATION API FUNCTIONS
// ============================================================

// Retrieve notifications for the selected workspace mode.
export function getNotifications(mode) {
  return apiRequest(
    `/notifications?mode=${encodeURIComponent(mode)}`
  );
}

// Retrieve unread count for the selected workspace mode.
export function getUnreadNotificationCount(mode) {
  return apiRequest(
    `/notifications/unread-count?mode=${encodeURIComponent(mode)}`
  );
}

// Mark one notification as read in the selected mode.
export function markNotificationRead(notificationId, mode) {
  return apiRequest(
    `/notifications/${notificationId}/read?mode=${encodeURIComponent(mode)}`,
    {
      method: 'PATCH'
    }
  );
}

// Mark all notifications as read in the selected mode.
export function markAllNotificationsRead(mode) {
  return apiRequest(
    `/notifications/read-all?mode=${encodeURIComponent(mode)}`,
    {
      method: 'PATCH'
    }
  );
}
