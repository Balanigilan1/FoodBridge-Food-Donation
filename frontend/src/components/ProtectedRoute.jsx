import { Navigate, Outlet } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function ProtectedRoute({ children }) {
  const { user, isLoading } = useAuth();

  if (isLoading) {
    return <div className="route-loading">Checking your login session...</div>;
  }

  return user ? (children || <Outlet />) : <Navigate to="/login" replace />;
}
