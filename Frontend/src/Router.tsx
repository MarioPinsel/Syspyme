import { BrowserRouter, Routes, Route } from "react-router-dom";
import Common from './layouts/Common';
import Main from './layouts/main';

import LoginView from './views/Auth/LoginView';
import RegisterView from './views/Auth/RegisterView';
import RegisterVerify from './views/Auth/RegisterVerify';
import CompanyRegisterView from './views/Auth/CompanyRegisterView';
import CompanyRegisterVerify from './views/Auth/CompanyRegisterVerify';
import Homepage from './views/Homepage';
import LoginVerify from './views/Auth/LoginVerify';
import EmployeeDashboard from "./views/Admin/EmployeeDashboardView";

import Inventory from "./views/Inventory/Inventory";
import CreateProductView from "./views/Inventory/CreateProduct";
import ActualizarProduct from "./views/Inventory/ActualizarProducto";
import CreateSale from "./views/Sales/CreateSale";
import RegisterClient from "./views/Sales/RegisterClient";
import Dashboard from "./views/Admin/DashboardView";
import BorrarProducto from "./views/Inventory/BorrarProducto";
import AgregarProducto from "./views/Inventory/AgregarProducto";
import RegistrarEmpleado from "./views/Admin/RegisterEmployee";
import BuscarFactura from "./views/Sales/BuscarFactura";
import SmartCityView from "./views/SmartCityView";

import RequireAuth from "./components/RequireAuth";

import NotFound from "./components/NotFound";

export default function Router() {
  return (
    <BrowserRouter>
      <Routes>


        <Route path="/" element={<Main />}>
          <Route index element={<Homepage />} />
        </Route>

        <Route path="/auth" element={<Main />}>
          <Route path="login" element={<LoginView />} />
          <Route path="loginVerify" element={<LoginVerify />} />
          <Route path="register" element={<RegisterView />} />
          <Route path="companyRegister" element={<CompanyRegisterView />} />
          <Route path="registerVerify" element={<RegisterVerify />} />
          <Route path="companyRegisterVerify" element={<CompanyRegisterVerify />} />
        </Route>

        <Route element={<RequireAuth allowedRoles={["admin"]} />}>
          <Route path="/dashboard" element={<Common />}>
            <Route index element={<Dashboard />} />
            <Route path="register-employee" element={<RegistrarEmpleado />} />
          </Route>

          <Route path="/inventory" element={<Common />}>
            <Route index element={<Inventory />} />
            <Route path="create-product" element={<CreateProductView />} />
            <Route path="actualizarproduct" element={<ActualizarProduct />} />
            <Route path="deleteProduct" element={<BorrarProducto />} />
            <Route path="agregarProduct" element={<AgregarProducto />} />
          </Route>

          <Route path="/smartcity" element={<Common />}>
            <Route index element={<SmartCityView />} />
          </Route>
        </Route>


        <Route element={<RequireAuth allowedRoles={["employee", "admin"]} />}>
          <Route path="/sales" element={<Common />}>
            <Route path="create-sale" element={<CreateSale />} />
            <Route path="register-client" element={<RegisterClient />} />
            <Route path="BuscarFactura" element={<BuscarFactura />} />
          </Route>
        </Route>


        <Route element={<RequireAuth allowedRoles={["employee"]} />}>
          <Route path="/employee" element={<Common />}>
            <Route index element={<EmployeeDashboard />} />
          </Route>
        </Route>

          <Route path="*" element={<NotFound />} />


      </Routes>
    </BrowserRouter>
  );
}
