import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import App from './App.jsx'

import { initializeSession } from './api/authApi.js'

const root = createRoot(document.getElementById('root'))
initializeSession().then(() => root.render(
  <StrictMode>
    <App />
  </StrictMode>,
)).catch(() => root.render(
  <p role="alert">Не удалось открыть страницу входа. <button onClick={() => location.reload()}>Повторить</button></p>
))
