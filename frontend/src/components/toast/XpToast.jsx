import { createContext, useCallback, useContext, useMemo, useRef, useState } from 'react';
import './toast.css';

const ToastContext = createContext(null);

export function useXpToast() {
  return useContext(ToastContext);
}

export function XpToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);
  const idRef = useRef(0);

  const showXp = useCallback((amount, label = '') => {
    const id = ++idRef.current;
    setToasts((prev) => [...prev, { id, amount, label }]);
    setTimeout(() => setToasts((prev) => prev.filter((t) => t.id !== id)), 2600);
  }, []);

  const value = useMemo(() => ({ showXp }), [showXp]);

  return (
    <ToastContext.Provider value={value}>
      {children}
      <div className="xp-toast-stack" aria-live="polite">
        {toasts.map((t) => (
          <div key={t.id} className="xp-toast">
            <span aria-hidden>✨</span>
            <span className="xp-toast__amount">+{t.amount} XP</span>
            {t.label && <span className="xp-toast__label">{t.label}</span>}
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
}