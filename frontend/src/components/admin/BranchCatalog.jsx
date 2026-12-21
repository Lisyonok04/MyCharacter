import { ScrollText, Users, Plus, Edit3 } from 'lucide-react';

export default function BranchCatalog({ data, setBranchModal, handleToggleBranchActive }) {
  const { branches, quests, players } = data;
  return (
    <div className="space-y-5">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <p className="text-sm text-slate-400">
          Справочник направлений саморазвития. Игроки могут выбрать до 3-х активных сфер.
        </p>
        <button
          onClick={() => setBranchModal({ open: true, editing: null })}
          className="flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-sm font-semibold transition-colors shrink-0"
        >
          <Plus className="w-4 h-4" />
          Добавить сферу
        </button>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {branches.map((branch) => {
          const questsCount = quests.filter((q) => q.branch_id === branch.id).length;
          const playersCount = players.filter((p) =>
            p.selected_branches.includes(branch.id)
          ).length;

          return (
            <div
              key={branch.id}
              className={`bg-slate-900 border rounded-2xl p-5 flex flex-col justify-between gap-4 transition-all ${
                branch.is_active ? 'border-slate-800' : 'border-slate-800/50 opacity-65'
              }`}
            >
              <div className="space-y-2">
                <div className="flex items-center justify-between gap-2">
                  <span className="px-2.5 py-1 rounded-lg bg-slate-800 text-purple-300 font-mono text-xs font-bold">
                    {branch.code}
                  </span>
                  <button
                    onClick={() => handleToggleBranchActive(branch)}
                    className={`px-2.5 py-1 rounded-lg text-xs font-semibold transition-colors ${
                      branch.is_active
                        ? 'bg-emerald-500/15 text-emerald-400 border border-emerald-500/25'
                        : 'bg-slate-800 text-slate-400 border border-slate-700'
                    }`}
                  >
                    {branch.is_active ? 'Активна' : 'Скрыта'}
                  </button>
                </div>
                <h4 className="text-lg font-bold text-white">{branch.name}</h4>
                <p className="text-xs text-slate-400 leading-relaxed">
                  {branch.description}
                </p>
              </div>

              <div className="pt-3 border-t border-slate-800 flex items-center justify-between">
                <div className="flex items-center gap-4 text-xs text-slate-300">
                  <span className="flex items-center gap-1.5">
                    <ScrollText className="w-3.5 h-3.5 text-purple-400" />
                    {questsCount} квестов
                  </span>
                  <span className="flex items-center gap-1.5">
                    <Users className="w-3.5 h-3.5 text-emerald-400" />
                    {playersCount} игроков
                  </span>
                </div>
                <button
                  onClick={() => setBranchModal({ open: true, editing: branch })}
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs font-medium transition-colors"
                >
                  <Edit3 className="w-3.5 h-3.5" />
                  Изменить
                </button>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
