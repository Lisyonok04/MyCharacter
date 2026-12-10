import { createContext, useContext } from 'react';

export const ToastContext = createContext(null);

export function useXpToast() {
  return useContext(ToastContext);
}

