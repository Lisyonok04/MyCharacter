import { request } from './http.js';

export const sanctions = {
  DAY: 'Временный 24ч',
  WEEK: 'Временный 7 дней',
  MONTH: 'Временный 30 дней',
  PERMANENT: 'Перманентный бан',
  SHADOW: 'Исключение из лидерборда / Shadowban',
};

const time = value => new Date(value).toLocaleString('ru-RU', {
  dateStyle: 'short', timeStyle: 'short',
});

export async function fetchAdmin() {
  const data = await request('/admin');
  const quests = new Map(data.quests.map(q => [q.id, { ...q, stats: { STR: 0, INT: 0, WIL: 0 } }]));
  for (const reward of data.rewards) {
    quests.get(reward.quest_id).stats[reward.stat_code] = reward.stat_points_reward;
  }
  const players = new Map(data.players.map(p => [p.id, {
    ...p,
    status: !p.type ? 'ACTIVE' : p.type === 'SHADOW' ? 'SUSPICIOUS' : 'BANNED',
    ban_info: p.type && {
      type: sanctions[p.type], reason: p.reason, comment: p.comment,
      date: time(p.banned_at) + (p.expires_at ? ' — ' + time(p.expires_at) : ''),
    },
    selected_branches: [],
    stats: { STR: 1, INT: 1, WIL: 1 },
  }]));
  for (const stat of data.stats) {
    players.get(stat.player_id).stats[stat.stat_code] = stat.current_value;
  }
  for (const selection of data.selections) {
    players.get(selection.player_id).selected_branches.push(selection.branch_id);
  }
  return {
    quests: [...quests.values()],
    players: [...players.values()],
    branches: data.branches.map((b, i) => ({
      ...b, color: ['emerald', 'purple', 'amber', 'rose'][i % 4],
    })),
    auditLogs: data.auditLogs.map(l => ({ ...l, time: time(l.created_at), action: l.actor })),
    anticheatLogs: data.anticheatLogs.map(l => ({ ...l, checked_at: time(l.checked_at) })),
    activity: data.activity, config: data.config,
  };
}

export function changeAdmin(path, method, data) {
  return request('/admin/' + path, { method, body: JSON.stringify(data) });
}
