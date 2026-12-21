import { useEffect, useState } from 'react';
import CategoryCard from './CategoryCard.jsx';
import { fetchBranches, submitCharacterCategories } from '../../api/characterApi.js';
import './onboarding.css';

const MAX_PATHS = 3;

export default function OnboardingScreen({ characterId, welcomeName, onCompleted }) {
  const [categories, setCategories] = useState([]);
  const [selected, setSelected] = useState([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    let active = true;
    fetchBranches()
      .then((branches) => {
        if (!active) return;
        const mapped = (branches ?? []).map((b) => ({
          // branchId — числовой id ветки, его принимает POST /character/categories.
          branchId: b.id,
          // frontendId — стабильный ключ для разметки (sport, coding, ...).
          uiKey: b.frontendId || b.code?.toLowerCase() || String(b.id),
          title: b.name,
          icon: b.icon || '📜',
          xp: b.branchXp ?? 0,
          selected: Boolean(b.selected),
        }));
        setCategories(mapped);
        setSelected(mapped.filter((b) => b.selected).slice(0, MAX_PATHS).map((b) => b.branchId));
      })
      .catch((e) => setError(`Не удалось загрузить пути развития: ${e.message}`))
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [characterId]);

  const toggleCategory = (branchId) =>
    setSelected((prev) =>
      prev.includes(branchId)
        ? prev.filter((id) => id !== branchId)
        : prev.length < MAX_PATHS
          ? [...prev, branchId]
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
        <div className="onboarding__intro">
          {welcomeName && <p>Добро пожаловать, {welcomeName}!</p>}
          <h1 className="onboarding__title">Выбери до 3 путей развития</h1>
        </div>
        <span className="onboarding__castle" aria-hidden>🏰</span>
      </header>

      {loading && <div className="onboarding__state">Загружаем пути развития…</div>}

      <div className="onboarding__grid">
        {categories.map((c) => (
          <CategoryCard
            key={c.uiKey}
            {...c}
            selected={selected.includes(c.branchId)}
            disabled={selected.length >= MAX_PATHS}
            onToggle={() => toggleCategory(c.branchId)}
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
          disabled={selected.length === 0 || saving || loading}
          onClick={handleSubmit}
        >
          {saving ? 'Сохраняем…' : 'Начать путь'}
        </button>
      </footer>
    </section>
  );
}
