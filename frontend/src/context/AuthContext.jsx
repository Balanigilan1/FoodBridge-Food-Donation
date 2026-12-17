import { createContext, useContext, useEffect, useState } from 'react';
import { API_URL } from '../api';

const AuthContext = createContext(null);

function clearSavedSession() {
  localStorage.removeItem('foodbridgeToken');
  localStorage.removeItem('foodbridgeUser');
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [isLoading, setIsLoading] = useState(true);

  // Restore a session only when the backend confirms that its token is valid.
  useEffect(() => {
    let cancelled = false;

    async function restoreSession() {
      const token = localStorage.getItem('foodbridgeToken');
      const savedUser = localStorage.getItem('foodbridgeUser');

      if (!token || !savedUser) {
        clearSavedSession();
        if (!cancelled) {
          setUser(null);
          setIsLoading(false);
        }
        return;
      }

      try {
        const response = await fetch(`${API_URL}/users/me`, {
          method: 'GET',
          headers: {
            Authorization: `Bearer ${token}`
          }
        });

        if (!response.ok) {
          throw new Error('Saved login session is no longer valid.');
        }

        const profile = await response.json();

        if (profile.accountStatus === 'DEACTIVATED') {
          throw new Error('This account has been deactivated.');
        }

        if (!cancelled) {
          localStorage.setItem('foodbridgeUser', JSON.stringify(profile));
          setUser(profile);
        }
      } catch {
        clearSavedSession();
        if (!cancelled) {
          setUser(null);
        }
      } finally {
        if (!cancelled) {
          setIsLoading(false);
        }
      }
    }

    restoreSession();

    return () => {
      cancelled = true;
    };
  }, []);

  function login(response) {
    if (!response?.token || !response?.user) {
      throw new Error('The server did not return a valid login session. Please try again.');
    }

    localStorage.setItem('foodbridgeToken', response.token);
    localStorage.setItem('foodbridgeUser', JSON.stringify(response.user));
    setUser(response.user);
  }

  function updateUser(updatedUser) {
    localStorage.setItem('foodbridgeUser', JSON.stringify(updatedUser));
    setUser(updatedUser);
  }

  function logout() {
    clearSavedSession();
    setUser(null);
  }

  return (
    <AuthContext.Provider value={{ user, isLoading, login, logout, updateUser }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
