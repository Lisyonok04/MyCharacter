export default function QuestItem({ quest, completed, busy, blocked, error, onComplete, onQuestClick, id: itemId }) {
  const DIFFICULTY_LABELS = {
    1: 'Легко',
    2: 'Средне',
    3: 'Сложно',
    4: 'Очень сложно',
  };

  const statRewards = quest.stats ?? [];
  const hasStats = statRewards.length > 0;

  return (
    <li
      id={itemId || `quest-${quest.id}`}
      className={`quest-item${completed ? ' quest-item--done' : ''}`}
      onClick={onQuestClick}
    >
      <span className="quest-item__icon" aria-hidden>{quest.icon ?? '📜'}</span>

      <div className="quest-item__body">
        <div className="quest-item__header">
          <h3 className="quest-item__title">{quest.title}</h3>
          <span className={`quest-item__difficulty quest-item__difficulty--${quest.difficulty ?? 1}`}>
            {DIFFICULTY_LABELS[quest.difficulty ?? 1] ?? '—'}
          </span>
        </div>
        <span className="quest-item__meta">
          {quest.categoryTitle && (
            <span className="quest-item__category">{quest.categoryTitle}</span>
          )}
          <span className="quest-item__xp">+{quest.xpReward ?? 25} XP</span>
        </span>
        {quest.description && (
          <p className="quest-item__description">{quest.description}</p>
        )}
        {hasStats && (
          <div className="quest-item__stats">
            {statRewards.map((s) => (
              <span key={s.statCode} className="quest-item__stat">
                +{s.pointsReward} {s.statName}
              </span>
            ))}
          </div>
        )}
        {error && <span className="quest-item__error">{error}</span>}
      </div>

      <button
        type="button"
        className="quest-item__btn"
        disabled={completed || busy || blocked}
        onClick={(e) => {
          e.stopPropagation();
          onComplete();
        }}
      >
        {completed ? 'Выполнено ✓' : busy ? 'Выполняем…' : 'Выполнить'}
      </button>
    </li>
  );
}