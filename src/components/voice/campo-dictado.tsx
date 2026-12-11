"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import clsx from "clsx";
import { Mic } from "lucide-react";
import {
  dictadoErrores,
  digitosDeDictado,
  getRecognitionCtor,
  type SpeechRecognitionLike,
} from "@/lib/dictado";

/*
 * Envuelve un campo numérico y le agrega un micrófono para dictarlo.
 *
 * Pensado para documentos: RUC, DNI, celular. A diferencia del buscador, aquí
 * no se escribe lo que se escuchó tal cual, se extraen solo los dígitos, porque
 * un RUC con un espacio o un punto de más no pasa la validación.
 *
 * Lo dictado se escribe completo, aunque sobren o falten dígitos: recortarlo
 * en silencio daría un documento equivocado con cara de correcto. Si la cuenta
 * no cuadra se avisa y se deja corregir a mano.
 *
 * El campo va como children para que conserve su id, su label y sus errores;
 * solo necesita espacio a la derecha (pr-10) para que el botón no tape el texto.
 */
export function CampoDictado({
  max,
  etiqueta,
  pista,
  onDigitos,
  children,
}: {
  /** Cuántos dígitos tiene el dato: 11 para un RUC, 8 para un DNI. */
  max: number;
  /** Qué se dicta, para el lector de pantalla: "el RUC". */
  etiqueta: string;
  /** Cómo pedirlo mientras escucha: "Di los 11 dígitos del RUC". */
  pista: string;
  onDigitos: (digitos: string) => void;
  children: React.ReactNode;
}) {
  const [soportado, setSoportado] = useState(false);
  const [escuchando, setEscuchando] = useState(false);
  const [parcial, setParcial] = useState("");
  const [mensaje, setMensaje] = useState("");
  const reconocimiento = useRef<SpeechRecognitionLike | null>(null);

  // La detección se hace tras montar para que el servidor y el cliente rindan lo mismo.
  useEffect(() => {
    setSoportado(Boolean(getRecognitionCtor()));
    return () => reconocimiento.current?.abort();
  }, []);

  const escuchar = useCallback(() => {
    const Ctor = getRecognitionCtor();
    if (!Ctor) return;
    if (escuchando) {
      reconocimiento.current?.stop();
      setEscuchando(false);
      return;
    }

    const rec = new Ctor();
    reconocimiento.current = rec;
    rec.lang = "es-PE";
    rec.continuous = false;
    rec.interimResults = true;
    rec.maxAlternatives = 1;

    rec.onresult = (evento) => {
      let texto = "";
      let final = false;
      for (let i = evento.resultIndex; i < evento.results.length; i++) {
        const resultado = evento.results[i];
        texto += resultado[0]?.transcript ?? "";
        if (resultado.isFinal) final = true;
      }
      const digitos = digitosDeDictado(texto);
      if (!final) {
        setParcial(digitos);
        return;
      }
      setParcial("");
      setEscuchando(false);
      rec.stop();
      if (!digitos) {
        setMensaje("No escuché números. Prueba diciendo los dígitos uno por uno.");
        return;
      }
      onDigitos(digitos);
      setMensaje(
        digitos.length === max
          ? ""
          : `Escuché ${digitos.length} ${digitos.length === 1 ? "dígito" : "dígitos"} y son ${max}. Corrígelo o dicta otra vez.`,
      );
    };

    rec.onerror = (evento) => {
      setEscuchando(false);
      setParcial("");
      setMensaje(dictadoErrores[evento.error] ?? "No se pudo usar el micrófono.");
    };

    rec.onend = () => {
      setEscuchando(false);
      setParcial("");
    };

    try {
      setMensaje("");
      setParcial("");
      setEscuchando(true);
      rec.start();
    } catch {
      setEscuchando(false);
      setMensaje("El dictado ya estaba activo.");
    }
  }, [escuchando, max, onDigitos]);

  return (
    <>
      <div className={clsx("relative flex min-w-0 flex-col", escuchando && "rounded-[10px] ring-2 ring-brand")}>
        {children}
        {soportado && (
          <button
            type="button"
            onClick={escuchar}
            aria-pressed={escuchando}
            aria-label={escuchando ? "Detener el dictado" : `Dictar ${etiqueta}`}
            title={escuchando ? "Detener el dictado" : `Dictar ${etiqueta}`}
            className={clsx(
              "absolute top-0 right-0 flex h-11 w-10 cursor-pointer items-center justify-center rounded-r-[10px] transition-colors",
              escuchando ? "text-brand" : "text-muted hover:text-brand",
            )}
          >
            {escuchando && <span aria-hidden="true" className="absolute size-7 animate-ping rounded-full bg-brand/30" />}
            <Mic className="relative size-[17px]" strokeWidth={2} />
          </button>
        )}
      </div>
      {(escuchando || mensaje) && (
        <span role="status" aria-live="polite" className={clsx("text-xs", escuchando ? "text-brand" : "text-muted")}>
          {escuchando ? (parcial ? `Escuchando… ${parcial}` : `Escuchando… ${pista}`) : mensaje}
        </span>
      )}
    </>
  );
}
