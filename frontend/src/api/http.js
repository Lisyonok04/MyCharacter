import { session } from './authApi.js';

const apiBase = import.meta.env.VITE_API_BASE_URL || '/api/v1';

export async function request(path, options = {}) {
  try {
    await session.updateToken(30);
  } catch {
    await session.login();
    throw new Error('Войдите снова');
  }
  const headers = { ...options.headers, Authorization: `Bearer ${session.token}` };
  if (options.body) headers['Content-Type'] = 'application/json';
  const response = await fetch(`${apiBase}${path}`, { ...options, headers });
  if (!response.ok) {
    const body = await response.json().catch(() => null);
    const error = new Error(body?.message || `Ошибка API: ${response.status}`);
    error.status = response.status;
    throw error;
  }
  return response.status === 204 ? null : response.json();
}
