import { Router } from 'express';
import {
    createCompany,
    createAccount,
    verifyAccountController,
    login,
    verifyLogin
} from '../controllers/authController.js';
import { registerValidationEmpresa, registerValidation, loginValidation } from '../middleware/validators.js';
import { validate } from '../middleware/validation.js';
import { authToken, isAdmin } from '../middleware/authMiddleware.js';
import { rateLimit } from '../middleware/rateLimit.js';

const router = Router();
const verifyLimiter = rateLimit({ keyPrefix: 'verify', max: 30 });
const loginLimiter = rateLimit({ keyPrefix: 'login', max: 20 });
const registerLimiter = rateLimit({ keyPrefix: 'register', max: 30 });

router.post('/registerEmpresa', registerLimiter, registerValidationEmpresa, validate, createCompany);
router.post('/registerUser', authToken, isAdmin, registerValidation, validate, createAccount);
router.post('/verify', authToken, verifyLimiter, verifyAccountController);
router.post('/login', loginLimiter, loginValidation, validate, login);
router.post('/verify-login', authToken, verifyLimiter, verifyLogin);

export default router;
