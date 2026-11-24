import { useState, useRef } from "react";
import type { ClipboardEvent, FormEvent, KeyboardEvent } from "react";
import { useNavigate } from "react-router-dom";
import Cookies from "js-cookie";
import { toast } from "sonner";
import "../../styles/Layouts/Verify.css";
import api from "../../config/axios";
import type { AuthResponse } from "../../types/api";
import { getApiErrorMessage } from "../../utils/errors";

export default function VerificationCode() {
    const [code, setCode] = useState<string[]>(Array(6).fill(""));
    const [isSubmitting, setIsSubmitting] = useState(false);
    const inputRefs = useRef<Array<HTMLInputElement | null>>([]);
    const navigate = useNavigate();

    const handleChange = (value: string, index: number) => {
        if (value.length > 1) return;

        const newCode = [...code];
        newCode[index] = value;
        setCode(newCode);

        if (value && index < 5) {
            inputRefs.current[index + 1]?.focus();
        }
    };

    const handleKeyDown = (e: KeyboardEvent<HTMLInputElement>, index: number) => {
        if (e.key === "Backspace" && !code[index] && index > 0) {
            inputRefs.current[index - 1]?.focus();
        }
    };

    const handlePaste = (e: ClipboardEvent<HTMLInputElement>) => {
        const paste = e.clipboardData.getData("text").trim();

        if (/^\d{6}$/.test(paste)) {
            const digits = paste.split("");
            setCode(digits);

            digits.forEach((digit, i) => {
                const input = inputRefs.current[i];
                if (input) input.value = digit;
            });

            inputRefs.current[5]?.focus();
        }
    };

    const handleVerify = async (e: FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        setIsSubmitting(true);

        const fullCode = code.join("");
        const token = Cookies.get("token");

        if (fullCode.length !== 6) {
            toast.error("Debes ingresar el código de verificación completo");
            setIsSubmitting(false);
            return;
        }

        if (!token) {
            toast.error("No se encontró el token");
            setIsSubmitting(false);
            return;
        }

        try {
            const { data } = await api.post<AuthResponse>(
                "/auth/verify",
                { codigo: fullCode },
                {
                    headers: {
                        Authorization: `Bearer ${token}`,
                    },
                }
            );

            const newToken = data?.token;
            if (!newToken) {
                throw new Error("El servidor no devolvió un token");
            }

            Cookies.set("token", newToken, {
                expires: 1 / 96,
                path: "/",
                secure: window.location.protocol === "https:",
                sameSite: "lax",
            });

            navigate("/auth/register");
            window.location.reload();
        } catch (error) {
            toast.error(getApiErrorMessage(error, "Código incorrecto"));
        } finally {
            setIsSubmitting(false);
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

                    <div className="verification-code">
                        {code.map((digit, index) => (
                            <input
                                key={index}
                                type="text"
                                maxLength={1}
                                className="code-input"
                                value={digit}
                                onChange={(e) => handleChange(e.target.value, index)}
                                onKeyDown={(e) => handleKeyDown(e, index)}
                                onPaste={index === 0 ? handlePaste : undefined}
                                ref={(el) => { inputRefs.current[index] = el; }}
                            />
                        ))}
                    </div>

                    <button type="submit" disabled={isSubmitting}>
                        {isSubmitting ? <div className="spinner"></div> : "Verificar"}
                    </button>
                </form>
            </div>
        </div>
    );
}
