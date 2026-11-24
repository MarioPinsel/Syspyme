import { createReceipt, createDetailReceipt, addXMLAndCUFEToReceipt, getReceiptById } from '../repositories/sale/salesRepository.js'
import { findCustomerByDocument } from '../repositories/customer/customersRepository.js'
import { findUsuarioByCorreo } from '../repositories/user/userRepository.js'
import { getTotalStockByProductId, findProductByCode, getInventoryByProductId, updateInventoryQuantity, deleteFromInventoryById } from '../repositories/inventory/inventoryRepository.js'
import { getFirmaDigital } from '../utils/firmaDigital.js'
import { generarCUFE } from '../utils/cufeUtils.js';
import { findEmpresaByNombre } from '../repositories/enterprise/companyRepository.js';
import { sendFacturaEmail } from '../utils/sendFacturaEmail.js';
import { generarXMLFactura } from '../utils/generatexml.js'
import { generarHTMLDesdeXML } from '../utils/generarHTMLDesdeXML.js';
import { withTransaction } from '../config/transaction.js';

const iva = 0.19;

class SaleError extends Error {}

const round2 = (value) => Math.round((Number(value) + Number.EPSILON) * 100) / 100;

function getFechaBogota() {
    return new Date().toLocaleDateString("en-CA", {
        timeZone: "America/Bogota",
        year: "numeric",
        month: "2-digit",
        day: "2-digit"
    });
}

function getHoraBogotaConMilisegundos() {
    const now = new Date();
    const parts = new Intl.DateTimeFormat("en-GB", {
        timeZone: "America/Bogota",
        hour: "2-digit",
        minute: "2-digit",
        second: "2-digit",
        hour12: false
    }).formatToParts(now);
    const hora = parts.map(p => p.value).join("");
    const ms = now.getMilliseconds().toString().padStart(3, "0");
    return `${hora}.${ms}`;
}

export const createSaleService = async (pool, correo, empresaNombre, { document, items, paymentMethod, paymentType, creditTerm }) => {
    const empresaRes = await findEmpresaByNombre(empresaNombre);
    if (empresaRes.rowCount === 0) {
        return { success: false, message: "Empresa no encontrada." };
    }
    const empresa = empresaRes.rows[0];
    const firma_digital = getFirmaDigital();

    let saleResult;
    try {
        saleResult = await withTransaction(pool, async (client) => {
            const clienteRes = await findCustomerByDocument(client, document);
            if (clienteRes.rowCount === 0) {
                throw new SaleError("Cliente no encontrado.");
            }
            const cliente = clienteRes.rows[0];

            const userRes = await findUsuarioByCorreo(client, correo);
            if (userRes.rowCount === 0) {
                throw new SaleError("Usuario no encontrado.");
            }
            const usuario = userRes.rows[0];

            let subTotal = 0;
            const detalles = [];

            for (const item of items) {
                const prodRes = await findProductByCode(client, item.code);
                if (prodRes.rowCount === 0) {
                    throw new SaleError(`Producto ${item.code} no encontrado.`);
                }
                const producto = prodRes.rows[0];

                const stockRes = await getTotalStockByProductId(client, producto.id);
                if (Number(stockRes.rows[0].total_stock) < item.quantity) {
                    throw new SaleError(`Stock insuficiente para producto ${item.code}`);
                }

                let restante = Number(item.quantity);
                const invRes = await getInventoryByProductId(client, producto.id);

                for (const row of invRes.rows) {
                    const cantidadFila = Number(row.cantidad);
                    if (restante <= 0) break;

                    if (cantidadFila <= restante) {
                        await deleteFromInventoryById(client, row.id);
                        restante -= cantidadFila;
                    } else {
                        await updateInventoryQuantity(client, row.id, cantidadFila - restante);
                        restante = 0;
                    }
                }

                const precioUnitario = Number(producto.precio_unitario);
                const subtotal = round2(precioUnitario * item.quantity);
                subTotal = round2(subTotal + subtotal);
                const descripcionArray = Object.values(producto.descripcion).join(" ");
                detalles.push({
                    producto_id: producto.id,
                    producto_code: producto.codigo,
                    tipo_producto: producto.tipo_producto,
                    descripcion: `${producto.tipo_producto} ${descripcionArray}`,
                    unidades: item.quantity,
                    valor_unitario: precioUnitario,
                    total: subtotal
                });
            }

            const impuestos = round2(subTotal * iva);
            const totalConIva = round2(subTotal + impuestos);
            const plazoFinal = String(paymentType).toLowerCase() === "contado" ? 0 : Number(creditTerm || 0);

            const receipt = await createReceipt(
                client,
                cliente.id,
                usuario.id,
                paymentMethod,
                paymentType,
                subTotal,
                impuestos,
                plazoFinal,
                totalConIva,
                null,
                firma_digital
            );
            const receiptId = receipt.rows[0].id;

            for (const d of detalles) {
                await createDetailReceipt(
                    client,
                    receiptId,
                    d.producto_id,
                    d.tipo_producto,
                    JSON.stringify(d.descripcion),
                    d.unidades,
                    d.valor_unitario,
                    d.total
                );
            }

            const fechaFac = getFechaBogota();
            const horFac = getHoraBogotaConMilisegundos();

            const cufe = generarCUFE({
                numFac: `FV${receiptId}`,
                fecFac: fechaFac,
                horFac,
                valFac: subTotal.toFixed(2),
                codImp1: '01',
                valImp1: impuestos.toFixed(2),
                codImp2: '04',
                valImp2: '0.00',
                codImp3: '03',
                valImp3: '0.00',
                valTot: totalConIva.toFixed(2),
                nitFE: empresa.nit,
                numAdq: cliente.documento,
                clTec: "CLAVE-TECNICA-PRUEBAS",
                tipoAmbiente: '1'
            });

            const facturaXML = generarXMLFactura({
                receiptId,
                empresa,
                cliente,
                vendedor: usuario,
                detalles,
                subTotal,
                impuestos,
                totalConIva,
                cufe,
                firma_digital,
                paymentMethod,
                paymentType,
                plazoFinal,
                fechaFac,
                horFac
            });

            await addXMLAndCUFEToReceipt(client, receiptId, cufe, facturaXML);

            return { receiptId, facturaXML, cliente };
        });
    } catch (error) {
        if (error instanceof SaleError) {
            return { success: false, message: error.message };
        }
        throw error;
    }

    let emailSent = false;
    try {
        await sendFacturaEmail(saleResult.facturaXML, saleResult.cliente.correo);
        emailSent = true;
    } catch (error) {
        console.error('Venta guardada, pero falló el envío de la factura:', error.message);
    }

    return {
        success: true,
        message: emailSent
            ? "Venta creada exitosamente."
            : "Venta creada, pero no se pudo enviar la factura por correo.",
        receiptId: saleResult.receiptId,
        emailSent
    };
}

export const getSaleService = async (pool, id) => {
    const result = await getReceiptById(pool, id);

    if (result.rowCount === 0) {
        return { success: false, message: "Factura no encontrada." };
    }

    const facturaXML = result.rows[0].factura_xml;
    const html = await generarHTMLDesdeXML(facturaXML);

    return { success: true, html };
}
