import { Navigate, Outlet } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function PublicOnlyRoute({ children }) {
  const { user, isLoading } = useAuth();

  if (isLoading) {
    return <div className="route-loading">Checking your login session...</div>;
  }

  return user ? <Navigate to="/dashboard" replace /> : (children || <Outlet />);
}
