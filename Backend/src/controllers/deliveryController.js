import { createDeliveryService, getDeliveriesService, updateDeliveryStatusService } from '../services/deliveryService.js';

export const createDeliveryController = async (req, res) => {
    try {
        const result = await createDeliveryService(req.pool, req.body);
        if (!result.success) {
            return res.status(409).json(result);
        }
        res.status(201).json(result);
    } catch (error) {
        console.error(error);
        res.status(500).json({ success: false, message: error.message });
    }
};

export const getDeliveriesController = async (req, res) => {
    try {
        const result = await getDeliveriesService(req.pool);
        res.status(200).json(result);
    } catch (error) {
        console.error(error);
        res.status(500).json({ success: false, message: error.message });
    }
};

export const updateDeliveryStatusController = async (req, res) => {
    try {
        const result = await updateDeliveryStatusService(req.pool, req.params.id, req.body.estado);
        if (!result.success) {
            return res.status(404).json(result);
        }
        res.status(200).json(result);
    } catch (error) {
        console.error(error);
        res.status(500).json({ success: false, message: error.message });
    }
};
