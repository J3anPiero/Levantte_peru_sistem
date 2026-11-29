"use client";

import { useState } from "react";
import { Bell, Menu, Search, X } from "lucide-react";

const PENDIENTE = "Se activa al conectar el panel con la API (fase 2).";
import { Logo } from "@/components/ui/logo";
import { AdminNav } from "./admin-nav";

function Brand() {
  return <Logo size="sm" subtitle="PANEL ADMIN" className="px-2.5 py-1.5" />;
}

export function AdminShell({ children }: { children: React.ReactNode }) {
  const [open, setOpen] = useState(false);
  return (
    <div className="flex min-h-screen bg-mist">
      <aside className="sticky top-0 hidden h-screen w-60 shrink-0 flex-col overflow-y-auto bg-black px-3 pt-[18px] pb-6 lg:flex">
        <div className="pb-3">
          <Brand />
        </div>
        <AdminNav />
      </aside>

      {open && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <div className="flex w-[280px] max-w-[85vw] animate-slide-right flex-col overflow-y-auto bg-black px-3 pt-3 pb-6">
            <div className="flex items-center justify-between pb-3">
              <Brand />
              <button type="button" aria-label="Cerrar menú" onClick={() => setOpen(false)} className="flex size-11 cursor-pointer items-center justify-center text-white transition-colors hover:text-brand">
                <X className="size-6" />
              </button>
            </div>
            <AdminNav onNavigate={() => setOpen(false)} />
          </div>
          <button type="button" aria-label="Cerrar menú" onClick={() => setOpen(false)} className="flex-1 cursor-pointer animate-fade-in bg-black/70" />
        </div>
      )}

      <div className="flex min-w-0 flex-1 flex-col">
        <div className="sticky top-0 z-30 flex flex-wrap items-center gap-3 border-b border-line bg-white/95 px-4 py-3 backdrop-blur sm:px-7">
          <button type="button" aria-label="Abrir menú" onClick={() => setOpen(true)} className="flex size-10 cursor-pointer items-center justify-center rounded-[10px] border border-line transition-colors hover:border-brand lg:hidden">
            <Menu className="size-5" />
          </button>
          {/* El buscador y la campana se quedan a la vista para que se sepa
              dónde van, pero deshabilitados y diciendo por qué: antes se podía
              escribir y pulsar sin que pasara nada, y eso se lee como un panel
              roto en vez de como un panel a medio construir. */}
          <form className="flex h-[42px] min-w-0 flex-[1_1_280px] items-center gap-2.5 rounded-[10px] border border-line bg-mist px-3.5 opacity-60" title={PENDIENTE}>
            <Search className="size-[18px] shrink-0 text-muted" />
            <label htmlFor="admin-q" className="sr-only">Buscar</label>
            <input
              id="admin-q"
              type="search"
              disabled
              placeholder="Buscar pedido, producto, código o cliente"
              className="min-w-0 flex-1 cursor-not-allowed border-0 bg-transparent text-sm focus:outline-none"
            />
          </form>
          <span className="rounded-full bg-warn-soft px-2.5 py-1.5 text-xs font-semibold text-warn">Datos de demostración</span>
          <button
            type="button"
            aria-label="Notificaciones"
            disabled
            aria-disabled="true"
            title={PENDIENTE}
            className="relative flex size-[42px] cursor-not-allowed items-center justify-center rounded-[10px] border border-line bg-white opacity-60"
          >
            <Bell className="size-[18px]" />
          </button>
          <div className="flex items-center gap-2.5">
            <span className="flex size-[38px] items-center justify-center rounded-full bg-black text-[13px] font-bold text-white">AD</span>
            <span className="hidden flex-col leading-tight sm:flex">
              <span className="text-[13px] font-semibold">Administrador</span>
              <span className="text-xs text-muted">Rol: Administrador general</span>
            </span>
          </div>
        </div>
        <main className="page-enter flex flex-1 flex-col gap-5 px-4 py-6 sm:px-7">{children}</main>
      </div>
    </div>
  );
}
