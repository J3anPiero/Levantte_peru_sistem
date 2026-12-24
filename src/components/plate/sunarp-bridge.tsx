"use client";

import { useState } from "react";
import { Check, ClipboardCopy, ExternalLink } from "lucide-react";
import {
  formatPlate,
  isValidVin,
  normalizePlate,
  SUNARP_URL,
  ultimosDelVin,
  type VehiclePublic,
} from "@/lib/plate";

/*
 * Puente manual hacia la consulta oficial.
 *
 * El formulario de SUNARP está detrás de Cloudflare Turnstile, que solo entrega
 * su token cuando comprueba que hay una persona en un navegador real. No se
 * puede consultar desde el servidor, y saltarse esa comprobación no es una
 * opción. Así que se hace lo honesto: el visitante consulta en la página
 * oficial —gratis, en su propio navegador, con sus propios ojos— y trae el
 * resultado. Le ahorramos lo único que podemos ahorrarle, que es teclear la
 * placa dos veces y buscar la dirección.
 *
 * Lo que entra por aquí queda marcado como declarado por el usuario. No lo
 * verificamos, y la ficha lo dice: en una tienda de repuestos, presentar como
 * comprobado un dato que nadie comprobó termina en una pieza que no calza.
 */

/** Las cuatro carrocerías que la ilustración sabe dibujar, más la salida. */
const bodyTypes = ["Sedán", "Hatchback", "SUV", "Pickup", "Station wagon", "Van"];

const colors = ["Blanco", "Negro", "Gris plata", "Gris grafito", "Rojo", "Azul", "Verde", "Beige", "Amarillo"];

interface Props {
  plate: string;
  onVehicle: (vehicle: VehiclePublic) => void;
}

const currentYear = new Date().getFullYear();

