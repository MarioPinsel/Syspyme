import { useState, useEffect } from "react";
import { useForm } from "react-hook-form";
import Cookies from "js-cookie";
import api from "../../config/axios";
import "../../styles/Inventory/ActualizarProducto.css";
import { toast } from "sonner";
import { useNavigate } from "react-router-dom";
import type { DeleteProductFormValues } from "../../types/forms";
import { getApiErrorMessage } from "../../utils/errors";

export default function EliminarProducto() {
    const navigate = useNavigate();

    const { register, handleSubmit, setValue } = useForm<DeleteProductFormValues>({
        defaultValues: { metodo: "", id: "", codigo: "" },
    });

    const [metodo, setMetodo] = useState("");
    const [loading, setLoading] = useState(false);

    useEffect(() => {
        setValue("metodo", metodo);
    }, [metodo, setValue]);

    const onSubmit = async (formData: DeleteProductFormValues) => {
        if (loading) return;
        setLoading(true);
        const token = Cookies.get("token");

        if (!token) {
            toast.error("No hay token");
            setLoading(false);
            return;
        }

        try {
            if (formData.metodo === "id") {
                await api.delete("/inventory/deleteProducts", {
                    headers: { Authorization: `Bearer ${token}` },
                    data: { id: Number(formData.id) },
                });

                toast.success("Producto eliminado por ID");
                navigate("/inventory");
            }

            if (formData.metodo === "codigo") {
                await api.delete("/inventory/deleteProducts", {
                    headers: { Authorization: `Bearer ${token}` },
                    data: { id: formData.codigo },
                });

                toast.success("Producto eliminado por código");
                navigate("/inventory");
            }
        } catch (error) {
            toast.error(getApiErrorMessage(error, "Error eliminando el producto"));
        } finally {
            setLoading(false);
        }
    };

    return (
        <div className="inventario-container">
            <h2 className="titulo">Eliminar Producto</h2>

            <form className="inventario-form" onSubmit={handleSubmit(onSubmit)}>

                <div className="campo">
                    <label>Método de eliminación</label>
                    <select
                        value={metodo}
                        onChange={(e) => setMetodo(e.target.value)}
                    >
                        <option value="">Seleccione</option>
                        <option value="id">Por ID</option>
                        <option value="codigo">Por Código</option>
                    </select>
                </div>

                {metodo === "id" && (
                    <div className="campo">
                        <label>ID del producto</label>
                        <input type="number" {...register("id")} />
                    </div>
                )}

                {metodo === "codigo" && (
                    <div className="campo">
                        <label>Código del Producto</label>
                        <input type="text" {...register("codigo")} />
                    </div>
                )}

                <button
                    type="submit"
                    className="btn-enviar"
                    style={{ background: "#e74c3c" }}
                    disabled={loading}
                >
                    {loading ? <span className="loader"></span> : "Eliminar"}
                </button>
            </form>
        </div>
    );
}
