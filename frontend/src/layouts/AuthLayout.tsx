import type { PropsWithChildren } from 'react'
import warehouseImage from '../assets/login-warehouse.jpg'
import { Brand } from '../components/Brand'

export function AuthLayout({ children }: PropsWithChildren) {
  return (
    <main className="login-layout">
      <div className="login-content">
        <div className="login-brand"><Brand /></div>
        <div className="login-form-slot">{children}</div>
      </div>
      <aside className="login-visual" aria-label="Sobre el sistema">
        <img src={warehouseImage} alt="" fetchPriority="high" />
        <div className="login-caption">
          <div className="mb-5 h-0.5 w-9 rounded-full bg-teal-400" aria-hidden="true" />
          <h2>Control comercial<br />en un solo lugar.</h2>
          <p>Gestiona tu catálogo, registra ventas y mantén al día las existencias de tu negocio.</p>
        </div>
      </aside>
    </main>
  )
}
