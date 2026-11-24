import { useState, useRef } from "react";
import type { ClipboardEvent, FormEvent, KeyboardEvent } from "react";
import { useNavigate } from "react-router-dom";
import Cookies from "js-cookie";
import { toast } from "sonner";
import "../../styles/Layouts/Verify.css";
import api from "../../config/axios";
import { jwtDecode } from "jwt-decode";
import type { AuthResponse, JwtPayload } from "../../types/api";
import { getApiErrorMessage } from "../../utils/errors";

export default function VerificationCode() {
    const [code, setCode] = useState<string[]>(Array(6).fill(""));
    const inputsRef = useRef<Array<HTMLInputElement | null>>([]);
    const navigate = useNavigate();
    const [loading, setLoading] = useState(false);

    const handleChange = (value: string, index: number) => {
        if (value.length > 1) return;

        const newCode = [...code];
        newCode[index] = value;
        setCode(newCode);

        if (value && index < 5) {
            inputsRef.current[index + 1]?.focus();
        }
    };

    const handleKeyDown = (e: KeyboardEvent<HTMLInputElement>, index: number) => {
        if (e.key === "Backspace" && !code[index] && index > 0) {
            inputsRef.current[index - 1]?.focus();
        }
    };

    const handlePaste = (e: ClipboardEvent<HTMLDivElement>) => {
        const paste = e.clipboardData.getData("text").trim();

        if (paste.length === 6 && /^[0-9]+$/.test(paste)) {
            setCode(paste.split(""));
            inputsRef.current[5]?.focus();
        }

        e.preventDefault();
    };

    const handleVerify = async (e: FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        setLoading(true);

        const fullCode = code.join("");
        const token = Cookies.get("token");

        if (fullCode.length < 6) {
            toast.error("Debes ingresar el código completo de verificación");
            setLoading(false);
            return;
        }

        if (!token) {
            toast.error("No se encontró el token");
            setLoading(false);
            return;
        }

        try {
            const { data } = await api.post<AuthResponse>(
                "/auth/verify",
                { codigo: fullCode },
                { headers: { Authorization: `Bearer ${token}` } }
            );

            const newToken = data?.token;
            if (!newToken) {
                throw new Error("El servidor no devolvió un token");
            }

            const decoded = jwtDecode<JwtPayload>(newToken);
            Cookies.remove("token", { path: "/auth" });
            Cookies.set("token", newToken, {
                expires: 1,
                path: "/",
                secure: window.location.protocol === "https:",
                sameSite: "lax",
            });

            Cookies.set("role", decoded.isAdmin ? "admin" : "employee", {
                expires: 1,
                path: "/",
                secure: window.location.protocol === "https:",
                sameSite: "lax",
            });

            toast.success(data.message);
            navigate(decoded.isAdmin ? "/dashboard/" : "/employee");
            window.location.reload();
        } catch (error) {
            toast.error(getApiErrorMessage(error, "Código incorrecto"));
        } finally {
            setLoading(false);
        }
    };

    return (
        <div className="verification-container">
            <div className="verification-box">
                <h2>Código de Verificación</h2>
                <p className="verification-instructions">
                    Revisa la bandeja de tu correo electrónico por el código de verificación.
                </p>

                <form onSubmit={handleVerify}>
                    <label>Código de Verificación</label>

                    <div className="verification-code" onPaste={handlePaste}>
                        {code.map((digit, index) => (
                            <input
                                key={index}
                                type="text"
                                maxLength={1}
                                className="code-input"
                                value={digit}
                                ref={(el) => { inputsRef.current[index] = el; }}
                                onChange={(e) => handleChange(e.target.value, index)}
                                onKeyDown={(e) => handleKeyDown(e, index)}
                            />
                        ))}
                    </div>

                    <button type="submit" disabled={loading} className={loading ? "loading" : ""}>
                        {loading ? (
                            <>
                                <span className="spinner"></span> Verificando...
                            </>
                        ) : (
                            "Verificar"
                        )}
                    </button>
                </form>
            </div>
        </div>
    );
}
