import { request } from './http.js';

export function fetchMe() {
  return request('/character/me');
}

export function fetchCharacter(characterId) {
  return request(`/character/${characterId}`);
}

export function fetchCharacterQuests(characterId) {
  return request(`/character/${characterId}/quests`);
}

export function fetchBranches(playerId) {
  const query = playerId ? `?playerId=${playerId}` : '';
  return request(`/character/branches${query}`);
}

// branchIds — числовые id веток из /character/branches (не frontendId)
export async function submitCharacterCategories(branchIds, playerId) {
  await request('/character/categories', {
    method: 'POST',
    body: JSON.stringify({ playerId, branchIds }),
  });
  // Бэкенд отвечает только список выбранных веток, профиль перечитываем отдельно.
  return fetchMe();
}

export function completeQuest(questId, playerId) {
  return request(`/quests/${questId}/complete`, {
    method: 'POST',
    body: JSON.stringify({ playerId }),
  });
}

// Сброс демо-состояния (для презентаций)
export function resetDemo() {
  return request('/dev/reset', { method: 'POST' });
}
