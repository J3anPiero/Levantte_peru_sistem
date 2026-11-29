import Link from "next/link";
import clsx from "clsx";
import { Check, Info } from "lucide-react";
import type { Product } from "@/lib/types";
import { describeFit, fitsVehicle, productBrand, type VehicleQuery } from "@/lib/catalog";
import { formatPrice } from "@/lib/format";
import { FavoriteButton } from "@/components/favorites/favorite-button";
import { PartIllustration } from "./part-illustration";
import { ProductBadge, StockLabel } from "./product-card";
import { AddToCartButton } from "@/components/cart/add-to-cart-button";

interface Props {
  product: Product;
  vehicle?: VehicleQuery;
}

/**
 * El mismo producto que `ProductCard`, pero en una fila.
 *
 * La vista en lista existe para comparar: en una rejilla hay que saltar la
 * vista entre tarjetas para enfrentar dos precios, y en una fila los precios
 * caen en la misma columna. Por eso aquí la ficha larga —compatibilidad y
 * código— tiene sitio, y en la tarjeta no.
 */
export function ProductRow({ product, vehicle }: Props) {
  const brand = productBrand(product);
  const fit = fitsVehicle(product, vehicle);
  const fits = product.fits.length
    ? describeFit(product.fits[0]).replace(/ ·.*$/, "") + (product.fits.length > 1 ? ` y ${product.fits.length - 1} más` : "")
    : "Compatible con múltiples modelos";

  return (
    <article className="product-card group/card flex-row items-stretch gap-0 sm:flex">
      <div className="relative w-full shrink-0 overflow-hidden sm:w-[170px]">
        <ProductBadge product={product} />
        <FavoriteButton product={product} />
        <Link
          href={`/producto/${product.slug}`}
          className="product-media flex h-[150px] items-center justify-center bg-mist sm:h-full"
          aria-label={product.name}
        >
          <PartIllustration kind={product.kind} size={96} />
        </Link>
      </div>

      <div className="flex min-w-0 flex-1 flex-col gap-3 p-4 sm:flex-row sm:items-center">
        <div className="flex min-w-0 flex-1 flex-col gap-1">
          <span className="text-[11px] font-bold tracking-[0.1em] text-muted uppercase">{brand.name}</span>
          <Link
            href={`/producto/${product.slug}`}
            className="text-base leading-snug font-semibold text-ink no-underline transition-colors duration-300 hover:text-brand"
          >
            {product.shortName ?? product.name}
          </Link>
          <span className="text-xs text-muted">
            Cód. {product.sku}
            {product.oem ? ` · OEM ${product.oem}` : product.ref ? ` · Ref. ${product.ref}` : ""}
          </span>
          {fit === true ? (
            <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-ok">
              <Check className="size-3.5" strokeWidth={3} />
              Compatible con tu {vehicle?.make} {vehicle?.model} {vehicle?.year}
            </span>
          ) : fit === undefined && vehicle?.make ? (
            <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-muted">
              <Info className="size-3.5" strokeWidth={2.5} />
              Verificar compatibilidad
            </span>
          ) : (
            <span className="text-xs text-muted">{fits}</span>
          )}
        </div>

        {/* El precio y la acción van en su propia columna y con ancho fijo: es
            lo que hace que al comparar dos filas los importes queden alineados
            uno debajo del otro en vez de bailar con el largo del nombre. */}
        <div className={clsx("flex shrink-0 items-end justify-between gap-3", "sm:w-[190px] sm:flex-col sm:items-end")}>
          <div className="flex flex-col sm:items-end">
            <div className="flex items-baseline gap-2">
              <span className="font-display text-xl font-bold">{formatPrice(product.price)}</span>
              {product.compareAtPrice && <span className="text-[13px] text-muted line-through">{formatPrice(product.compareAtPrice)}</span>}
            </div>
            <StockLabel product={product} />
          </div>
          <AddToCartButton product={product} />
        </div>
      </div>
    </article>
  );
}
