import { request, resumePending } from './http.js';

// React StrictMode can restart the effect before the first registration completes.
let opening;
export function openMyCharacter() {
  opening ??= loadProfile().finally(() => { opening = null; });
  return opening;
}

async function loadProfile() {
  await resumePending();
  try {
    return await fetchMe();
  } catch (error) {
    if (error.status !== 404 || error.message !== 'PLAYER_NOT_CREATED') throw error;
  }
  return request('/character/me', { method: 'POST' });
}

function fetchMe() {
  return request('/character/me');
}

export function fetchCharacter(characterId) {
  return request(`/character/${characterId}`);
}

export function fetchCharacterQuests(characterId) {
  return request(`/character/${characterId}/quests`);
}

export function fetchBranches() {
  return request('/character/branches');
}

// branchIds — числовые id веток из /character/branches (не frontendId)
export async function submitCharacterCategories(branchIds) {
  await request('/character/categories', {
    method: 'POST',
    body: JSON.stringify({ branchIds }),
  });
  // Бэкенд отвечает только список выбранных веток, профиль перечитываем отдельно.
  return fetchMe();
}

export function completeQuest(questId) {
  return request(`/quests/${questId}/complete`, {
    method: 'POST',
  });
}
