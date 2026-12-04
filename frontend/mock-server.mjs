import { createServer } from 'node:http';
import { readFileSync, writeFileSync, existsSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const STATE_FILE = join(dirname(fileURLToPath(import.meta.url)), 'mock-state.json');
const DEFAULT_STATE = { user: null, categories: [], completedIds: [], xp: 650, level: 5 };

let state = loadState();

function loadState() {
  try {
    if (existsSync(STATE_FILE)) return { ...DEFAULT_STATE, ...JSON.parse(readFileSync(STATE_FILE, 'utf8')) };
  } catch { /* файл побит — стартуем начисто */ }
  return { ...DEFAULT_STATE };
}
function saveState() {
  writeFileSync(STATE_FILE, JSON.stringify(state, null, 2));
}

const CATEGORY_TITLES = {
  sport: 'Спорт', languages: 'Языки', science: 'Наука',
  cooking: 'Кулинария', music: 'Музыка', coding: 'Кодинг',
};
const QUEST_TEMPLATES = {
  sport: { title: 'Успей прокачать свою силу до конца дня', icon: '🏋️' },
  languages: { title: 'Выучи 10 новых слов до конца дня', icon: '🗣️' },
  science: { title: 'Успей поднять свой интеллект со дна до конца дня', icon: '📚' },
  cooking: { title: 'Успей прокачать свои способности в отравлении до конца дня', icon: '🍽️' },
  music: { title: 'Разучи новую гамму, чтобы бесить соседей, до конца дня', icon: '🎹' },
  coding: { title: 'Взломай парочку сайтов до конца дня', icon: '💻' },
};

function buildCharacter() {
  return {
    id: '1',
    nickname: state.user?.nickname || 'Путник',
    level: state.level,
    xp: state.xp,
    xpToNextLevel: 1000,
    stats: { health: 1000, intellect: 1000, strength: 1000, charisma: 1000 },
    categories: state.categories,
    quests: state.categories.map((cat) => ({
      id: `q-${cat}`,
      title: QUEST_TEMPLATES[cat]?.title ?? `Задание направления «${cat}»`,
      icon: QUEST_TEMPLATES[cat]?.icon ?? '📜',
      categoryTitle: CATEGORY_TITLES[cat] ?? cat,
      xpReward: 25,
      completed: state.completedIds.includes(`q-${cat}`),
    })),
  };
}

const json = (res, code, body) => {
  res.writeHead(code, {
    'Content-Type': 'application/json',
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Headers': 'Content-Type, Authorization',
    'Access-Control-Allow-Methods': 'GET,POST,OPTIONS',
  });
  res.end(body ? JSON.stringify(body) : undefined);
};
const readBody = (req) => new Promise((resolve) => {
  let raw = '';
  req.on('data', (c) => (raw += c));
  req.on('end', () => resolve(raw ? JSON.parse(raw) : {}));
});
const isAuthed = (req) => (req.headers.authorization || '').startsWith('Bearer ');

createServer(async (req, res) => {
  if (req.method === 'OPTIONS') return json(res, 204);
  const url = req.url;

//Пока что только для демонстрации сохранения пользователя и его прогресса (потом удалю, когда будет сервер нормальный)
  if (req.method === 'POST' && url === '/api/v1/auth/register') {
    const body = await readBody(req);
    state = {
      ...DEFAULT_STATE,
      user: { id: 'u1', email: body.email, nickname: body.nickname || 'Крутой никнейм' },
    };
    saveState();
    return json(res, 200, { token: 'demo-token', user: state.user });
  }
  if (req.method === 'POST' && url === '/api/v1/auth/login') {
    const body = await readBody(req);
    if (!state.user || state.user.email !== body.email)
      return json(res, 401, { message: 'Неверная почта или пароль' });
    return json(res, 200, { token: 'demo-token', user: state.user });
  }

  if (req.method === 'POST' && url === '/api/v1/dev/reset') {
    state = { ...DEFAULT_STATE };
    saveState();
    return json(res, 200, { message: 'Демо сброшено' });
  }

  if (!isAuthed(req)) return json(res, 401, { message: 'Нет токена' });

  if (req.method === 'GET' && url.startsWith('/api/v1/character/'))
    return json(res, 200, buildCharacter()); // и /me, и /{id}
  if (req.method === 'POST' && url === '/api/v1/character/categories') {
    const body = await readBody(req);
    state.categories = Array.isArray(body.categories) ? body.categories.slice(0, 3) : [];
    state.completedIds = []; // новые пути — новые задания
    saveState();
    console.log('POST categories:', JSON.stringify(body));
    return json(res, 200, buildCharacter());
  }
  if (req.method === 'POST' && url.startsWith('/api/v1/quests/') && url.endsWith('/complete')) {
    const questId = url.split('/')[4];
    if (state.completedIds.includes(questId)) return json(res, 409, { message: 'Задание уже выполнено' });
    state.completedIds.push(questId);
    state.xp += 25;
    if (state.xp >= 1000) { state.xp -= 1000; state.level += 1; }
    saveState();
    console.log('POST complete:', questId);
    return json(res, 200, { xpEarned: 25 });
  }
  json(res, 404, { message: 'Not found' });
}).listen(8080, () => console.log('Мок-API v3: http://localhost:8080'));