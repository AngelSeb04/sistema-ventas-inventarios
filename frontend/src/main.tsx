import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { ConnectionPage } from './features/health/ConnectionPage'
import './index.css'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ConnectionPage />
  </StrictMode>,
)
