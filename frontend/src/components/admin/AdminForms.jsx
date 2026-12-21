import { useState, useEffect } from 'react';
import { X } from 'lucide-react';
import { sanctions } from '../../api/adminApi.js';

export function ModalWrapper({ title, onClose, children }) {
  useEffect(() => {
    const escape = e => { if (e.key === 'Escape') onClose(); };
    document.addEventListener('keydown', escape);
    return () => document.removeEventListener('keydown', escape);
  }, [onClose]);
  return (
    <div role="dialog" aria-modal="true" aria-label={title} className="fixed inset-0 z-50 bg-black/70 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="bg-slate-900 border border-slate-800 rounded-2xl w-full max-w-lg max-h-[90vh] flex flex-col shadow-2xl">
        <div className="px-6 py-4 border-b border-slate-800 flex items-center justify-between">
          <h3 className="text-base font-bold text-white">{title}</h3>
          <button
            aria-label="Закрыть" onClick={onClose}
            className="p-1.5 rounded-lg text-slate-400 hover:text-white hover:bg-slate-800"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
        <div className="p-6 overflow-y-auto">{children}</div>
      </div>
    </div>
  );
}

export function QuestFormModal({ editing, branches, quests, onClose, onSave }) {
  const [form, setForm] = useState(
    editing
      ? { ...editing }
      : {
          title: '',
          description: '',
          branch_id: branches[0]?.id || 1,
          parent_quest_id: null,
          difficulty: 2,
          base_xp: 40,
          is_daily: true,
          stats: { STR: 1, INT: 0, WIL: 1 }
        }
  );

  const handleSubmit = (e) => {
    e.preventDefault();
    if (!form.title.trim()) return;
    onSave({
      ...form,
      branch_id: Number(form.branch_id),
      parent_quest_id: form.parent_quest_id ? Number(form.parent_quest_id) : null,
      difficulty: Number(form.difficulty),
      base_xp: Number(form.base_xp)
    });
  };

  return (
    <ModalWrapper
      title={editing ? 'Редактировать задание' : 'Создать новое задание'}
      onClose={onClose}
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label className="block text-xs font-medium text-slate-300 mb-1">Название (title)</label>
          <input
            type="text"
            required
            maxLength={255} value={form.title}
            onChange={(e) => setForm({ ...form, title: e.target.value })}
            placeholder="Например: Утренняя пробежка 3 км"
            className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2.5 text-sm text-white focus:outline-none focus:border-purple-500"
          />
        </div>

        <div>
          <label className="block text-xs font-medium text-slate-300 mb-1">Описание</label>
          <textarea
            rows={2}
            maxLength={5000} value={form.description}
            onChange={(e) => setForm({ ...form, description: e.target.value })}
            placeholder="Условия выполнения квеста..."
            className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2 text-sm text-white focus:outline-none focus:border-purple-500"
          />
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1">Ветка развития</label>
            <select
              value={form.branch_id}
              onChange={(e) => setForm({ ...form, branch_id: Number(e.target.value) })}
              className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2.5 text-sm text-white focus:outline-none focus:border-purple-500"
            >
              {branches.map((b) => (
                <option key={b.id} value={b.id}>
                  {b.name}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1">
              Родительский квест (дерево навыков)
            </label>
            <select
              value={form.parent_quest_id || ''}
              onChange={(e) =>
                setForm({
                  ...form,
                  parent_quest_id: e.target.value ? Number(e.target.value) : null
                })
              }
              className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2.5 text-sm text-white focus:outline-none focus:border-purple-500"
            >
              <option value="">Корневой квест (без родителя)</option>
              {quests
                .filter((q) => !editing || q.id !== editing.id)
                .map((q) => (
                  <option key={q.id} value={q.id}>
                    {q.title}
                  </option>
                ))}
            </select>
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1">
              Сложность (1–5)
            </label>
            <input
              type="number" required
              min={1}
              max={5}
              value={form.difficulty}
              onChange={(e) => setForm({ ...form, difficulty: Number(e.target.value) })}
              className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2 text-sm text-white focus:outline-none focus:border-purple-500"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1">
              Базовый опыт (base_xp)
            </label>
            <input
              type="number" required
              min={5}
              max={500}
              value={form.base_xp}
              onChange={(e) => setForm({ ...form, base_xp: Number(e.target.value) })}
              className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2 text-sm text-white focus:outline-none focus:border-purple-500"
            />
          </div>
        </div>

        <label className="flex items-center gap-2.5 text-sm text-slate-200 cursor-pointer">
          <input
            type="checkbox"
            checked={form.is_daily}
            onChange={(e) => setForm({ ...form, is_daily: e.target.checked })}
            className="w-4 h-4 rounded accent-emerald-500"
          />
          Ежедневное задание (is_daily)
        </label>

        {/* Настройка RPG-характеристик */}
        <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-3.5 space-y-2.5">
          <p className="text-xs font-semibold text-slate-300">
            Начисляемые RPG-характеристики (mc.quest_stats)
          </p>
          <div className="grid grid-cols-3 gap-3">
            {[
              { key: 'STR', label: 'STR (Сила)', color: 'text-rose-400' },
              { key: 'INT', label: 'INT (Интеллект)', color: 'text-purple-400' },
              { key: 'WIL', label: 'WIL (Воля)', color: 'text-amber-400' }
            ].map((st) => (
              <div key={st.key}>
                <label className={`block text-[11px] font-semibold mb-1 ${st.color}`}>
                  {st.label}
                </label>
                <input
                  type="number" required
                  min={0}
                  max={20}
                  value={form.stats[st.key]}
                  onChange={(e) =>
                    setForm({
                      ...form,
                      stats: { ...form.stats, [st.key]: Number(e.target.value) }
                    })
                  }
                  className="w-full bg-slate-900 border border-slate-800 rounded-lg px-2.5 py-1.5 text-sm text-white focus:outline-none focus:border-purple-500"
                />
              </div>
            ))}
          </div>
        </div>

        <div className="flex justify-end gap-3 pt-2">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-sm text-slate-200 font-medium"
          >
            Отмена
          </button>
          <button
            type="submit"
            className="px-4 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-sm text-white font-semibold"
          >
            {editing ? 'Сохранить изменения' : 'Создать задание'}
          </button>
        </div>
      </form>
    </ModalWrapper>
  );
}

export function PlayerEditModal({ player, branches, onClose, onSave }) {
  const [form, setForm] = useState(player);

  const handleSubmit = (e) => {
    e.preventDefault();
    onSave(form);
  };

  return (
    <ModalWrapper title={`Профиль игрока: ${player.nickname}`} onClose={onClose}>
      <form onSubmit={handleSubmit} className="space-y-4">
        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1">Уровень</label>
            <input
              type="number" required
              min={1}
              value={form.level}
              onChange={(e) => setForm({ ...form, level: Number(e.target.value) })}
              className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2 text-sm text-white"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1">Общий XP</label>
            <input
              type="number" required
              min={0}
              value={form.total_xp}
              onChange={(e) => setForm({ ...form, total_xp: Number(e.target.value) })}
              className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2 text-sm text-white"
            />
          </div>
        </div>

        <div>
          <label className="block text-xs font-medium text-slate-300 mb-1">
            Текущий стрик (дней)
          </label>
          <div className="flex gap-2">
            <input
              type="number" required
              min={0}
              value={form.current_streak}
              onChange={(e) => setForm({ ...form, current_streak: Number(e.target.value) })}
              className="flex-1 bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2 text-sm text-white"
            />
            <button
              type="button"
              onClick={() => setForm({ ...form, current_streak: 0 })}
              className="px-3 py-2 rounded-xl bg-rose-500/15 text-rose-400 text-xs font-semibold hover:bg-rose-500/25"
            >
              Сбросить
            </button>
          </div>
        </div>

        <div className="grid grid-cols-3 gap-3">
          {['STR', 'INT', 'WIL'].map((k) => (
            <div key={k}>
              <label className="block text-xs font-medium text-slate-400 mb-1">{k}</label>
              <input
                type="number" required
                min={1}
                value={form.stats[k]}
                onChange={(e) =>
                  setForm({ ...form, stats: { ...form.stats, [k]: Number(e.target.value) } })
                }
                className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-sm text-white"
              />
            </div>
          ))}
        </div>

        <div>
          <p className="text-xs font-medium text-slate-300 mb-2">Выбранные ветки развития:</p>
          <div className="flex flex-wrap gap-2">
            {branches.map((b) => {
              const selected = form.selected_branches.includes(b.id);
              if (!selected && !b.is_active) return null;
              return (
                <button
                  key={b.id}
                  type="button"
                  onClick={() => {
                    if (selected) {
                      setForm({
                        ...form,
                        selected_branches: form.selected_branches.filter((id) => id !== b.id)
                      });
                    } else if (form.selected_branches.length < 3) {
                      setForm({
                        ...form,
                        selected_branches: [...form.selected_branches, b.id]
                      });
                    }
                  }}
                  className={`px-3 py-1.5 rounded-lg text-xs font-medium border transition-colors ${
                    selected
                      ? 'bg-purple-600/25 border-purple-500 text-purple-200'
                      : 'bg-slate-950 border-slate-800 text-slate-400'
                  }`}
                >
                  {b.name}
                </button>
              );
            })}
          </div>
        </div>

        <label className="flex items-center gap-2.5 text-sm text-slate-200 cursor-pointer pt-1">
          <input
            type="checkbox"
            checked={form.excluded_from_leaderboard}
            onChange={(e) =>
              setForm({ ...form, excluded_from_leaderboard: e.target.checked })
            }
            className="w-4 h-4 rounded accent-amber-500"
          />
          Исключить игрока из публичного рейтинга
        </label>

        <div className="flex justify-end gap-3 pt-2">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-sm text-slate-200 font-medium"
          >
            Отмена
          </button>
          <button
            type="submit"
            className="px-4 py-2 rounded-xl bg-purple-600 hover:bg-purple-500 text-sm text-white font-semibold"
          >
            Сохранить профиль
          </button>
        </div>
      </form>
    </ModalWrapper>
  );
}

export function BanPlayerModal({ player, presetReason, onClose, onApply }) {
  const [type, setType] = useState('WEEK');
  const [reason, setReason] = useState(presetReason || 'Накрутка кликов / Auto-clicker');
  const [comment, setComment] = useState('');

  const handleSubmit = (e) => {
    e.preventDefault();
    onApply({ type, reason, comment });
  };

  return (
    <ModalWrapper title={`Блокировка игрока: ${player.nickname}`} onClose={onClose}>
      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label className="block text-xs font-medium text-slate-300 mb-1">Тип блокировки</label>
          <select
            value={type}
            onChange={(e) => setType(e.target.value)}
            className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2.5 text-sm text-white focus:outline-none focus:border-rose-500"
          >
            {Object.entries(sanctions).map(([id, label]) => <option key={id} value={id}>{label}</option>)}
          </select>
        </div>

        <div>
          <label className="block text-xs font-medium text-slate-300 mb-1">Причина</label>
          <select
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2.5 text-sm text-white focus:outline-none focus:border-rose-500"
          >
            <option>Накрутка кликов / Auto-clicker</option>
            <option>Обход суточного лимита XP</option>
            <option>Оскорбительный никнейм</option>
            <option>Другое</option>
          </select>
        </div>

        <div>
          <label className="block text-xs font-medium text-slate-300 mb-1">
            Комментарий администратора
          </label>
          <textarea
            rows={3}
            maxLength={2000} value={comment}
            onChange={(e) => setComment(e.target.value)}
            placeholder="Укажите детали инцидента для журнала аудита..."
            className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2 text-sm text-white focus:outline-none focus:border-rose-500"
          />
        </div>

        <div className="flex justify-end gap-3 pt-2">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-sm text-slate-200 font-medium"
          >
            Отмена
          </button>
          <button
            type="submit"
            className="px-4 py-2 rounded-xl bg-rose-600 hover:bg-rose-500 text-sm text-white font-semibold"
          >
            Применить санкцию
          </button>
        </div>
      </form>
    </ModalWrapper>
  );
}

export function BranchFormModal({ editing, onClose, onSave }) {
  const [form, setForm] = useState(
    editing
      ? { code: editing.code, name: editing.name, description: editing.description }
      : { code: '', name: '', description: '' }
  );

  const handleSubmit = (e) => {
    e.preventDefault();
    if (!form.code.trim() || !form.name.trim()) return;
    onSave(form);
  };

  return (
    <ModalWrapper
      title={editing ? 'Редактировать сферу развития' : 'Новая сфера развития'}
      onClose={onClose}
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label className="block text-xs font-medium text-slate-300 mb-1">
            Системный код (code)
          </label>
          <input
            type="text"
            required
            maxLength={32} pattern="[A-Z][A-Z0-9_]{0,31}" title="Латинские буквы, цифры и подчёркивание"
            value={form.code}
            onChange={(e) => setForm({ ...form, code: e.target.value.toUpperCase() })}
            placeholder="Например: CREATIVITY"
            className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2.5 text-sm font-mono text-white focus:outline-none focus:border-purple-500"
          />
        </div>

        <div>
          <label className="block text-xs font-medium text-slate-300 mb-1">Название сферы</label>
          <input
            type="text"
            required
            maxLength={64} value={form.name}
            onChange={(e) => setForm({ ...form, name: e.target.value })}
            placeholder="Например: Творчество и хобби"
            className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2.5 text-sm text-white focus:outline-none focus:border-purple-500"
          />
        </div>

        <div>
          <label className="block text-xs font-medium text-slate-300 mb-1">Описание</label>
          <textarea
            rows={3}
            maxLength={5000} value={form.description}
            onChange={(e) => setForm({ ...form, description: e.target.value })}
            placeholder="Какие навыки и привычки развивает эта ветка..."
            className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2 text-sm text-white focus:outline-none focus:border-purple-500"
          />
        </div>

        <div className="flex justify-end gap-3 pt-2">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-sm text-slate-200 font-medium"
          >
            Отмена
          </button>
          <button
            type="submit"
            className="px-4 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-sm text-white font-semibold"
          >
            {editing ? 'Сохранить' : 'Создать сферу'}
          </button>
        </div>
      </form>
    </ModalWrapper>
  );
}
