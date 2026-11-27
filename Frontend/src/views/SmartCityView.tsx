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

const STATUS_LABEL: Record<DeliveryStatus, string> = {
  PENDIENTE: "Pendiente",
  EN_CAMINO: "En camino",
  ENTREGADO: "Completado",
};

interface ProductOption {
  code: string;
  label: string;
  stock: number;
}

interface GeocodeResult {
  lat: number;
  lng: number;
  label: string;
}

function escapeHtml(value: string): string {
  return value.replace(/[&<>"']/g, (character) => ({
    "&": "&amp;",
    "<": "&lt;",
    ">": "&gt;",
    '"': "&quot;",
    "'": "&#39;",
  })[character] ?? character);
}

function getDeliveryCoordinates(deliveries: Delivery[]): L.LatLngTuple[] {
  return deliveries.flatMap((delivery) => {
    const lat = Number(delivery.latitud);
    const lng = Number(delivery.longitud);
    if (!Number.isFinite(lat) || !Number.isFinite(lng)) return [];
    return [[lat, lng]];
  });
}

function fitMapToDeliveries(instance: L.Map, deliveries: Delivery[]) {
  const coordinates = getDeliveryCoordinates(deliveries);
  instance.invalidateSize();

  if (coordinates.length === 0) {
    instance.setView(BOGOTA, 13);
  } else if (coordinates.length === 1) {
    instance.setView(coordinates[0], 14);
  } else {
    instance.fitBounds(L.latLngBounds(coordinates), {
      padding: [36, 36],
      maxZoom: 14,
    });
  }
}

async function geocodeAddress(address: string): Promise<GeocodeResult | null> {
  const query = /bogot/i.test(address) ? address : `${address}, Bogotá, Colombia`;
  const params = new URLSearchParams({
    format: "jsonv2",
    limit: "1",
    countrycodes: "co",
    viewbox: "-74.25,4.45,-73.95,4.85",
    bounded: "1",
    q: query,
  });

  const response = await fetch(`https://nominatim.openstreetmap.org/search?${params.toString()}`, {
    headers: { Accept: "application/json" },
  });
  if (!response.ok) {
    throw new Error(`Geocodificador no disponible (${response.status})`);
  }

  const data = (await response.json()) as Array<{ lat: string; lon: string; display_name: string }>;
  const result = data[0];
  if (!result) return null;

  const lat = Number(result.lat);
  const lng = Number(result.lon);
  if (!Number.isFinite(lat) || !Number.isFinite(lng)) return null;

  return { lat, lng, label: result.display_name.split(",")[0] ?? address };
}

