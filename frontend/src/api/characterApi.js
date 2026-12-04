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

export function fetchBranches(playerId = 1) {
  return request(`/character/branches?playerId=${playerId}`);
}

export async function fetchCharacter(characterId) {
  const [profile, quests] = await Promise.all([
    request(`/character/${characterId}`),
    request(`/character/${characterId}/quests`).catch(() => null),
  ]);

  return {
    ...profile,
    xp: profile.totalXp ?? profile.xp ?? 0,
    xpToNextLevel: profile.nextLevelXp ?? profile.xpToNextLevel ?? 1000,
    quests: Array.isArray(quests) ? quests : (profile.quests ?? []),
  };
}

export function submitCharacterCategories(categories, playerId = 1) {
  return request('/character/categories', {
    method: 'POST',
    body: JSON.stringify({ categories, playerId }),
  });
}

export function completeQuest(questId, playerId = 1) {
  return request(`/quests/${questId}/complete`, {
    method: 'POST',
    body: JSON.stringify({ playerId }),
  });
}