import { useCallback, useEffect, useState } from 'react';
import { fetchCharacter, fetchCharacterQuests } from '../../api/characterApi.js';
import XpProgressBar from './XpProgressBar.jsx';
import QuestList from '../quests/QuestList.jsx';
import './dashboard.css';

const FALLBACK_STAT_LABELS = [
  ['health', 'Здоровье'],
  ['intellect', 'Интеллект'],
  ['strength', 'Сила'],
  ['charisma', 'Харизма'],
];

const NAV_ICONS = [
  { id: 'home', icon: '🏰', label: 'Главная' },
  { id: 'paths', icon: '🌳', label: 'Выбор путей' },
  { id: 'quests', icon: '🏅', label: 'Задания' },
  { id: 'stats', icon: '🕸️', label: 'Характеристики' },
];

export default function Dashboard({ characterId, onChangePaths }) {
  const [character, setCharacter] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const load = useCallback(() => {
    setLoading(true);
    setError(null);
    // Профиль и задания — два разных эндпоинта бэкенда, склеиваем в один объект вьюы.
    Promise.all([fetchCharacter(characterId), fetchCharacterQuests(characterId)])
      .then(([profile, quests]) => setCharacter({ ...profile, quests }))
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  }, [characterId]);

  useEffect(() => {
    load();
  }, [load]);

  if (loading) return <div className="dashboard__state">Загружаем путника…</div>;
  if (error) return <div className="dashboard__state dashboard__state--error">Ошибка: {error}</div>;

  const rawStats = character.stats;
  const statItems = Array.isArray(rawStats)
    ? rawStats.map((s) => ({
        key: s.statCode,
        label: s.statName,
        value: s.currentValue ?? 0,
        xp: s.currentXp ?? 0,
      }))
    : FALLBACK_STAT_LABELS.map(([key, label]) => ({
        key,
        label,
        value: rawStats?.[key] ?? 0,
        xp: 0,
      }));

  const statXpToNext = 100;

  const quests = character.quests ?? [];
  // Бэкенд отдаёт уже посчитанные поля прогресса: xpIntoLevel / xpForNextLevel.
  const currentXp = character.xpIntoLevel ?? character.xp ?? character.totalXp ?? 0;
  const xpToNext = character.xpForNextLevel ?? character.xpToNextLevel ?? character.nextLevelXp ?? 1000;

  const handleNavClick = (id) => {
    if (id === 'paths' && onChangePaths) {
      onChangePaths();
    } else if (id === 'quests') {
      document.getElementById('quests')?.scrollIntoView({ behavior: 'smooth' });
    } else if (id === 'stats') {
      document.getElementById('stats')?.scrollIntoView({ behavior: 'smooth' });
    }
  };

  return (
    <div className="dashboard">
      <aside className="dashboard__sidebar">
        {NAV_ICONS.map((n, i) => (
          <button
            key={n.label}
            type="button"
            title={n.label}
            onClick={() => handleNavClick(n.id)}
            className={`dashboard__nav-btn${i === 0 ? ' dashboard__nav-btn--active' : ''}`}
          >
            {n.icon}
          </button>
        ))}
      </aside>

      <main className="dashboard__main">
        <header className="dashboard__header">
          <div className="dashboard__avatar" aria-hidden />
          <div className="dashboard__identity">
            <h1 className="dashboard__nickname">
              {character.nickname}
              {character.characterName ? ` · ${character.characterName}` : ''}
            </h1>
            <span className="dashboard__level">
              Уровень {character.level}
              {character.currentStreak != null ? ` · Стрик: ${character.currentStreak} дн.` : ''}
            </span>
            <div className="dashboard__level-row">
              <XpProgressBar xp={currentXp} xpToNext={xpToNext} />
              <span className="dashboard__next-level">
                {currentXp} / {xpToNext} XP (Ур. {character.level + 1})
              </span>
            </div>
          </div>
        </header>

        <section className="dashboard__stats" id="stats">
          {statItems.map((stat) => (
            <div key={stat.key} className="stat-card">
              <div className="stat-card__header">
                <span className="stat-card__label">{stat.label}</span>
                <span className="stat-card__value">{stat.value}</span>
              </div>
              <div className="stat-card__xp">
                <span className="stat-card__xp-label">XP {stat.xp} / {statXpToNext}</span>
                <div className="xp-bar stat-xp-bar">
                  <div
                    className="xp-bar__fill"
                    style={{
                      width: `${Math.min(100, Math.round((stat.xp / statXpToNext) * 100))}%`,
                    }}
                  />
                </div>
              </div>
            </div>
          ))}
        </section>

        <section className="dashboard__quests">
          {quests.slice(0, 3).map((q) => (
            <article key={q.id} className="quest-preview">
              <h3>{q.title}</h3>
              <span className="quest-preview__icon" aria-hidden>{q.icon ?? '📜'}</span>
              <button
                type="button"
                className="quest-preview__link"
                onClick={() => document.getElementById('quests')?.scrollIntoView({ behavior: 'smooth' })}
              >
                Перейти к заданию раздела {q.categoryTitle ?? ''}
                <span aria-hidden>→</span>
              </button>
            </article>
          ))}
        </section>
        <QuestList characterId={characterId} quests={quests} onQuestDone={load} />
      </main>
    </div>
  );
}