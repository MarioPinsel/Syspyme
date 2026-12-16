import "../styles/Views/Homepage.css";

function Homepage() {
  return (
    <div className="home-container">
      <section className="hero-section">
        <h1>
          “Gestiona, vende y crece: <br /> tu punto de venta para MiPyMEs.”
        </h1>
      </section>


      <section className="welcome-section">
        <div className="welcome-text">
          <h2>
            Bienvenido a <span>SysPyME</span>
          </h2>
          <p>
            Gestiona tu negocio en una plataforma sencilla: clientes, inventario,
            ventas y facturación simulada en un solo lugar.
          </p>
        </div>
      </section>

          <section className="steps-section">
        <h2>¿Cómo empezar con <span>SysPyME</span>?</h2>
        <div className="steps-container">
          <div className="step-card">
            <div className="step-number">1</div>
            <h3>Registra tu empresa</h3>
            <p>Crea tu cuenta con tu información básica y correo electrónico desde «Registra tu empresa».</p>
          </div>

          <div className="step-card">
            <div className="step-number">2</div>
            <h3>Configura tu empresa</h3>
            <p>Ingresa los datos de tu MiPyme que serán para tu inicio de sesión.</p>
          </div>

          <div className="step-card">
            <div className="step-number">3</div>
            <h3>Comienza a gestionar</h3>
            <p>Emite facturas, gestiona inventario y lleva el control de tu contabilidad de forma sencilla.</p>
          </div>
        </div>
      </section>

      <section className="info-section">

        <div className="section-block">
          <div className="section-image">
            <img src="/Organiza inventario.jpg" alt="Gestión inteligente" />
          </div>
          <div className="section-text">
            <h3>Gestión inteligente</h3>
            <p>
            Syspyme centraliza clientes, productos e inventario en una interfaz sencilla.
            Desde cualquier navegador puedes gestionar tu empresa, reducir errores y ahorrar tiempo.
            </p>
          </div>
        </div>

        <div className="section-block reverse">
          <div className="section-image">
            <img src="/Facturación Electronica.jpg" alt="Facturación electrónica" />
          </div>
          <div className="section-text">
            <h3>Facturación simulada</h3>
            <p>
            Emite facturas de prueba con XML tipo UBL, CUFE simulado y PDF, y envíalas por correo.
            El sistema conserva tus comprobantes para consultarlos desde el navegador.
            Es una simulación educativa: no tiene validez fiscal ni integración con la DIAN.
            </p>
          </div>
        </div>

        <div className="section-block">
          <div className="section-image">
            <img src="/Crece con Syspyme.jpg" alt="Crece con SysPyME" />
          </div>
          <div className="section-text">
            <h3>Crece con SysPyME</h3>
            <p>
            Agrega productos, clientes y usuarios a medida que tu empresa crece,
            sobre una base sencilla de mantener y ampliar.
            </p>
          </div>
        </div>
      </section>

    </div>
  );
}

export default Homepage;

