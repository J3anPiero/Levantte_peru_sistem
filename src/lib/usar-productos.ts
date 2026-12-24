"use client";

import { useEffect, useState } from "react";
import type { Product } from "./types";

/*
 * Trae por HTTP los productos que el navegador necesita pintar.
 *
 * Lo usan el carrito y los favoritos, que guardan identificadores en
 * localStorage y nada más. Antes resolvían el identificador contra el catálogo
 * importado en el paquete; ahora el catálogo vive en la base y hay que
 * pedirlo.
 *
 * Una caché a nivel de módulo, compartida por todos los componentes que lo
 * usen: la cabecera pinta el contador del carrito, la página del carrito pinta
 * las líneas y el resumen del checkout vuelve a pintarlas. Sin ella, los tres
 * pedirían lo mismo por separado en cada render.
 */
const cache = new Map<string, Product>();
const enVuelo = new Map<string, Promise<void>>();

async function traer(ids: string[]) {
  const faltan = ids.filter((id) => !cache.has(id));
  if (!faltan.length) return;

  // Si otra parte de la pantalla ya está pidiendo estos mismos, se espera a
  // esa petición en vez de lanzar otra igual.
  const clave = faltan.slice().sort().join(",");
  const yaVa = enVuelo.get(clave);
  if (yaVa) return yaVa;

  const promesa = (async () => {
    try {
      const res = await fetch(`/api/productos?ids=${encodeURIComponent(faltan.join(","))}`);
      if (!res.ok) return;
      for (const p of (await res.json()) as Product[]) cache.set(p.id, p);
    } catch {
      /* sin conexión: las líneas se quedan sin pintar y el carrito no miente */
    } finally {
      enVuelo.delete(clave);
    }
  })();

  enVuelo.set(clave, promesa);
  return promesa;
}

/**
 * Devuelve los productos de esos identificadores, en ese orden, y si alguno
 * todavía no llegó lo omite. `listo` distingue las dos situaciones que de otro
 * modo se confunden: un carrito vacío y un carrito que aún no cargó.
 */
export function useProductos(ids: string[]) {
  const clave = ids.join(",");
  const [, forzar] = useState(0);
  const [listo, setListo] = useState(() => ids.every((id) => cache.has(id)));

  useEffect(() => {
    let vivo = true;
    const lista = clave ? clave.split(",") : [];
    if (lista.every((id) => cache.has(id))) {
      setListo(true);
      return;
    }
    setListo(false);
    void traer(lista).then(() => {
      if (!vivo) return;
      setListo(true);
      forzar((n) => n + 1);
    });
    return () => {
      vivo = false;
    };
  }, [clave]);

  const encontrados = (clave ? clave.split(",") : [])
    .map((id) => cache.get(id))
    .filter((p): p is Product => Boolean(p));

  return { productos: encontrados, listo };
}

/** Un solo producto, para quien no necesita la lista. */
export function useProducto(id: string | undefined) {
  const { productos, listo } = useProductos(id ? [id] : []);
  return { producto: productos[0], listo };
}
