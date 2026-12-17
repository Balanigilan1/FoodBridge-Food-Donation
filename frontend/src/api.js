// Keep the backend address in one place so it is easy to change later.
export const API_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';

// The backend checks this token for pages that need a logged-in user.
export function getToken() {
  return localStorage.getItem('foodbridgeToken');
}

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

// Read the response body and show the backend's message when something fails.
export async function readResponse(response) {
  const text = await response.text();
  const data = text ? JSON.parse(text) : null;

  if (!response.ok) {
    throw new Error(data?.message || data?.detail || data?.error || `Request failed (${response.status})`);
  }

  return data;
}