export default function SmartCityView() {
  const mapContainer = useRef<HTMLDivElement | null>(null);
  const map = useRef<L.Map | null>(null);
  const deliveryLayer = useRef<L.LayerGroup | null>(null);
  const previewMarker = useRef<L.Marker | null>(null);
  const deliveryMarkers = useRef(new Map<number, L.Marker>());

  const [deliveries, setDeliveries] = useState<Delivery[]>([]);
  const [products, setProducts] = useState<ProductOption[]>([]);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [saving, setSaving] = useState(false);
  const [updatingDeliveryId, setUpdatingDeliveryId] = useState<number | null>(null);
  const [geocoding, setGeocoding] = useState(false);
  const [needsGeocode, setNeedsGeocode] = useState(true);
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

  const showPreview = (lat: number, lng: number) => {
    if (!map.current) return;
    if (!previewMarker.current) {
      previewMarker.current = L.marker([lat, lng], {
        icon: L.divIcon({
          className: "preview-marker",
          html: "🏠",
          iconSize: [32, 32],
          iconAnchor: [16, 28],
        }),
      }).addTo(map.current);
    } else {
      previewMarker.current.setLatLng([lat, lng]);
    }
    map.current.flyTo([lat, lng], 16, { duration: 0.8 });
  };

  useEffect(() => {
    if (!mapContainer.current || map.current) return;

    const markers = deliveryMarkers.current;
    const instance = L.map(mapContainer.current).setView(BOGOTA, 13);
    L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
      attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
      maxZoom: 19,
    }).addTo(instance);

    deliveryLayer.current = L.layerGroup().addTo(instance);

    const resizeObserver = new ResizeObserver(() => {
      instance.invalidateSize({ pan: false });
    });
    resizeObserver.observe(mapContainer.current);

    const handleMapClick = (event: L.LeafletMouseEvent) => {
      const lat = event.latlng.lat;
      const lng = event.latlng.lng;
      setForm((current) => ({
        ...current,
        latitud: lat.toFixed(6),
        longitud: lng.toFixed(6),
      }));
      setNeedsGeocode(false);
      showPreview(lat, lng);
    };
    instance.on("click", handleMapClick);

    map.current = instance;

    return () => {
      instance.off("click", handleMapClick);
      resizeObserver.disconnect();
      instance.remove();
      map.current = null;
      deliveryLayer.current = null;
      previewMarker.current = null;
      markers.clear();
    };
  }, []);

  useEffect(() => {
    const layer = deliveryLayer.current;
    if (!layer) return;
    layer.clearLayers();
    deliveryMarkers.current.clear();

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
      deliveryMarkers.current.set(delivery.id, marker);
    }

    if (map.current) fitMapToDeliveries(map.current, deliveries);
  }, [deliveries]);

  useEffect(() => {
    const instance = map.current;
    const current = deliveries.find((delivery) => delivery.id === selectedId);
    if (!instance || !current) return;

    const lat = Number(current.latitud);
    const lng = Number(current.longitud);
    if (Number.isFinite(lat) && Number.isFinite(lng)) {
      instance.invalidateSize();
      instance.flyTo([lat, lng], 16, { duration: 0.8 });
      deliveryMarkers.current.get(current.id)?.openPopup();
    }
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
      } catch (error) {
        toast.error(getApiErrorMessage(error, "No se pudo cargar Smart City."));
      }
    };

    load();
  }, []);

  const handleGeocode = async () => {
    if (!form.direccion.trim()) {
      toast.error("Escribe una dirección.");
      return;
    }

    setGeocoding(true);
    try {
      const result = await geocodeAddress(form.direccion);
      if (!result) {
        toast.error("No se encontró la dirección. Prueba con una dirección más completa.");
        return;
      }

      setForm((current) => ({
        ...current,
        latitud: result.lat.toFixed(6),
        longitud: result.lng.toFixed(6),
      }));
      setNeedsGeocode(false);
      showPreview(result.lat, result.lng);
      toast.success(`Dirección ubicada: ${result.label}`);
    } catch (error) {
      toast.error(getApiErrorMessage(error, "No se pudo buscar la dirección."));
    } finally {
      setGeocoding(false);
    }
  };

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

    let lat = Number(form.latitud);
    let lng = Number(form.longitud);
    if (needsGeocode) {
      try {
        const result = await geocodeAddress(form.direccion);
        if (!result) {
          toast.error("No se pudo ubicar la dirección. Ajusta el punto en el mapa.");
          return;
        }
        lat = result.lat;
        lng = result.lng;
        setForm((current) => ({
          ...current,
          latitud: lat.toFixed(6),
          longitud: lng.toFixed(6),
        }));
        showPreview(lat, lng);
      } catch (error) {
        toast.error(getApiErrorMessage(error, "No se pudo buscar la dirección."));
        return;
      }
    }

    const payload: CreateDeliveryPayload = {
      clienteNombre: form.clienteNombre.trim(),
      direccion: form.direccion.trim(),
      latitud: lat,
      longitud: lng,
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
        previewMarker.current?.remove();
        previewMarker.current = null;
      }
    } catch (error) {
      toast.error(getApiErrorMessage(error, "No se pudo crear el domicilio."));
    } finally {
      setSaving(false);
    }
  };

  const handleComplete = async (delivery: Delivery) => {
    if (delivery.estado !== "PENDIENTE" || updatingDeliveryId !== null) return;

    setUpdatingDeliveryId(delivery.id);
    try {
      const { data } = await api.patch<{ success: boolean; data: Delivery }>(
        `/deliveries/${delivery.id}/status`,
        { estado: "ENTREGADO" },
        { headers: { Authorization: `Bearer ${token()}` } },
      );
      setDeliveries((current) =>
        current.map((item) => item.id === delivery.id ? data.data : item),
      );
      toast.success("Pedido marcado como completado.");
    } catch (error) {
      toast.error(getApiErrorMessage(error, "No se pudo completar el pedido."));
    } finally {
      setUpdatingDeliveryId(null);
    }
  };

  return (
    <main className="smartcity-page">
      <header className="smartcity-header">
        <div>
          <p className="smartcity-eyebrow">Domicilios y logística</p>
          <h1>Smart City · Domicilios</h1>
          <p className="smartcity-subtitle">
            Escribe una dirección, ubícala en el mapa y crea el domicilio con su producto.
          </p>
        </div>
      </header>

      <section className="smartcity-grid">
        <div className="smartcity-map-card">
          <div ref={mapContainer} className="smartcity-map" />
          <div className="map-controls">
            <button type="button" onClick={() => map.current && fitMapToDeliveries(map.current, deliveries)}>
              Ver todos
            </button>
          </div>
          <div className="map-legend">
            <span><i className="map-legend-dot pendiente" />Pendiente</span>
            <span><i className="map-legend-dot en_camino" />En camino</span>
            <span><i className="map-legend-dot entregado" />Completado</span>
            <span>🏠 Dirección buscada</span>
            <span>Haz clic en el mapa para ajustar el punto</span>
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
              <div className="address-row">
                <input
                  value={form.direccion}
                  onChange={(event) => {
                    setForm({ ...form, direccion: event.target.value });
                    setNeedsGeocode(true);
                  }}
                  placeholder="Calle 26 # 68-35, Bogotá"
                />
                <button type="button" onClick={handleGeocode} disabled={geocoding}>
                  {geocoding ? "Buscando..." : "Ubicar"}
                </button>
              </div>
            </label>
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
            {needsGeocode && (
              <p className="form-hint">
                La dirección se ubicará automáticamente al guardar, o usa “Ubicar”.
              </p>
            )}
          </form>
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
              </p>
            </div>
            <span className={`status-pill ${selected.estado.toLowerCase()}`}>
              {STATUS_LABEL[selected.estado]}
            </span>
            {selected.estado === "PENDIENTE" && (
              <button
                type="button"
                className="delivery-complete"
                onClick={() => handleComplete(selected)}
                disabled={updatingDeliveryId === selected.id}
              >
                {updatingDeliveryId === selected.id ? "Completando..." : "Marcar como completado"}
              </button>
            )}
          </div>
        ) : (
          <p className="empty-state">
            Selecciona un domicilio de la lista o un marcador para ver sus detalles.
          </p>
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
