import { session } from './authApi.js';

const apiBase = import.meta.env.VITE_API_BASE_URL || '/api/v1';
const pendingKey = () => 'pending-operation:' + session.subject;
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));
const networkFailure = error => error instanceof TypeError || error.name === 'TimeoutError';

async function send(path, options = {}) {
  try {
    await session.updateToken(30);
  } catch {
    await session.login();
    throw new Error('Войдите снова');
  }
  const headers = { ...options.headers, Authorization: `Bearer ${session.token}` };
  if (options.body) headers['Content-Type'] = 'application/json';
  return fetch(`${apiBase}${path}`, { ...options, headers, signal: AbortSignal.timeout(15000) });
}

async function result(response) {
  if (!response.ok) {
    const body = await response.json().catch(() => null);
    const error = new Error(body?.message || `Ошибка API: ${response.status}`);
    error.status = response.status;
    throw error;
  }
  return response.status === 204 ? null : response.json();
}

async function waitForOperation(id) {
  const key = pendingKey();
  let delay = 250;
  const deadline = Date.now() + 11 * 60_000;
  while (Date.now() < deadline) {
    await sleep(delay);
    delay = Math.min(delay * 2, 3000);
    let response;
    try {
      response = await send('/operations/' + encodeURIComponent(id));
    } catch (error) {
      if (networkFailure(error)) continue;
      throw error;
    }
    if ([202, 502, 504].includes(response.status)) continue;
    // Nginx can throttle the poll itself. A JSON 429 is the final anticheat decision.
    if (response.status === 429 && !response.headers.get('content-type')?.includes('json')) continue;
    if (sessionStorage.getItem(key) === id) sessionStorage.removeItem(key);
    return result(response);
  }
  throw new Error('Команда ещё обрабатывается. Обновите страницу для проверки результата.');
}

export async function resumePending() {
  const id = sessionStorage.getItem(pendingKey());
  if (id) await waitForOperation(id);
}

export async function request(path, options = {}) {
  if (options.method !== 'POST' || path.startsWith('/admin/')) return result(await send(path, options));
  const command = { ...options, headers: { 'Idempotency-Key': crypto.randomUUID(), ...options.headers } };
  let response;
  try {
    response = await send(path, command);
  } catch (error) {
    if (!networkFailure(error)) throw error;
  }
  if (!response || [502, 504].includes(response.status)) {
    await sleep(500);
    response = await send(path, command);
  }
  if (response.status !== 202) return result(response);
  const { operationId } = await response.json();
  sessionStorage.setItem(pendingKey(), operationId);
  return waitForOperation(operationId);
}
