import { useForm } from "react-hook-form";
import { toast } from "sonner";
import Cookies from "js-cookie";
import api from "../../config/axios";
import "../../styles/Layouts/Auth.css";
import { useNavigate } from "react-router-dom";
import { useState } from "react";
import { AiOutlineEye, AiOutlineEyeInvisible } from "react-icons/ai";
import type { AuthResponse } from "../../types/api";
import type { UserFormValues } from "../../types/forms";
import { getApiErrorMessage } from "../../utils/errors";

export default function RegisterView() {
  const navigate = useNavigate();
  const [isLoading, setIsLoading] = useState(false);
  const [showPassword, setShowPassword] = useState(false);

  const initialValues: UserFormValues = {
    nombre: "",
    correo: "",
    handle: "",
    password: "",
  };

  const passwordRegex = /^(?=.*[A-Z])(?=.*[a-z])(?=.*\d)(?=.*[\W_]).{8,}$/;

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<UserFormValues>({
    defaultValues: initialValues,
  });

  const handleRegister = async (formData: UserFormValues) => {
    if (isLoading) return;
    setIsLoading(true);
    const normalizedData = {
      nombre: formData.nombre.trim().toLowerCase(),
      correo: formData.correo.trim().toLowerCase(),
      handle: formData.handle.trim().toLowerCase(),
      password: formData.password.trim(),
    };
    try {
      const token = Cookies.get("token");

      const { data } = await api.post<Partial<AuthResponse>>("/auth/registerUser", normalizedData, {
        headers: {
          Authorization: `Bearer ${token}`,
        },
      });

      const newToken = data?.token;

      if (newToken) {
        Cookies.set("token", newToken, {
          expires: 1 / 96,
          path: "/",
          secure: window.location.protocol === "https:",
          sameSite: "lax",
        });
      }

      toast.success(data.message || "Usuario registrado");
      navigate("/auth/registerVerify");
      window.location.reload();
    } catch (error) {
      toast.error(getApiErrorMessage(error, "Error registrando el usuario"));
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="auth-container">
      <div className="auth-box">
        <h2>Registrar Administrador</h2>

        <form onSubmit={handleSubmit(handleRegister)}>

          <label>Nombre del Administrador</label>
          <input
            type="text"
            {...register("nombre", {
              required: "El nombre del administrador es obligatorio",
              minLength: { value: 3, message: "Debe tener al menos 3 caracteres" },
              maxLength: { value: 50, message: "Máximo 50 caracteres" },
            })}
            placeholder="Ej: Juan Pérez"
          />
          {errors.nombre && (
            <p className="error-message">{errors.nombre.message}</p>
          )}

          <label>Correo del Administrador</label>
          <input
            type="email"
            {...register("correo", {
              required: "El correo del administrador es obligatorio",
              maxLength: { value: 50, message: "Máximo 50 caracteres" },
            })}
            placeholder="Ej: admin@empresa.com"
          />
          {errors.correo && (
            <p className="error-message">{errors.correo.message}</p>
          )}

          <label>Handle o Identificador</label>
          <input
            type="text"
            {...register("handle", {
              required: "El identificador es obligatorio",
              minLength: { value: 3, message: "Mínimo 3 caracteres" },
              maxLength: { value: 20, message: "Máximo 20 caracteres" },
            })}
            placeholder="Ej: admin123"
          />
          {errors.handle && (
            <p className="error-message">{errors.handle.message}</p>
          )}

          <label>Contraseña del Administrador</label>

          <div className="password-field">
            <input
              type={showPassword ? "text" : "password"}
              {...register("password", {
                required: "La contraseña es obligatoria",
                pattern: {
                  value: passwordRegex,
                  message:
                    "Debe tener 8+ caracteres, una mayúscula, una minúscula, un número y un símbolo",
                },
              })}
              placeholder="********"
            />

            <button
              type="button"
              className="toggle-password"
              onClick={() => setShowPassword(!showPassword)}
            >
              {showPassword ? (
                <AiOutlineEyeInvisible />
              ) : (
                <AiOutlineEye />
              )}
            </button>
          </div>

          {errors.password && (
            <p className="error-message">{errors.password.message}</p>
          )}

          <button type="submit" disabled={isLoading} className="submit-btn">
            {isLoading ? <div className="loader"></div> : "Registrar"}
          </button>
        </form>
      </div>
    </div>
  );
}
