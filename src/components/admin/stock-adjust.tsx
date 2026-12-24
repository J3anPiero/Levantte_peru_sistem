"use client";

import { useState, useTransition } from "react";
import { Check, Loader2, Minus, Plus } from "lucide-react";
import { ajustarStock } from "@/app/admin/acciones";

/**
 * Suma o resta unidades de stock sin salir de la tabla.
 *
 * Reponer es la tarea más repetida del panel y la que peor encaja en un
 * formulario de ficha completa: quien recibe mercadería va con el albarán en
 * la mano, fila por fila. Dos botones y una casilla bastan.
 *
 * Cada ajuste queda registrado en `movimientos_de_stock` con su motivo: el
 * número de unidades dice cuánto hay, el historial dice por qué.
 */
export function StockAdjust({ productId, stock }: { productId: string; stock: number }) {
  const [valor, setValor] = useState(stock);
  const [error, setError] = useState("");
  const [guardado, setGuardado] = useState(false);
  const [pendiente, empezar] = useTransition();

  const ajustar = (delta: number) => {
    if (valor + delta < 0) {
      setError("No puede quedar en negativo.");
      return;
    }
    setError("");
    setValor((v) => v + delta);

    empezar(async () => {
      const r = await ajustarStock(productId, delta, delta > 0 ? "Reposición desde el panel" : "Salida desde el panel");
      if (r.ok) {
        setValor(r.stock);
        setGuardado(true);
        setTimeout(() => setGuardado(false), 1800);
      } else {
        setValor((v) => v - delta);
        setError(r.error);
      }
    });
  };

  return (
    <span className="inline-flex items-center gap-1">
      <button
        type="button"
        onClick={() => ajustar(-1)}
        disabled={pendiente || valor === 0}
        aria-label="Restar una unidad"
        className="flex size-6 cursor-pointer items-center justify-center rounded border border-line hover:border-brand disabled:cursor-not-allowed disabled:opacity-40"
      >
        <Minus className="size-3" strokeWidth={2.5} />
      </button>
      <span className="min-w-7 text-center font-semibold tabular-nums">{valor}</span>
      <button
        type="button"
        onClick={() => ajustar(1)}
        disabled={pendiente}
        aria-label="Sumar una unidad"
        className="flex size-6 cursor-pointer items-center justify-center rounded border border-line hover:border-brand disabled:cursor-not-allowed disabled:opacity-40"
      >
        <Plus className="size-3" strokeWidth={2.5} />
      </button>
      {pendiente && <Loader2 className="size-3 animate-spin text-muted" />}
      {guardado && !pendiente && <Check className="size-3 text-ok" strokeWidth={3} />}
      {error && <span className="text-[11px] text-brand">{error}</span>}
    </span>
  );
}
