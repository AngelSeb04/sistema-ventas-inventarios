import { Navigate, Route, Routes, useLocation } from 'react-router'
import { Button } from '../components/ui/Button'
import { Feedback, LoadingStatus } from '../components/ui/Feedback'
import { LoginPage } from '../features/auth/LoginPage'
import { useAuth } from '../features/auth/auth-context'
import { CatalogPage } from '../features/catalog/CatalogPage'
import { DashboardPage } from '../features/dashboard/DashboardPage'
import { AppLayout } from '../layouts/AppLayout'
import { AuthLayout } from '../layouts/AuthLayout'
import { WorkspaceNotice, WorkspacePage } from '../pages/WorkspacePage'
import { dashboardPath, modules, productsPath } from './modules'

export function AppRoutes() {
  const { session, retrySession } = useAuth()
  const location = useLocation()

  if (session.status === 'checking') {
    return <AuthLayout><LoadingStatus label="Comprobando sesión…" /></AuthLayout>
  }

  if (session.status === 'unavailable') {
    return (
      <AuthLayout>
        <section aria-labelledby="session-title">
          <h1 id="session-title" className="page-title">No se pudo conectar</h1>
          <div className="mt-5"><Feedback message={session.message} /></div>
          <Button variant="secondary" className="mt-5" onClick={retrySession}>Volver a intentar</Button>
        </section>
      </AuthLayout>
    )
  }

  if (session.status === 'anonymous') {
    if (location.pathname === '/login') return <LoginPage reason={session.reason} />
    const from = session.reason === 'closed' ? undefined : location.pathname
    return <Navigate to="/login" replace state={{ from, search: location.search }} />
  }

  const { identity } = session
  const from: unknown = location.state?.from
  const allowedPath = modules.find(module => module.path === from && module.roles.includes(identity.role))?.path
  const search: unknown = location.state?.search
  const afterLogin = { pathname: allowedPath ?? dashboardPath, search: allowedPath && typeof search === 'string' && search.startsWith('?') ? search : '' }

  return (
    <Routes>
      <Route path="/" element={<Navigate to={dashboardPath} replace />} />
      <Route path="/login" element={<Navigate to={afterLogin} replace />} />
      <Route element={<AppLayout identity={identity} />}>
        {modules.map(module => {
          const description = identity.role === 'VENDEDOR'
            ? module.sellerDescription ?? module.description
            : module.description
          const page = module.path === dashboardPath
            ? <DashboardPage key={`${identity.id}:${identity.role}`} role={identity.role} />
            : module.path === productsPath
              ? <CatalogPage key={`${identity.id}:${identity.role}`} role={identity.role} />
              : <WorkspacePage title={module.title} icon={module.icon} description={description} />
          return (
            <Route
              key={module.path} path={module.path}
              element={module.roles.includes(identity.role) ? page : <WorkspaceNotice forbidden />}
            />
          )
        })}
        <Route path="*" element={<WorkspaceNotice />} />
      </Route>
    </Routes>
  )
}
