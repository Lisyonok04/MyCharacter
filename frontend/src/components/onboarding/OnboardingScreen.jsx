import { useEffect, useState } from 'react';
import CategoryCard from './CategoryCard.jsx';
import { fetchBranches, submitCharacterCategories } from '../../api/characterApi.js';
import './onboarding.css';

const FALLBACK_CATEGORIES = [
  { id: 'sport', title: 'Спорт и здоровье', icon: '🏋️', xp: 0 },
  { id: 'languages', title: 'Иностранные языки', icon: '🗣️', xp: 0 },
  { id: 'science', title: 'Наука', icon: '🔬', xp: 0 },
  { id: 'cooking', title: 'Кулинария', icon: '🍽️', xp: 0 },
  { id: 'music', title: 'Музыка', icon: '🎹', xp: 0 },
  { id: 'coding', title: 'Программирование и наука', icon: '💻', xp: 0 },
];

const MAX_PATHS = 3;

export default function OnboardingScreen({ onCompleted }) {
  const [categories, setCategories] = useState(FALLBACK_CATEGORIES);
  const [selected, setSelected] = useState([]);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    let active = true;
    fetchBranches(1)
      .then((branches) => {
        if (!active || !Array.isArray(branches) || branches.length === 0) return;
        const mapped = branches.map((b) => ({
          id: b.frontendId || b.code?.toLowerCase(),
          title: b.name,
          icon: b.icon || '📜',
          xp: b.branchXp ?? 0,
          selected: Boolean(b.selected),
        }));
        setCategories(mapped);
        const preselected = mapped.filter((b) => b.selected).slice(0, MAX_PATHS).map((b) => b.id);
        if (preselected.length > 0) {
          setSelected(preselected);
        }
      })
      .catch(() => {
        // Fallback to default categories if branches endpoint is unavailable
      });
    return () => {
      active = false;
    };
  }, []);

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
      const character = await submitCharacterCategories(selected, 1);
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
        {categories.map((c) => (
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