import { request } from './http.js';

export function fetchMe() {
  return request('/character/me');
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

// Сброс демо-состояния (только для презентаций)
export function resetDemo() {
  return request('/dev/reset', { method: 'POST' });
}
