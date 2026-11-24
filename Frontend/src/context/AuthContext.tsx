import { useEffect, useState } from "react";
import type { ReactNode } from "react";
import Cookies from "js-cookie";
import { AuthContext } from "./authContext";
import type { AuthUser, Role } from "../types/api";

export function AuthProvider({ children }: { children: ReactNode }) {
    const [user, setUser] = useState<AuthUser | null>(null);
    const [loading, setLoading] = useState(true);

    useEffect(() => {
        const token = Cookies.get("token");
        const role = Cookies.get("role") as Role | undefined;

        if (token && role) {
            setUser({ token, role });
        }

        setLoading(false);
    }, []);

    const login = (token: string, role: Role) => {
        Cookies.set("token", token);
        Cookies.set("role", role);
        setUser({ token, role });
    };

    const logout = () => {
        Cookies.remove("token");
        Cookies.remove("role");
        setUser(null);
    };

    return (
        <AuthContext.Provider value={{ user, login, logout, loading }}>
            {children}
        </AuthContext.Provider>
    );
}
