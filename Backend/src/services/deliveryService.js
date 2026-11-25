import { createDelivery, findAllDeliveries, findDeliveryById, updateDeliveryStatus } from '../repositories/delivery/deliveryRepository.js';
import { findProductByCode, getTotalStockByProductId } from '../repositories/inventory/inventoryRepository.js';

const ESTADOS = new Set(['PENDIENTE', 'EN_CAMINO', 'ENTREGADO']);

export const createDeliveryService = async (pool, { clienteNombre, direccion, latitud, longitud, productoCode, cantidad }) => {
    const product = await findProductByCode(pool, productoCode);
    if (product.rowCount === 0) {
        return { success: false, message: `Producto ${productoCode} no encontrado.` };
    }

    const stock = await getTotalStockByProductId(pool, product.rows[0].id);
    if (Number(stock.rows[0].total_stock) < Number(cantidad)) {
        return { success: false, message: `Stock insuficiente para producto ${productoCode}` };
    }

    const result = await createDelivery(pool, {
        clienteNombre,
        direccion,
        latitud,
        longitud,
        productoCode,
        cantidad: Number(cantidad)
    });

    return {
        success: true,
        message: 'Domicilio creado correctamente.',
        data: result.rows[0]
    };
};

export const getDeliveriesService = async (pool) => {
    const result = await findAllDeliveries(pool);
    return { success: true, data: result.rows };
};

export const updateDeliveryStatusService = async (pool, id, estado) => {
    if (!ESTADOS.has(estado)) {
        return { success: false, message: 'Estado de domicilio inválido.' };
    }

    const exists = await findDeliveryById(pool, id);
    if (exists.rowCount === 0) {
        return { success: false, message: 'Domicilio no encontrado.' };
    }

    const result = await updateDeliveryStatus(pool, id, estado);
    return {
        success: true,
        message: 'Estado del domicilio actualizado.',
        data: result.rows[0]
    };
};
