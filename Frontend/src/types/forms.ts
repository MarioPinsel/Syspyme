export interface LoginFormValues {
  empresa: string;
  empresaPassword: string;
  usuario: string;
  password: string;
}

export interface UserFormValues {
  nombre: string;
  correo: string;
  handle: string;
  password: string;
}

export interface CompanyFormValues {
  nombre: string;
  nit: string;
  correo: string;
  password: string;
}

export interface CustomerFormValues {
  name: string;
  document: string;
  phone: string;
  email: string;
}

export interface ProductFormValues {
  type: string;
  description: { texto: string };
  unitPrice: number;
  quantity: number;
  code: string;
}

export interface UpdateProductFormValues {
  id: string;
  campo: string;
  valor: string;
}

export interface AddStockFormValues {
  metodo: string;
  id: string;
  code: string;
  cantidad: string;
}

export interface DeleteProductFormValues {
  metodo: string;
  id: string;
  codigo: string;
}
