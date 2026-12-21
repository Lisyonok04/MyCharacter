import './onboarding.css';

export default function CategoryCard({ icon, title, xp = 0, selected, disabled, onToggle }) {
  return (
    <button
      type="button"
      className={`category-card${selected ? ' category-card--selected' : ''}`}
      disabled={disabled && !selected}
      aria-pressed={selected}
      onClick={onToggle}
    >
      <span className="category-card__icon" aria-hidden>{icon}</span>
      <span className="category-card__title">{title}</span>
      <span className="category-card__xp">{xp} XP</span>
      {selected && <span className="category-card__check" aria-hidden>✓</span>}
    </button>
  );
}