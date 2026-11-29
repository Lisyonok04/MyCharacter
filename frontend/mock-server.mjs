import { createServer } from 'node:http';

const character = {
  id: '1',
  nickname: 'Крутой никнейм',
  level: 5,
  xp: 650,
  xpToNextLevel: 1000,
  stats: { health: 1000, intellect: 1000, strength: 1000, charisma: 1000 },
  quests: [
    { id: 'q1', title: 'Успей прокачать свою силу до конца дня', icon: '🏋️', categoryTitle: 'Спорт', xpReward: 25, completed: false },
    { id: 'q2', title: 'Успей прокачать свой интеллект до конца дня', icon: '📚', categoryTitle: 'Наука', xpReward: 25, completed: false },
    { id: 'q3', title: 'Успей прокачать свою харизму до конца дня', icon: '🍽️', categoryTitle: 'Кулинария', xpReward: 25, completed: false },
  ],
};

const json = (res, code, body) => {
  res.writeHead(code, {
    'Content-Type': 'application/json',
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Headers': 'Content-Type',
    'Access-Control-Allow-Methods': 'GET,POST,OPTIONS',
  });
  res.end(body ? JSON.stringify(body) : undefined);
};

createServer((req, res) => {
  if (req.method === 'OPTIONS') return json(res, 204);
  if (req.method === 'GET' && req.url.startsWith('/api/v1/character/'))
    return json(res, 200, character);
  if (req.method === 'POST' && req.url === '/api/v1/character/categories') {
    let raw = '';
    req.on('data', (c) => (raw += c));
    req.on('end', () => { console.log('POST categories:', raw); json(res, 200, character); });
    return;
  }
  if (req.method === 'POST' && req.url.startsWith('/api/v1/quests/') && req.url.endsWith('/complete')) {
    const questId = req.url.split('/')[4];
    const quest = character.quests.find((q) => q.id === questId);
    if (!quest || quest.completed) return json(res, 409, { message: 'Задание уже выполнено' });
    quest.completed = true;
    character.xp += quest.xpReward;
    if (character.xp >= character.xpToNextLevel) {
      character.xp -= character.xpToNextLevel;
      character.level += 1;
    }
    return json(res, 200, { xpEarned: quest.xpReward });
  }
  json(res, 404, { message: 'Not found' });
}).listen(8080, () => console.log('Мок-API: http://localhost:8080'));