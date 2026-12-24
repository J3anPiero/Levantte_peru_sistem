"use client";

import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import { categoryTree } from "@/data/categories";
import { useProductos } from "@/lib/usar-productos";
import { site } from "@/lib/site";
import { round2 } from "@/lib/format";
import type { CartItem, Product } from "@/lib/types";

const STORAGE_KEY = "gaudi-cart-v1";

export interface Coupon {
  code: string;
  description: string;
  /** Returns the discount for a line (gross) or 0. */
  apply: (product: Product, lineTotal: number) => number;
}

const FRENOS_IDS = new Set(categoryTree("frenos"));

export const coupons: Coupon[] = [
  {
    code: "FRENOS20",
    description: "20% en pastillas y discos de freno",
    apply: (p, line) => (FRENOS_IDS.has(p.categoryId) ? line * 0.2 : 0),
  },
  {
    code: "BIENVENIDO10",
    description: "10% en tu primera compra",
    apply: (_p, line) => line * 0.1,
  },
];

export interface CartLine extends CartItem {
  product: Product;
  lineTotal: number;
}

export interface ToastState {
  title: string;
  detail?: string;
  id: number;
}

interface CartContextValue {
  items: CartItem[];
  lines: CartLine[];
  count: number;
  subtotal: number;
  discount: number;
  shippingEstimate: number;
  total: number;
  coupon?: Coupon;
  couponError?: string;
  hydrated: boolean;
  /*
   * Recibe el producto entero, no su identificador. El catálogo ya no está en
   * el paquete del navegador, así que el proveedor no podría buscar el nombre
   * para el aviso ni el precio para el total sin una petición de ida y vuelta
   * —y quien pulsa "Agregar" siempre tiene el producto delante—.
   */
  add: (product: Product, qty?: number) => void;
  update: (productId: string, qty: number) => void;
  remove: (productId: string) => void;
  clear: () => void;
  applyCoupon: (code: string) => boolean;
  removeCoupon: () => void;
  toast?: ToastState;
  notify: (title: string, detail?: string) => void;
  dismissToast: () => void;
}

const CartContext = createContext<CartContextValue | null>(null);

export function CartProvider({ children }: { children: React.ReactNode }) {
  const [items, setItems] = useState<CartItem[]>([]);
  const [couponCode, setCouponCode] = useState<string | undefined>();
  const [couponError, setCouponError] = useState<string | undefined>();
  const [hydrated, setHydrated] = useState(false);
  const [toast, setToast] = useState<ToastState | undefined>();
  const toastTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    try {
      const raw = window.localStorage.getItem(STORAGE_KEY);
      if (raw) {
        const parsed = JSON.parse(raw) as { items?: CartItem[]; coupon?: string };
        // Ya no se comprueba aquí que el producto exista: eso lo dirá la
        // base cuando se pidan las líneas, y un identificador que ya no está
        // en el catálogo simplemente no devuelve producto y no se pinta.
        if (Array.isArray(parsed.items)) setItems(parsed.items.filter((i) => typeof i.productId === "string" && i.qty > 0));
        if (parsed.coupon) setCouponCode(parsed.coupon);
      }
    } catch {
      /* almacenamiento no disponible */
    }
    setHydrated(true);
  }, []);

  useEffect(() => {
    if (!hydrated) return;
    try {
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify({ items, coupon: couponCode }));
    } catch {
      /* ignorar */
    }
  }, [items, couponCode, hydrated]);

  const notify = useCallback((title: string, detail?: string) => {
    if (toastTimer.current) clearTimeout(toastTimer.current);
    setToast({ title, detail, id: Date.now() });
    toastTimer.current = setTimeout(() => setToast(undefined), 3800);
  }, []);

  const dismissToast = useCallback(() => {
    if (toastTimer.current) clearTimeout(toastTimer.current);
    setToast(undefined);
  }, []);

  const add = useCallback(
    (product: Product, qty = 1) => {
      const productId = product.id;
      setItems((prev) => {
        const existing = prev.find((i) => i.productId === productId);
        if (existing) return prev.map((i) => (i.productId === productId ? { ...i, qty: i.qty + qty } : i));
        return [...prev, { productId, qty }];
      });
      notify("Producto agregado al carrito", `${product.shortName ?? product.name} · ${qty} und.`);
    },
    [notify],
  );

  const update = useCallback((productId: string, qty: number) => {
    setItems((prev) => (qty <= 0 ? prev.filter((i) => i.productId !== productId) : prev.map((i) => (i.productId === productId ? { ...i, qty } : i))));
  }, []);

  const remove = useCallback((productId: string) => setItems((prev) => prev.filter((i) => i.productId !== productId)), []);
  const clear = useCallback(() => {
    setItems([]);
    setCouponCode(undefined);
  }, []);

  const coupon = useMemo(() => coupons.find((c) => c.code === couponCode), [couponCode]);

  const applyCoupon = useCallback((code: string) => {
    const found = coupons.find((c) => c.code === code.trim().toUpperCase());
    if (!found) {
      setCouponError("El cupón no existe o ha vencido.");
      return false;
    }
    setCouponCode(found.code);
    setCouponError(undefined);
    return true;
  }, []);

  const removeCoupon = useCallback(() => {
    setCouponCode(undefined);
    setCouponError(undefined);
  }, []);

  /*
   * Los productos de las líneas se piden al servidor por identificador. El
   * carrito guarda qué y cuánto; el precio y el stock salen de la base en cada
   * visita, que es lo que hace que un carrito abandonado hace una semana no
   * cobre el precio de la semana pasada.
   */
  const { productos, listo: productosListos } = useProductos(items.map((i) => i.productId));
  const porId = useMemo(() => new Map(productos.map((p) => [p.id, p])), [productos]);

  const value = useMemo<CartContextValue>(() => {
    const lines: CartLine[] = items
      .map((i) => {
        const product = porId.get(i.productId);
        return product ? { ...i, product, lineTotal: round2(product.price * i.qty) } : null;
      })
      .filter((l): l is CartLine => l !== null);
    const subtotal = round2(lines.reduce((s, l) => s + l.lineTotal, 0));
    const discount = coupon ? round2(lines.reduce((s, l) => s + coupon.apply(l.product, l.lineTotal), 0)) : 0;
    const afterDiscount = subtotal - discount;
    const shippingEstimate = lines.length === 0 || afterDiscount >= site.freeShippingFrom ? 0 : site.localShippingCost;
    return {
      items,
      lines,
      count: lines.reduce((s, l) => s + l.qty, 0),
      subtotal,
      discount,
      shippingEstimate,
      total: round2(afterDiscount + shippingEstimate),
      coupon,
      couponError,
      // "Hidratado" para quien consume el carrito significa que ya se puede
      // decidir si está vacío: hace falta haber leído localStorage y haber
      // recibido los productos. Sin lo segundo, la página del carrito enseña
      // "no tienes nada" durante un instante a quien sí tiene algo.
      hydrated: hydrated && productosListos,
      add,
      update,
      remove,
      clear,
      applyCoupon,
      removeCoupon,
      toast,
      notify,
      dismissToast,
    };
  }, [items, porId, productosListos, coupon, couponError, hydrated, add, update, remove, clear, applyCoupon, removeCoupon, toast, notify, dismissToast]);

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
}

export function useCart() {
  const ctx = useContext(CartContext);
  if (!ctx) throw new Error("useCart debe usarse dentro de CartProvider");
  return ctx;
}
