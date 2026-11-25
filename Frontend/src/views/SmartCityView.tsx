import { useEffect, useRef, useState } from "react";
import L from "leaflet";
import "leaflet/dist/leaflet.css";
import Cookies from "js-cookie";
import { toast } from "sonner";
import api from "../config/axios";
import "../styles/Views/SmartCity.css";
import type {
  CreateDeliveryPayload,
  Delivery,
  DeliveryResponse,
  DeliveryStatus,
  InventoryItem,
} from "../types/api";
import { getApiErrorMessage } from "../utils/errors";

const BOGOTA: [number, number] = [4.6486, -74.0836];
const ROUTE: Array<[number, number]> = [
  [4.6533, -74.0836],
  [4.6518, -74.0808],
  [4.6501, -74.0780],
  [4.6486, -74.0752],
  [4.6469, -74.0724],
  [4.6452, -74.0696],
  [4.6438, -74.0668],
];

const STATUS_LABEL: Record<DeliveryStatus, string> = {
  PENDIENTE: "Pendiente",
  EN_CAMINO: "En camino",
  ENTREGADO: "Entregado",
};

function escapeHtml(value: string): string {
  return value.replace(/[&<>"']/g, (character) => ({
    "&": "&amp;",
    "<": "&lt;",
    ">": "&gt;",
    '"': "&quot;",
    "'": "&#39;",
  })[character] ?? character);
}

interface ProductOption {
  code: string;
  label: string;
  stock: number;
}

