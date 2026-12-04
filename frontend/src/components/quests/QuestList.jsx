import { useState } from 'react';
import QuestItem from './QuestItem.jsx';
import { completeQuest } from '../../api/characterApi.js';
import { useXpToast } from '../toast/XpToast.jsx';
import './quests.css';

export default function QuestList({ quests = [], onQuestDone }) {
  const { showXp } = useXpToast();
  const [completedIds, setCompletedIds] = useState(
    () => new Set(quests.filter((q) => q.completed).map((q) => q.id)),
  );
  const [busyId, setBusyId] = useState(null);
  const [errors, setErrors] = useState({});

  const handleComplete = async (quest) => {
    setBusyId(quest.id);
    setErrors((prev) => ({ ...prev, [quest.id]: null }));
    try {
      const res = await completeQuest(quest.id);
      const earned = res?.xpEarned ?? quest.xpReward ?? 25;
      setCompletedIds((prev) => new Set(prev).add(quest.id));
      showXp(earned, quest.categoryTitle ?? '');
      onQuestDone?.(quest, earned);
    } catch (e) {
      setErrors((prev) => ({ ...prev, [quest.id]: e.message }));
    } finally {
      setBusyId(null);
    }
  };

  return (
    <section className="quest-list" id="quests">
      <header className="quest-list__header">
        <h2 className="quest-list__title">Задания путника</h2>
        <span className="quest-list__counter">
          Выполнено: {completedIds.size} / {quests.length}
        </span>
      </header>

      {quests.length === 0 ? (
        <p className="quest-list__empty">Пока нет заданий — загляни позже, путник.</p>
      ) : (
        <ul className="quest-list__items">
          {quests.map((q) => (
            <QuestItem
              key={q.id}
              quest={q}
              completed={completedIds.has(q.id)}
              busy={busyId === q.id}
              error={errors[q.id]}
              onComplete={() => handleComplete(q)}
            />
          ))}
        </ul>
      )}
    </section>
  );
}