"use client";

import { useState } from "react";
import { Download } from "lucide-react";

interface Props {
  /** Nombre del archivo, sin extensión. */
  filename: string;
  headers: string[];
  rows: (string | number)[][];
  label?: string;
}

/*
 * Una celda que empieza por = + - @ la ejecuta Excel como fórmula al abrir el
 * archivo. El dato aquí sale del propio panel, pero el día que salga de lo que
 * escribió un cliente —el nombre de una razón social, por ejemplo— un CSV sin
 * esta guarda es una vía de ataque. Se neutraliza anteponiendo un apóstrofo,
 * que Excel no muestra.
 */
function celda(valor: string | number) {
  const texto = String(valor ?? "");
  const seguro = /^[=+\-@\t\r]/.test(texto) ? `'${texto}` : texto;
  return `"${seguro.replace(/"/g, '""')}"`;
}

/**
 * Descarga una tabla como CSV, sin servidor: el panel ya tiene los datos en la
 * página, así que exportarlos no necesita esperar a la API.
 *
 * Separador punto y coma y BOM al inicio porque el destino real es Excel en
 * español, que con coma mete todo en una sola columna y sin BOM rompe las
 * tildes.
 */
export function ExportCsvButton({ filename, headers, rows, label = "Exportar" }: Props) {
  const [listo, setListo] = useState(false);

  const descargar = () => {
    const csv = [headers, ...rows].map((fila) => fila.map(celda).join(";")).join("\r\n");
    const blob = new Blob(["﻿" + csv], { type: "text/csv;charset=utf-8" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = `${filename}-${new Date().toISOString().slice(0, 10)}.csv`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
    setListo(true);
    setTimeout(() => setListo(false), 2500);
  };

  return (
    <button type="button" onClick={descargar} className="btn-outline h-10 text-[13px]">
      <Download className="size-4" />
      {listo ? "Descargado" : label}
    </button>
  );
}
