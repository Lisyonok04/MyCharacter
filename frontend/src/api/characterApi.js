import { request } from './http.js';

// GET /api/v1/character/me — персонаж текущего пользователя (для маршрутизации)
export function fetchMe() {
  return request('/character/me');
}

// GET /api/v1/character/{id} — персонаж для дашборда
export function fetchCharacter(characterId) {
  return request(`/character/${characterId}`);
}

// POST /api/v1/character/categories — сохранение выбранных путей
export function submitCharacterCategories(categories) {
  return request('/character/categories', {
    method: 'POST',
    body: JSON.stringify({ categories }),
  });
}

// POST /api/v1/quests/{questId}/complete — выполнение задания
export function completeQuest(questId) {
  return request(`/quests/${questId}/complete`, { method: 'POST' });
}

// POST /api/v1/dev/reset — сброс демо-состояния (только для мока, для презентаций)
export function resetDemo() {
  return request('/dev/reset', { method: 'POST' });
}