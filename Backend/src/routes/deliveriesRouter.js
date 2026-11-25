import { Router } from 'express';
import { authToken } from '../middleware/authMiddleware.js';
import { createDeliveryController, getDeliveriesController, updateDeliveryStatusController } from '../controllers/deliveryController.js';
import { createDeliveryValidation, updateDeliveryStatusValidation } from '../middleware/validators.js';
import { validate } from '../middleware/validation.js';

const router = Router();

router.use(authToken);

router.get('/', getDeliveriesController);
router.post('/', createDeliveryValidation, validate, createDeliveryController);
router.patch('/:id/status', updateDeliveryStatusValidation, validate, updateDeliveryStatusController);

export default router;