export default function SmartCityView() {
  const mapContainer = useRef<HTMLDivElement | null>(null);
  const map = useRef<L.Map | null>(null);
  const deliveryLayer = useRef<L.LayerGroup | null>(null);
  const courierMarker = useRef<L.Marker | null>(null);

  const [deliveries, setDeliveries] = useState<Delivery[]>([]);
  const [products, setProducts] = useState<ProductOption[]>([]);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [routeIndex, setRouteIndex] = useState(0);
  const [saving, setSaving] = useState(false);
  const [form, setForm] = useState({
    clienteNombre: "Cliente Demo",
    direccion: "Calle 26 # 68-35, Bogotá",
    latitud: "4.6486",
    longitud: "-74.0836",
    productoCode: "",
    cantidad: "1",
  });

  const selected = deliveries.find((delivery) => delivery.id === selectedId) ?? null;
  const token = () => Cookies.get("token");

  const moveCourier = (index: number) => {
    const safeIndex = Math.max(0, Math.min(index, ROUTE.length - 1));
    setRouteIndex(safeIndex);
    courierMarker.current?.setLatLng(ROUTE[safeIndex]);
  };

  useEffect(() => {
    if (!mapContainer.current || map.current) return;

    const instance = L.map(mapContainer.current).setView(BOGOTA, 13);
    L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
      attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
      maxZoom: 19,
    }).addTo(instance);

    L.polyline(ROUTE, {
      color: "#0b3954",
      weight: 4,
      opacity: 0.75,
      dashArray: "6 8",
    }).addTo(instance);

    deliveryLayer.current = L.layerGroup().addTo(instance);

    courierMarker.current = L.marker(ROUTE[0], {
      icon: L.divIcon({
        className: "courier-marker",
        html: "🚚",
        iconSize: [34, 34],
        iconAnchor: [17, 17],
      }),
    }).addTo(instance);

    const handleMapClick = (event: L.LeafletMouseEvent) => {
      setForm((current) => ({
        ...current,
        latitud: event.latlng.lat.toFixed(6),
        longitud: event.latlng.lng.toFixed(6),
      }));
      toast.info("Coordenadas actualizadas. Completa el domicilio y guárdalo.");
    };
    instance.on("click", handleMapClick);

    const handleResize = () => instance.invalidateSize();
    window.addEventListener("resize", handleResize);
    window.setTimeout(() => instance.invalidateSize(), 150);

    map.current = instance;

    return () => {
      instance.off("click", handleMapClick);
      window.removeEventListener("resize", handleResize);
      instance.remove();
      map.current = null;
      deliveryLayer.current = null;
    };
  }, []);

  useEffect(() => {
    const layer = deliveryLayer.current;
    if (!layer) return;
    layer.clearLayers();

    for (const delivery of deliveries) {
      const lat = Number(delivery.latitud);
      const lng = Number(delivery.longitud);
      if (!Number.isFinite(lat) || !Number.isFinite(lng)) continue;

      const marker = L.marker([lat, lng], {
        icon: L.divIcon({
          className: `delivery-pin ${delivery.estado.toLowerCase()}`,
          html: `<span>${delivery.id}</span>`,
          iconSize: [30, 30],
          iconAnchor: [15, 15],
        }),
      });
      marker.bindPopup(
        `<strong>#${delivery.id} · ${escapeHtml(delivery.cliente_nombre)}</strong><br>` +
        `${escapeHtml(delivery.direccion)}<br>` +
        `${STATUS_LABEL[delivery.estado]}`
      );
      marker.on("click", () => setSelectedId(delivery.id));
      marker.addTo(layer);
    }
  }, [deliveries]);

  useEffect(() => {
    const instance = map.current;
    const current = deliveries.find((delivery) => delivery.id === selectedId);
    if (!instance || !current) return;

    const lat = Number(current.latitud);
    const lng = Number(current.longitud);
    if (Number.isFinite(lat) && Number.isFinite(lng)) {
      instance.invalidateSize();
      instance.flyTo([lat, lng], 15, { duration: 0.8 });
    }

    const statusIndex = current.estado === "ENTREGADO"
      ? ROUTE.length - 1
      : current.estado === "EN_CAMINO"
        ? Math.floor(ROUTE.length / 2)
        : 0;
    setRouteIndex(statusIndex);
    courierMarker.current?.setLatLng(ROUTE[statusIndex]);
  }, [selectedId, deliveries]);

  useEffect(() => {
    const load = async () => {
      const auth = token();
      try {
        const [productsResponse, deliveriesResponse] = await Promise.all([
          api.get<InventoryItem[]>("/inventory/getProducts", {
            headers: { Authorization: `Bearer ${auth}` },
          }),
          api.get<DeliveryResponse>("/deliveries", {
            headers: { Authorization: `Bearer ${auth}` },
          }),
        ]);

        const grouped = new Map<string, ProductOption>();
        for (const item of productsResponse.data) {
          const existing = grouped.get(item.product.codigo);
          grouped.set(item.product.codigo, {
            code: item.product.codigo,
            label: `${item.product.codigo} · ${item.product.descripcion?.texto ?? item.product.tipo}`,
            stock: (existing?.stock ?? 0) + Number(item.cantidad ?? 0),
          });
        }
        const options = Array.from(grouped.values());
        setProducts(options);
        setForm((current) => ({
          ...current,
          productoCode: current.productoCode || options[0]?.code || "",
        }));

        const data = Array.isArray(deliveriesResponse.data.data)
          ? deliveriesResponse.data.data
          : [];
        setDeliveries(data);
        setSelectedId((current) => current ?? data[0]?.id ?? null);
      } catch (error) {
        toast.error(getApiErrorMessage(error, "No se pudo cargar Smart City."));
      }
    };

    load();
  }, []);

  const handleCreate = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (saving) return;

    const product = products.find((item) => item.code === form.productoCode);
    const quantity = Number(form.cantidad);
    if (!form.clienteNombre.trim() || !form.direccion.trim()) {
      toast.error("Completa cliente y dirección.");
      return;
    }
    if (!product) {
      toast.error("Selecciona un producto.");
      return;
    }
    if (!quantity || quantity <= 0) {
      toast.error("La cantidad debe ser mayor a cero.");
      return;
    }
    if (quantity > product.stock) {
      toast.error(`Stock insuficiente. Disponible: ${product.stock}.`);
      return;
    }

    const payload: CreateDeliveryPayload = {
      clienteNombre: form.clienteNombre.trim(),
      direccion: form.direccion.trim(),
      latitud: Number(form.latitud),
      longitud: Number(form.longitud),
      productoCode: form.productoCode,
      cantidad: quantity,
    };

    setSaving(true);
    try {
      const { data } = await api.post<DeliveryResponse>("/deliveries", payload, {
        headers: { Authorization: `Bearer ${token()}` },
      });
      const created = Array.isArray(data.data) ? data.data[0] : data.data;
      toast.success("Domicilio creado correctamente.");
      if (created) {
        setDeliveries((current) => [created, ...current]);
        setSelectedId(created.id);
      }
    } catch (error) {
      toast.error(getApiErrorMessage(error, "No se pudo crear el domicilio."));
    } finally {
      setSaving(false);
    }
  };

  const handleStatus = async (delivery: Delivery, estado: DeliveryStatus) => {
    try {
      const { data } = await api.patch<DeliveryResponse>(
        `/deliveries/${delivery.id}/status`,
        { estado },
        { headers: { Authorization: `Bearer ${token()}` } }
      );
      const updated = Array.isArray(data.data) ? data.data[0] : data.data;
      if (updated) {
        setDeliveries((current) =>
          current.map((item) => (item.id === updated.id ? updated : item))
        );
        setSelectedId(updated.id);
      }
      toast.success("Estado actualizado.");
    } catch (error) {
      toast.error(getApiErrorMessage(error, "No se pudo actualizar el estado."));
    }
  };

  const selectedProduct = products.find((item) => item.code === selected?.producto_codigo);

  return (
    <main className="smartcity-page">
      <header className="smartcity-header">
        <div>
          <p className="smartcity-eyebrow">Domicilios y logística</p>
          <h1>Smart City · Domicilios</h1>
          <p className="smartcity-subtitle">
            Crea domicilios, revisa la ruta y actualiza el estado del pedido. Haz clic en el mapa para elegir el destino.
          </p>
        </div>
      </header>

      <section className="smartcity-grid">
        <div className="smartcity-map-card">
          <div ref={mapContainer} className="smartcity-map" />
          <div className="map-legend">
            <span>🚚 Domiciliario</span>
            <span>📍 Destino</span>
            <span>── Ruta</span>
          </div>
        </div>

        <aside className="smartcity-panel">
          <h2>Nuevo domicilio</h2>
          <form onSubmit={handleCreate} className="smartcity-form">
            <label>
              Cliente
              <input
                value={form.clienteNombre}
                onChange={(event) => setForm({ ...form, clienteNombre: event.target.value })}
                placeholder="Cliente Demo"
              />
            </label>
            <label>
              Dirección
              <input
                value={form.direccion}
                onChange={(event) => setForm({ ...form, direccion: event.target.value })}
                placeholder="Calle 26 # 68-35, Bogotá"
              />
            </label>
            <div className="smartcity-two-columns">
              <label>
                Latitud
                <input
                  type="number"
                  step="0.0001"
                  value={form.latitud}
                  onChange={(event) => setForm({ ...form, latitud: event.target.value })}
                />
              </label>
              <label>
                Longitud
                <input
                  type="number"
                  step="0.0001"
                  value={form.longitud}
                  onChange={(event) => setForm({ ...form, longitud: event.target.value })}
                />
              </label>
            </div>
            <label>
              Producto
              <select
                value={form.productoCode}
                onChange={(event) => setForm({ ...form, productoCode: event.target.value })}
              >
                <option value="">Selecciona un producto</option>
                {products.map((product) => (
                  <option key={product.code} value={product.code}>
                    {product.label} · stock {product.stock}
                  </option>
                ))}
              </select>
            </label>
            <label>
              Cantidad
              <input
                type="number"
                min="1"
                value={form.cantidad}
                onChange={(event) => setForm({ ...form, cantidad: event.target.value })}
              />
            </label>
            <button type="submit" disabled={saving} className="smartcity-primary">
              {saving ? "Creando..." : "Crear domicilio"}
            </button>
          </form>

          <div className="simulation-controls">
            <button type="button" onClick={() => moveCourier(routeIndex + 1)}>
              Avanzar recorrido
            </button>
            <button type="button" onClick={() => moveCourier(0)}>
              Reiniciar
            </button>
            <span>Paso {routeIndex + 1} de {ROUTE.length}</span>
          </div>
        </aside>
      </section>

      <section className="smartcity-orders">
        <div className="smartcity-section-title">
          <h2>Domicilios</h2>
          <span>{deliveries.length} registros</span>
        </div>

        {selected ? (
          <div className="delivery-detail">
            <div>
              <strong>{selected.cliente_nombre}</strong>
              <p>{selected.direccion}</p>
              <p>
                Producto {selected.producto_codigo} · Cantidad {selected.cantidad}
                {selectedProduct ? ` · Stock actual ${selectedProduct.stock}` : ""}
              </p>
            </div>
            <div className="delivery-actions">
              {(["PENDIENTE", "EN_CAMINO", "ENTREGADO"] as DeliveryStatus[]).map((status) => (
                <button
                  key={status}
                  type="button"
                  className={selected.estado === status ? "active" : ""}
                  onClick={() => handleStatus(selected, status)}
                >
                  {STATUS_LABEL[status]}
                </button>
              ))}
            </div>
          </div>
        ) : (
          <p className="empty-state">Crea un domicilio para verlo en el mapa.</p>
        )}

        <div className="delivery-list">
          {deliveries.map((delivery) => (
            <button
              key={delivery.id}
              type="button"
              className={`delivery-card ${selectedId === delivery.id ? "selected" : ""}`}
              onClick={() => setSelectedId(delivery.id)}
            >
              <span className={`status-dot ${delivery.estado.toLowerCase()}`} />
              <div>
                <strong>#{delivery.id} · {delivery.cliente_nombre}</strong>
                <span>{delivery.direccion}</span>
              </div>
              <span className="delivery-status">{STATUS_LABEL[delivery.estado]}</span>
            </button>
          ))}
        </div>
      </section>
    </main>
  );
}
