export type Role = "admin" | "employee";

export interface AuthUser {
  token: string;
  role: Role;
}

export interface AuthContextValue {
  user: AuthUser | null;
  loading: boolean;
  login: (token: string, role: Role) => void;
  logout: () => void;
}

export interface JwtPayload {
  correo?: string;
  userId?: number;
  isAdmin?: boolean;
  empresaNombre?: string;
  created?: boolean;
  exp?: number;
  iat?: number;
}

export interface ApiFieldError {
  msg: string;
  param?: string;
  location?: string;
}

export interface ApiErrorBody {
  error?: string;
  message?: string;
  success?: boolean;
  errors?: ApiFieldError[];
}

export interface ApiMessage {
  message: string;
}

export interface AuthResponse extends ApiMessage {
  token: string;
}

export interface ProductDescription {
  texto?: string;
  [key: string]: unknown;
}

export interface Product {
  id: number;
  codigo: string;
  tipo: string;
  descripcion: ProductDescription;
  precioUnitario: number | string;
}

export interface InventoryItem {
  inventoryId: number | null;
  cantidad: number;
  createdAt: string | null;
  product: Product;
}

export interface DashboardStats {
  products: number;
  invoices: number;
}

export interface CustomerPayload {
  name: string;
  document: string;
  phone: string;
  email: string;
}

export interface SaleItem {
  code: string;
  quantity: number;
}

export interface CreateSalePayload {
  document: string;
  items: SaleItem[];
  paymentMethod: string;
  paymentType: string;
  creditTerm: number;
}

export interface CreateProductPayload {
  type: string;
  description: ProductDescription;
  unitPrice: number;
  quantity: number;
  code: string;
}

export interface CreateSaleResponse {
  success: boolean;
  message: string;
  receiptId?: number;
  emailSent?: boolean;
}

export type DeliveryStatus = "PENDIENTE" | "EN_CAMINO" | "ENTREGADO";

export interface Delivery {
  id: number;
  cliente_nombre: string;
  direccion: string;
  latitud: number | string;
  longitud: number | string;
  producto_codigo: string;
  cantidad: number;
  estado: DeliveryStatus;
  creado_en?: string;
  actualizado_en?: string;
}

export interface CreateDeliveryPayload {
  clienteNombre: string;
  direccion: string;
  latitud: number;
  longitud: number;
  productoCode: string;
  cantidad: number;
}

export interface DeliveryResponse {
  success: boolean;
  message?: string;
  data: Delivery | Delivery[];
}
