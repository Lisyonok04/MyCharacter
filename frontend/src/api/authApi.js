import { request, setToken, clearToken } from './http.js';

export async function register({ email, password, nickname }) {
  const data = await request('/auth/register', {
    method: 'POST',
    body: JSON.stringify({ email, password, nickname }),
  });
  setToken(data.token);
  return data;
}

export async function login({ email, password }) {
  const data = await request('/auth/login', {
    method: 'POST',
    body: JSON.stringify({ email, password }),
  });
  setToken(data.token);
  return data;
}

export function logout() {
  clearToken();
}