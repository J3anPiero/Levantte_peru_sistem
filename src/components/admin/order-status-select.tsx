"use client";

import { useState, useTransition } from "react";
import { Check, Loader2 } from "lucide-react";
import { orderStatusLabel } from "@/data/orders";
import { avanzarPedido } from "@/app/admin/acciones";
import type { OrderStatus } from "@/lib/types";

const ESTADOS: OrderStatus[] = ["por_validar", "pagado", "preparando", "en_camino", "entregado", "cancelado"];

/**
 * Cambia el estado de un pedido desde la tabla.
 *
 * Antes era un botón deshabilitado con la promesa de la fase 2. Ahora escribe
 * en la base y deja constancia de quién y cuándo en `cambios_de_pedido`.
 *
 * No hay confirmación intermedia a propósito: el único cambio difícil de
 * deshacer es cancelar, y ese ya avisa. Para el resto, pedir confirmación en
 * cada paso de una cola de veinte pedidos es la clase de fricción que lleva a
 * la gente a dejar de actualizar los estados.
 */
export function OrderStatusSelect({ numero, actual }: { numero: string; actual: OrderStatus }) {
  const [estado, setEstado] = useState(actual);
  const [error, setError] = useState("");
  const [guardado, setGuardado] = useState(false);
  const [pendiente, empezar] = useTransition();

  const cambiar = (nuevo: OrderStatus) => {
    if (nuevo === estado) return;
    if (nuevo === "cancelado" && !confirm(`¿Cancelar el pedido ${numero}? El cliente deja de verlo como activo.`)) {
      return;
    }

    const anterior = estado;
    // Se pinta el cambio antes de que el servidor conteste y se revierte si
    // falla: una tabla que no reacciona hasta que vuelve la red parece rota.
    setEstado(nuevo);
    setError("");

    empezar(async () => {
      const r = await avanzarPedido(numero, nuevo);
      if (r.ok) {
        setGuardado(true);
        setTimeout(() => setGuardado(false), 2000);
      } else {
        setEstado(anterior);
        setError(r.error);
      }
    });
  };

  return (
    <span className="inline-flex items-center gap-1.5">
      <label className="sr-only" htmlFor={`estado-${numero}`}>
        Estado del pedido {numero}
      </label>
      <select
        id={`estado-${numero}`}
        value={estado}
        disabled={pendiente}
        onChange={(e) => cambiar(e.target.value as OrderStatus)}
        className="h-8 cursor-pointer rounded-md border-[1.5px] border-line bg-white px-2 text-[12px] font-semibold disabled:opacity-60"
      >
        {ESTADOS.map((s) => (
          <option key={s} value={s}>
            {orderStatusLabel[s]}
          </option>
        ))}
      </select>
      {pendiente && <Loader2 className="size-3.5 animate-spin text-muted" />}
      {guardado && !pendiente && <Check className="size-3.5 text-ok" strokeWidth={3} />}
      {error && <span className="text-[11px] text-brand">{error}</span>}
    </span>
  );
}
