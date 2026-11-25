export const createDelivery = (pool, { clienteNombre, direccion, latitud, longitud, productoCode, cantidad }) => {
    return pool.query(
        `INSERT INTO entregas (cliente_nombre, direccion, latitud, longitud, producto_codigo, cantidad, estado)
         VALUES ($1, $2, $3, $4, $5, $6, 'PENDIENTE')
         RETURNING *`,
        [clienteNombre, direccion, latitud, longitud, productoCode, cantidad]
    );
};

export const findAllDeliveries = (pool) => {
    return pool.query('SELECT * FROM entregas ORDER BY id DESC');
};

export const findDeliveryById = (pool, id) => {
    return pool.query('SELECT * FROM entregas WHERE id = $1', [id]);
};

export const updateDeliveryStatus = (pool, id, estado) => {
    return pool.query(
        `UPDATE entregas SET estado = $1, actualizado_en = NOW() WHERE id = $2 RETURNING *`,
        [estado, id]
    );
};
