export default function QuestItem({ quest, completed, busy, error, onComplete }) {
  return (
    <li className={`quest-item${completed ? ' quest-item--done' : ''}`}>
      <span className="quest-item__icon" aria-hidden>{quest.icon ?? '📜'}</span>

      <div className="quest-item__body">
        <h3 className="quest-item__title">{quest.title}</h3>
        <span className="quest-item__meta">
          {quest.categoryTitle && (
            <span className="quest-item__category">{quest.categoryTitle}</span>
          )}
          <span className="quest-item__xp">+{quest.xpReward ?? 25} XP</span>
        </span>
        {error && <span className="quest-item__error">{error}</span>}
      </div>

      <button
        type="button"
        className="quest-item__btn"
        disabled={completed || busy}
        onClick={onComplete}
      >
        {completed ? 'Выполнено ✓' : busy ? 'Выполняем…' : 'Выполнить'}
      </button>
    </li>
  );
}