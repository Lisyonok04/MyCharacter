import { useState } from 'react';
import CategoryCard from './CategoryCard.jsx';
import { submitCharacterCategories } from '../../api/characterApi.js';
import './onboarding.css';

const CATEGORIES = [
  { id: 'sport', title: 'Спорт', icon: '🏋️' },
  { id: 'languages', title: 'Языки', icon: '🗣️' },
  { id: 'science', title: 'Наука', icon: '🔬' },
  { id: 'cooking', title: 'Кулинария', icon: '🍽️' },
  { id: 'music', title: 'Музыка', icon: '🎹' },
  { id: 'coding', title: 'Кодинг', icon: '💻' },
];

const MAX_PATHS = 3;

export default function OnboardingScreen({ onCompleted }) {
  const [selected, setSelected] = useState([]);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState(null);

  const toggleCategory = (id) =>
    setSelected((prev) =>
      prev.includes(id)
        ? prev.filter((c) => c !== id)
        : prev.length < MAX_PATHS
          ? [...prev, id]
          : prev,
    );

  const handleSubmit = async () => {
    setSaving(true);
    setError(null);
    try {
      const character = await submitCharacterCategories(selected);
      onCompleted?.(character);
    } catch (e) {
      setError(e.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <section className="onboarding">
      <header className="onboarding__header">
        <span className="onboarding__castle" aria-hidden>🏰</span>
        <h1 className="onboarding__title">Выбери до 3 путей развития, путник</h1>
        <span className="onboarding__castle" aria-hidden>🏰</span>
      </header>

      <div className="onboarding__grid">
        {CATEGORIES.map((c) => (
          <CategoryCard
            key={c.id}
            {...c}
            selected={selected.includes(c.id)}
            disabled={selected.length >= MAX_PATHS}
            onToggle={() => toggleCategory(c.id)}
          />
        ))}
      </div>

      <footer className="onboarding__footer">
        <span className="onboarding__counter">
          Выбрано путей: {selected.length} / {MAX_PATHS}
        </span>
        {error && <span className="onboarding__error">{error}</span>}
        <button
          type="button"
          className="onboarding__submit"
          disabled={selected.length === 0 || saving}
          onClick={handleSubmit}
        >
          {saving ? 'Сохраняем…' : 'Начать путь'}
        </button>
      </footer>
    </section>
  );
}