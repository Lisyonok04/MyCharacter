const API_BASE =
  (import.meta.env && import.meta.env.VITE_API_BASE_URL) ||
  'http://localhost:8080/api/v1';

async function request(path, options = {}) {
  const response = await fetch(`${API_BASE}${path}`, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  });
  if (!response.ok) {
    const body = await response.json().catch(() => null);
    throw new Error(body?.message || `Ошибка API: ${response.status}`);
  }
  return response.status === 204 ? null : response.json();
}

export function fetchCharacter(characterId) {
  return request(`/character/${characterId}`);
}

export function submitCharacterCategories(categories) {
  return request('/character/categories', {
    method: 'POST',
    body: JSON.stringify({ categories }),
  });
}

export function completeQuest(questId) {
  return request(`/quests/${questId}/complete`, { method: 'POST' });
}