export function SunarpBridge({ plate, onVehicle }: Props) {
  const [copied, setCopied] = useState(false);
  const [open, setOpen] = useState(false);
  const [error, setError] = useState("");

  const copyAndOpen = async () => {
    // El portapapeles puede fallar —permiso denegado, contexto no seguro— y no
    // es motivo para no abrir la página: la placa ya está escrita arriba.
    try {
      await navigator.clipboard.writeText(normalizePlate(plate));
      setCopied(true);
      setTimeout(() => setCopied(false), 4000);
    } catch {
      /* sin portapapeles, el visitante la teclea */
    }
    window.open(SUNARP_URL, "_blank", "noopener,noreferrer");
    setOpen(true);
  };

  const submit = (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const read = (name: string) => String(form.get(name) ?? "").trim();

    const make = read("marca");
    const model = read("modelo");
    const year = Number(read("anio"));
    const vin = read("serie").toUpperCase();

    if (!make || !model) {
      setError("La marca y el modelo son obligatorios: el catálogo se filtra por ellos.");
      return;
    }
    if (!Number.isInteger(year) || year < 1960 || year > currentYear + 1) {
      setError(`Escribe un año entre 1960 y ${currentYear + 1}.`);
      return;
    }
    if (vin && !isValidVin(vin)) {
      setError("Ese número de serie no supera el dígito verificador. Revísalo o déjalo vacío.");
      return;
    }

    setError("");
    onVehicle({
      // Con guion, como las del padrón: la ficha la muestra tal cual y
      // "ABC123" junto a "V1A-234" delata que vino por otro camino.
      plate: formatPlate(plate),
      /*
       * Del número de serie solo sobreviven los cuatro últimos caracteres, y
       * se recortan aquí mismo. El VIN completo que el visitante acaba de
       * teclear existe en la variable `vin` de arriba, se usa para validar el
       * dígito verificador y se pierde al salir de esta función: no entra en
       * el estado de React, no llega a la ficha y no sale en ninguna petición.
       *
       * Sí, lo escribió él y es su propio auto. Pero la regla vale más barata
       * siendo una sola: el VIN entero no se guarda en el navegador, venga de
       * donde venga. Un formulario que lo retiene es un formulario que mañana
       * alguien serializa en un enlace para compartir.
       */
      vinUltimos: ultimosDelVin(vin),
      make,
      model,
      year,
      // Vacío si no se informó. Rellenarlo con "Automóvil" o "Sin color
      // registrado" solo sirve para que la ficha parezca completa; la ficha
      // omite lo que falta, que es más honesto y se lee mejor.
      bodyType: read("carroceria"),
      color: read("color"),
      engine: read("motor") || undefined,
    });
  };

  return (
    <section className="card flex flex-col gap-5 p-6">
      <div className="flex flex-col gap-1.5">
        <span className="kicker">Consulta oficial</span>
        <h2 className="text-xl font-bold tracking-tight">Tráelo desde SUNARP</h2>
        <p className="m-0 max-w-[560px] text-sm leading-relaxed text-muted">
          La consulta vehicular de SUNARP es gratuita y no pide registro, pero su formulario incluye una verificación
          antibot que solo una persona puede resolver. Abre la página, consulta tu placa y copia aquí lo que te
          muestre: desde ahí seguimos nosotros.
        </p>
      </div>

      <ol className="m-0 flex list-none flex-col gap-4 p-0">
        <li className="flex flex-col gap-3">
          <div className="flex items-start gap-3">
            <span className="mt-0.5 flex size-6 shrink-0 items-center justify-center rounded-full bg-ink text-[11px] font-bold text-white">
              1
            </span>
            <div className="flex min-w-0 flex-col gap-2">
              <span className="text-sm font-semibold">Consulta la placa en la página oficial</span>
              <button type="button" onClick={copyAndOpen} className="btn-outline h-10 w-fit text-[13px]">
                {copied ? <Check className="size-4 text-ok" strokeWidth={2.5} /> : <ClipboardCopy className="size-4" />}
                {copied ? `${normalizePlate(plate)} copiada · abriendo SUNARP` : "Copiar placa y abrir SUNARP"}
                <ExternalLink className="size-3.5 text-muted" />
              </button>
              <span className="text-xs text-muted">
                Se abre en una pestaña nueva con la placa en el portapapeles. Pégala, resuelve la verificación y pulsa
                «Realizar Búsqueda».
              </span>
            </div>
          </div>
        </li>

        <li className="flex items-start gap-3">
          <span className="mt-0.5 flex size-6 shrink-0 items-center justify-center rounded-full bg-ink text-[11px] font-bold text-white">
            2
          </span>
          <div className="flex min-w-0 flex-1 flex-col gap-3">
            <span className="text-sm font-semibold">Copia aquí lo que te muestre</span>

            {!open ? (
              <button type="button" onClick={() => setOpen(true)} className="w-fit text-sm font-semibold text-brand">
                Ya tengo los datos, escribirlos →
              </button>
            ) : (
              <form onSubmit={submit} className="flex flex-col gap-3">
                <div className="grid gap-3 sm:grid-cols-2">
                  <Field name="marca" label="Marca" required placeholder="Toyota" />
                  <Field name="modelo" label="Modelo" required placeholder="Hilux" />
                  <Field
                    name="anio"
                    label="Año del modelo"
                    required
                    placeholder={String(currentYear - 5)}
                    inputMode="numeric"
                  />
                  <Field name="color" label="Color" placeholder="Gris plata" list="colores-sunarp" />
                  <label className="flex flex-col gap-1.5">
                    <span className="text-[11px] font-semibold tracking-[0.06em] text-muted uppercase">Carrocería</span>
                    <select name="carroceria" className="h-11 rounded-[10px] border-[1.5px] border-line bg-white px-3 text-sm">
                      <option value="">Sin especificar</option>
                      {bodyTypes.map((b) => (
                        <option key={b} value={b}>
                          {b}
                        </option>
                      ))}
                    </select>
                  </label>
                  <Field name="motor" label="Motor" placeholder="2.4 D-4D" />
                  <div className="sm:col-span-2">
                    <Field name="serie" label="Número de serie (VIN)" placeholder="Opcional · 17 caracteres" />
                  </div>
                </div>

                <datalist id="colores-sunarp">
                  {colors.map((c) => (
                    <option key={c} value={c} />
                  ))}
                </datalist>

                {error && <p className="m-0 text-[13px] text-brand">{error}</p>}

                <button type="submit" className="btn-primary h-11 w-fit text-sm">
                  Ver piezas de este vehículo
                </button>
                <p className="m-0 text-xs leading-relaxed text-muted">
                  Guardamos esto solo en esta pantalla, para filtrar el catálogo. No se envía a ningún servidor ni queda
                  asociado a tu cuenta.
                </p>
              </form>
            )}
          </div>
        </li>
      </ol>
    </section>
  );
}

function Field({
  name,
  label,
  required,
  placeholder,
  list,
  inputMode,
}: {
  name: string;
  label: string;
  required?: boolean;
  placeholder?: string;
  list?: string;
  inputMode?: "numeric";
}) {
  return (
    <label className="flex flex-col gap-1.5">
      <span className="text-[11px] font-semibold tracking-[0.06em] text-muted uppercase">
        {label}
        {required && <span className="text-brand"> *</span>}
      </span>
      <input
        name={name}
        list={list}
        inputMode={inputMode}
        placeholder={placeholder}
        autoComplete="off"
        className="h-11 rounded-[10px] border-[1.5px] border-line bg-white px-3 text-sm placeholder:text-line-2 focus:border-brand focus:outline-none"
      />
    </label>
  );
}
