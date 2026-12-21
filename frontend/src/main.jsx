import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import { initializeSession } from './api/authApi.js'

const root = createRoot(document.getElementById('root'))
initializeSession().then(async () => {
  const { default: App } = location.pathname === '/admin'
    ? await import('./components/admin/AdminPanel.jsx')
    : await import('./App.jsx');
  root.render(
    <StrictMode>
      <App />
    </StrictMode>,
  );
}).catch(() => root.render(
  <p role="alert">Не удалось открыть страницу входа. <button onClick={() => location.reload()}>Повторить</button></p>
))
