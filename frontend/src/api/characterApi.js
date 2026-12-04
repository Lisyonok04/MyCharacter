import { request } from './http.js';

export function fetchMe() {
  return request('/character/me');
}

export function fetchCharacter(characterId) {
  return request(`/character/${characterId}`);
}

export function fetchBranches(playerId = 1) {
  return request(`/character/branches?playerId=${playerId}`);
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

// Сброс демо-состояния (только для презентаций)
export function resetDemo() {
  return request('/dev/reset', { method: 'POST' });
}
