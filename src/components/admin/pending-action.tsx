import clsx from "clsx";

interface Props {
  children: React.ReactNode;
  /** Qué hará el control cuando exista, para el tooltip. */
  detail?: string;
  variant?: "outline" | "primary" | "link";
  className?: string;
}

const MOTIVO = "Se activa al conectar el panel con la API (fase 2).";

/**
 * Un control que todavía no existe, pero que se muestra para que se vea dónde
 * va a estar.
 *
 * Antes estos botones eran botones normales: se podían pulsar y no pasaba
 * nada, que es peor que no tenerlos —quien lo prueba cree que el panel está
 * roto—. Deshabilitado y con el motivo en el tooltip, la pantalla dice la
 * verdad: el sitio está reservado, la función llega con el backend. Es la
 * misma promesa que ya hacen las pantallas de "Módulo planificado".
 */
export function PendingAction({ children, detail, variant = "outline", className }: Props) {
  const title = detail ? `${detail} ${MOTIVO}` : MOTIVO;
  return (
    <button
      type="button"
      disabled
      title={title}
      aria-disabled="true"
      className={clsx(
        "cursor-not-allowed opacity-55",
        variant === "outline" && "btn-outline h-10 text-[13px]",
        variant === "primary" && "btn-primary h-10 text-[13px]",
        variant === "link" && "font-semibold text-brand-deep",
        className,
      )}
    >
      {children}
    </button>
  );
}
