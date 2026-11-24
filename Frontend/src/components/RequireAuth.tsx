import { Navigate, Outlet } from "react-router-dom";
import { useAuth } from "../context/useAuth";
import type { Role } from "../types/api";

export default function RequireAuth({ allowedRoles }: { allowedRoles: Role[] }) {
    const { user, loading } = useAuth();

    if (loading) return <div>Cargando...</div>;

    if (!user) return <Navigate to="/auth/login" />;
    if (!allowedRoles.includes(user.role)) return <Navigate to="/" />;

    return <Outlet />;
}
