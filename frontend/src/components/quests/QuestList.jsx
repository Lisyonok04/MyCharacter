import { useState } from 'react';
import QuestItem from './QuestItem.jsx';
import { completeQuest } from '../../api/characterApi.js';
import { useXpToast } from '../toast/useXpToast.js';
import './quests.css';

export default function QuestList({ quests = [], onQuestDone }) {
  const { showXp } = useXpToast();
  const [completedIds, setCompletedIds] = useState(() => new Set());
  const [busyId, setBusyId] = useState(null);
  const [errors, setErrors] = useState({});
  const [activeTab, setActiveTab] = useState('active'); // 'active' | 'completed'

  const isQuestCompleted = (quest) => Boolean(quest.completed || completedIds.has(quest.id));
  const activeQuests = quests.filter((q) => !isQuestCompleted(q));
  const completedQuests = quests.filter((q) => isQuestCompleted(q));
  const completedCount = completedQuests.length;

  const groupByCategory = (items) => {
    return items.reduce((acc, q) => {
      const key = q.categoryTitle ?? 'Без категории';
      if (!acc[key]) acc[key] = [];
      acc[key].push(q);
      return acc;
    }, {});
  };

  const activeByCategory = groupByCategory(activeQuests);
  const completedByCategory = groupByCategory(completedQuests);
  const activeCategories = Object.keys(activeByCategory).sort((a, b) => a.localeCompare(b));
  const completedCategories = Object.keys(completedByCategory).sort((a, b) => a.localeCompare(b));

  const handleComplete = async (quest) => {
    if (busyId !== null) return;
    setBusyId(quest.id);
    setErrors((prev) => ({ ...prev, [quest.id]: null }));
    try {
      const res = await completeQuest(quest.id);
      const earned = res.xpEarned;
      setCompletedIds((prev) => new Set(prev).add(quest.id));
      showXp(earned, quest.categoryTitle ?? '');
      onQuestDone?.(quest, earned);
    } catch (e) {
      setErrors((prev) => ({ ...prev, [quest.id]: e.message }));
    } finally {
      setBusyId(null);
    }
  };

  const scrollToQuest = (questId) => {
    const el = document.getElementById(`quest-${questId}`);
    if (el) el.scrollIntoView({ behavior: 'smooth', block: 'center' });
  };

  const renderCategorySection = (category, items) => (
    <div key={category} className="quest-category">
      <h3 className="quest-category__title">{category}</h3>
      <ul className="quest-list__items">
        {items.map((q) => (
          <QuestItem
            key={q.id}
            id={`quest-${q.id}`}
            quest={q}
            completed={isQuestCompleted(q)}
            busy={busyId === q.id}
            blocked={busyId !== null}
            error={errors[q.id]}
            onComplete={() => handleComplete(q)}
            onQuestClick={() => scrollToQuest(q.id)}
          />
        ))}
      </ul>
    </div>
  );

  return (
    <section className="quest-list" id="quests">
      <header className="quest-list__header">
        <h2 className="quest-list__title">Задания путника</h2>
        <div className="quest-list__tabs">
          <button
            type="button"
            className={`quest-list__tab${activeTab === 'active' ? ' quest-list__tab--active' : ''}`}
            onClick={() => setActiveTab('active')}
          >
            Активные {activeQuests.length > 0 ? `(${activeQuests.length})` : ''}
          </button>
          <button
            type="button"
            className={`quest-list__tab${activeTab === 'completed' ? ' quest-list__tab--active' : ''}`}
            onClick={() => setActiveTab('completed')}
          >
            Выполнено {completedQuests.length > 0 ? `(${completedQuests.length})` : ''}
          </button>
        </div>
        <span className="quest-list__counter">
          Всего: {quests.length} · Выполнено: {completedCount}
        </span>
      </header>

      {quests.length === 0 ? (
        <p className="quest-list__empty">Пока нет заданий — загляни позже, путник.</p>
      ) : activeTab === 'active' ? (
        activeCategories.length === 0 ? (
          <p className="quest-list__empty">Нет активных заданий — все выполнено!</p>
        ) : (
          <>
            {activeCategories.map((category) => (
              renderCategorySection(category, activeByCategory[category])
            ))}
          </>
        )
      ) : (
        completedCategories.length === 0 ? (
          <p className="quest-list__empty">Пока нет выполненных заданий.</p>
        ) : (
          <>
            {completedCategories.map((category) => (
              renderCategorySection(category, completedByCategory[category])
            ))}
          </>
        )
      )}
    </section>
  );
}