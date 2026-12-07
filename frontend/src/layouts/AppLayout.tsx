import { useEffect, useRef, useState } from 'react'
import { LogOut, Menu, UserRound, X } from 'lucide-react'
import { matchPath, NavLink, Outlet, useLocation } from 'react-router'
import { ApiError } from '../api/client'
import { modules } from '../app/modules'
import { Brand } from '../components/Brand'
import { Button } from '../components/ui/Button'
import { Feedback } from '../components/ui/Feedback'
import { useAuth } from '../features/auth/auth-context'
import type { Role, SessionIdentity } from '../features/auth/session-api'

function Sidebar({ role, close }: { role: Role; close?: () => void }) {
  return (
    <div className="sidebar">
      <div className="flex items-center justify-between gap-2 border-b border-white/10 px-5 py-5">
        <Brand inverse />
        {close && (
          <button type="button" className="sidebar-close" onClick={close} aria-label="Cerrar navegación" title="Cerrar navegación">
            <X size={20} aria-hidden="true" />
          </button>
        )}
      </div>
      <nav className="grid gap-1 px-3.5 py-5" aria-label="Navegación principal">
        {modules.filter(module => module.roles.includes(role)).map(({ path, title, icon: Icon }) => (
          <NavLink
            className={({ isActive }) => `sidebar-link ${isActive ? 'sidebar-link-current' : ''}`}
            key={path} to={path} end onClick={close}
          >
            <Icon size={18} strokeWidth={1.8} aria-hidden="true" /> {title}
          </NavLink>
        ))}
      </nav>
    </div>
  )
}

export function AppLayout({ identity }: { identity: SessionIdentity }) {
  const { pathname } = useLocation()
  const { signOut } = useAuth()
  const drawer = useRef<HTMLDialogElement>(null)
  const main = useRef<HTMLElement>(null)
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState<string>()
  const current = modules.find(module => module.roles.includes(identity.role) && matchPath(module.path, pathname))

  useEffect(() => {
    window.scrollTo(0, 0)
    main.current?.focus({ preventScroll: true })
  }, [pathname])

  useEffect(() => {
    const desktop = window.matchMedia('(min-width: 64rem)')
    const closeOnDesktop = () => { if (desktop.matches) drawer.current?.close() }
    desktop.addEventListener('change', closeOnDesktop)
    return () => desktop.removeEventListener('change', closeOnDesktop)
  }, [])

  async function closeSession() {
    setBusy(true)
    setMessage(undefined)
    try {
      await signOut()
    } catch (error) {
      setMessage(error instanceof ApiError ? error.message : 'No se pudo cerrar sesión. Inténtalo de nuevo.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="app-layout">
      <a className="skip-link" href="#workspace-content">Saltar al contenido</a>
      <aside className="desktop-sidebar"><Sidebar role={identity.role} /></aside>
      <dialog
        ref={drawer} id="mobile-navigation" className="navigation-drawer" aria-label="Menú principal"
        onClick={event => { if (event.target === event.currentTarget) drawer.current?.close() }}
      >
        <Sidebar role={identity.role} close={() => drawer.current?.close()} />
      </dialog>
      <div className="app-shell min-w-0">
        <header className="topbar">
          <div className="flex min-w-0 items-center gap-2 sm:gap-3">
            <button
              className="button button-secondary menu-trigger"
              type="button" aria-label="Abrir navegación" title="Abrir navegación" aria-haspopup="dialog" aria-controls="mobile-navigation"
              onClick={() => drawer.current?.showModal()}
            >
              <Menu size={20} aria-hidden="true" />
            </button>
            <p className="truncate text-sm font-semibold text-ink">{current?.title ?? 'Ventas e Inventarios'}</p>
          </div>
          <div className="flex min-w-0 items-center gap-2 sm:gap-4">
            <span className="hidden size-9 shrink-0 place-items-center rounded-full bg-teal-50 text-teal-800 sm:grid">
              <UserRound size={17} aria-hidden="true" />
            </span>
            <div className="min-w-0 leading-tight">
              <p className="max-w-40 truncate text-sm font-semibold text-ink">{identity.username}</p>
              <p className="mt-1 text-[0.7rem] font-medium tracking-wide text-slate-600">{identity.role}</p>
            </div>
            <Button
              className="logout-button shrink-0" variant="secondary" busy={busy}
              aria-label={busy ? 'Cerrando sesión' : 'Cerrar sesión'} title="Cerrar sesión" onClick={() => { void closeSession() }}
            >
              {!busy && <LogOut size={17} aria-hidden="true" />}
              <span className="hidden md:inline">{busy ? 'Cerrando sesión…' : 'Cerrar sesión'}</span>
            </Button>
          </div>
        </header>
        <main id="workspace-content" className="workspace" tabIndex={-1} ref={main}>
          {message && <div className="mb-5"><Feedback message={message} /></div>}
          <Outlet />
        </main>
      </div>
    </div>
  )
}
