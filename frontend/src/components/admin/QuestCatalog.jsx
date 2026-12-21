import { useState, useMemo } from 'react';
import { Plus, Search, Edit3, Trash2, Zap, GitBranch } from 'lucide-react';

export default function QuestCatalog({ data, setQuestModal, setDeleteQuestModal }) {
  const { quests, branches } = data;
  // ФИЛЬТРЫ РАЗДЕЛОВ

  // Фильтры квестов
  const [questSearch, setQuestSearch] = useState('');
  const [questBranchFilter, setQuestBranchFilter] = useState('ALL');
  const [questDiffFilter, setQuestDiffFilter] = useState('ALL');
  const [questTypeFilter, setQuestTypeFilter] = useState('ALL');

  const branchMap = useMemo(() => {
    const map = {};
    branches.forEach((b) => {
      map[b.id] = b;
    });
    return map;
  }, [branches]);

  const filteredQuests = useMemo(() => {
    return quests.filter((q) => {
      const matchSearch =
        q.title.toLowerCase().includes(questSearch.toLowerCase()) ||
        q.description.toLowerCase().includes(questSearch.toLowerCase());
      const matchBranch =
        questBranchFilter === 'ALL' || String(q.branch_id) === String(questBranchFilter);
      const matchDiff =
        questDiffFilter === 'ALL' || String(q.difficulty) === String(questDiffFilter);
      const matchType =
        questTypeFilter === 'ALL' ||
        (questTypeFilter === 'DAILY' && q.is_daily) ||
        (questTypeFilter === 'ONCE' && !q.is_daily);
      return matchSearch && matchBranch && matchDiff && matchType;
    });
  }, [quests, questSearch, questBranchFilter, questDiffFilter, questTypeFilter]);

  return (
    <div className="space-y-5">
      {/* Панель фильтров и кнопка создания */}
      <div className="bg-slate-900 border border-slate-800 rounded-2xl p-4 flex flex-col xl:flex-row gap-3 items-stretch xl:items-center justify-between">
        <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-3 flex-1 min-w-0">
          <div className="relative flex-1">
            <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
            <input
              type="text"
              value={questSearch}
              onChange={(e) => setQuestSearch(e.target.value)}
              placeholder="Поиск задания…"
              className="w-full bg-slate-950 border border-slate-800 rounded-xl pl-10 pr-4 py-2.5 text-sm text-white placeholder-slate-500 focus:outline-none focus:border-purple-500"
            />
          </div>
          <select
            value={questBranchFilter}
            onChange={(e) => setQuestBranchFilter(e.target.value)}
            className="bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2.5 text-sm text-slate-200 focus:outline-none focus:border-purple-500"
          >
            <option value="ALL">Все ветки</option>
            {branches.map((b) => (
              <option key={b.id} value={b.id}>
                {b.code} — {b.name}
              </option>
            ))}
          </select>
          <select
            value={questDiffFilter}
            onChange={(e) => setQuestDiffFilter(e.target.value)}
            className="bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2.5 text-sm text-slate-200 focus:outline-none focus:border-purple-500"
          >
            <option value="ALL">Любая сложность</option>
            {[1, 2, 3, 4, 5].map((d) => (
              <option key={d} value={d}>
                Сложность {d} ★
              </option>
            ))}
          </select>
          <select
            value={questTypeFilter}
            onChange={(e) => setQuestTypeFilter(e.target.value)}
            className="bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2.5 text-sm text-slate-200 focus:outline-none focus:border-purple-500"
          >
            <option value="ALL">Все типы</option>
            <option value="DAILY">Ежедневные</option>
            <option value="ONCE">Разовые</option>
          </select>
        </div>

        <button
          onClick={() => setQuestModal({ open: true, editing: null })}
          className="flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-sm font-semibold transition-colors shrink-0"
        >
          <Plus className="w-4 h-4" />
          Создать задание
        </button>
      </div>

      {/* Список квестов */}
      <div className="grid grid-cols-1 gap-3">
        {filteredQuests.length === 0 ? (
          <div className="bg-slate-900 border border-slate-800 rounded-2xl p-10 text-center text-slate-400">
            Задания по выбранным фильтрам не найдены.
          </div>
        ) : (
          filteredQuests.map((quest) => {
            const branch = branchMap[quest.branch_id];
            const parentQuest = quests.find((q) => q.id === quest.parent_quest_id);
            return (
              <div
                key={quest.id}
                className="bg-slate-900 border border-slate-800 hover:border-slate-700 rounded-2xl p-4 sm:p-5 transition-all flex flex-col md:flex-row md:items-center justify-between gap-4"
              >
                <div className="space-y-2 flex-1 min-w-0">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="px-2.5 py-0.5 rounded-lg text-[11px] font-bold bg-purple-500/15 text-purple-300 border border-purple-500/25">
                      {branch ? branch.code : 'UNKNOWN'}
                    </span>
                    <span
                      className={`px-2.5 py-0.5 rounded-lg text-[11px] font-semibold ${
                        quest.is_daily
                          ? 'bg-emerald-500/15 text-emerald-300 border border-emerald-500/25'
                          : 'bg-amber-500/15 text-amber-300 border border-amber-500/25'
                      }`}
                    >
                      {quest.is_daily ? 'Ежедневный' : 'Разовый'}
                    </span>
                    <span className="text-xs text-amber-400 font-medium">
                      {'★'.repeat(quest.difficulty)}
                      <span className="text-slate-600">
                        {'★'.repeat(5 - quest.difficulty)}
                      </span>
                    </span>
                    {parentQuest && (
                      <span className="inline-flex items-center gap-1 text-[11px] text-slate-400 bg-slate-800/80 px-2 py-0.5 rounded-md">
                        <GitBranch className="w-3 h-3 text-purple-400" />
                        После: {parentQuest.title}
                      </span>
                    )}
                  </div>

                  <h4 className="text-base font-bold text-white">{quest.title}</h4>
                  <p className="text-xs text-slate-400">{quest.description}</p>

                  {/* Награды XP и статы */}
                  <div className="flex flex-wrap items-center gap-2 pt-1">
                    <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-emerald-500/10 text-emerald-400 text-xs font-bold border border-emerald-500/20">
                      <Zap className="w-3.5 h-3.5" />+{quest.base_xp} XP
                    </span>
                    {quest.stats.STR > 0 && (
                      <span className="px-2 py-1 rounded-lg bg-rose-500/10 text-rose-300 text-xs font-semibold border border-rose-500/20">
                        STR +{quest.stats.STR}
                      </span>
                    )}
                    {quest.stats.INT > 0 && (
                      <span className="px-2 py-1 rounded-lg bg-purple-500/10 text-purple-300 text-xs font-semibold border border-purple-500/20">
                        INT +{quest.stats.INT}
                      </span>
                    )}
                    {quest.stats.WIL > 0 && (
                      <span className="px-2 py-1 rounded-lg bg-amber-500/10 text-amber-300 text-xs font-semibold border border-amber-500/20">
                        WIL +{quest.stats.WIL}
                      </span>
                    )}
                  </div>
                </div>

                {/* Кнопки действий */}
                <div className="flex items-center gap-2 shrink-0">
                  <button
                    onClick={() => setQuestModal({ open: true, editing: quest })}
                    className="flex items-center gap-1.5 px-3 py-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs font-medium transition-colors"
                  >
                    <Edit3 className="w-3.5 h-3.5" />
                    Редактировать
                  </button>
                  <button
                    onClick={() => setDeleteQuestModal({ open: true, quest })}
                    className="flex items-center gap-1.5 px-3 py-2 rounded-xl bg-rose-500/10 hover:bg-rose-500/20 text-rose-400 border border-rose-500/20 text-xs font-medium transition-colors"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                    Удалить
                  </button>
                </div>
              </div>
            );
          })
        )}
      </div>
    </div>
  );
}
