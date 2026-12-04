import { useCallback, useEffect, useState } from 'react';
import { fetchCharacter } from '../../api/characterApi.js';
import XpProgressBar from './XpProgressBar.jsx';
import QuestList from '../quests/QuestList.jsx';
import './dashboard.css';

const STAT_LABELS = [
  ['health', 'Здоровье'],
  ['intellect', 'Интеллект'],
  ['strength', 'Сила'],
  ['charisma', 'Харизма'],
];

const NAV_ICONS = [
  { icon: '🏰', label: 'Главная' },
  { icon: '🌳', label: 'Древо навыков' },
  { icon: '🏅', label: 'Достижения' },
  { icon: '🕸️', label: 'Характеристики' },
];

export default function Dashboard({ characterId, onOpenQuests }) {
  const [character, setCharacter] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

 /* useEffect(() => {
    let alive = true;
    setLoading(true);
    fetchCharacter(characterId)
      .then((data) => alive && setCharacter(data))
      .catch((e) => alive && setError(e.message))
      .finally(() => alive && setLoading(false));
    return () => { alive = false; };
  }, [characterId]);
*/

  const load = useCallback(() => {
    setLoading(true);
    setError(null);
    fetchCharacter(characterId)
      .then((data) => setCharacter(data))
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  }, [characterId]);

  useEffect(() => {
    load();
  }, [load]);

  if (loading) return <div className="dashboard__state">Загружаем путника…</div>;
  if (error) return <div className="dashboard__state dashboard__state--error">Ошибка: {error}</div>;

  const stats = character.stats ?? {};
  const quests = character.quests ?? [];
  const xpToNext = character.xpToNextLevel ?? 1000;

  return (
    <div className="dashboard">
      <aside className="dashboard__sidebar">
        {NAV_ICONS.map((n, i) => (
          <button
            key={n.label}
            type="button"
            title={n.label}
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
            <h1 className="dashboard__nickname">{character.nickname}</h1>
            <span className="dashboard__level">Уровень {character.level}</span>
            <div className="dashboard__level-row">
              <XpProgressBar xp={character.xp ?? 0} xpToNext={xpToNext} />
              <span className="dashboard__next-level">Уровень {character.level + 1}</span>
            </div>
          </div>
        </header>

        <section className="dashboard__stats">
          {STAT_LABELS.map(([key, label]) => (
            <div key={key} className="stat-pill">
              <span className="stat-pill__label">{label}</span>
              <span className="stat-pill__value">{stats[key] ?? 0}</span>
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
        <QuestList quests={quests} onQuestDone={load} />
      </main>
    </div>
  );
}