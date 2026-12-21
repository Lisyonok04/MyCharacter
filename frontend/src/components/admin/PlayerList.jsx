import { useState, useMemo } from 'react';
import { Search, Ban, Flame, Sliders, Unlock } from 'lucide-react';

export default function PlayerList({ data, setPlayerEditModal, handleUnbanPlayer, setBanModal }) {
  const { players } = data;
  // Фильтры игроков
  const [playerSearch, setPlayerSearch] = useState('');
  const [playerStatusFilter, setPlayerStatusFilter] = useState('ALL');

  const filteredPlayers = useMemo(() => {
    return players.filter((p) => {
      const q = playerSearch.toLowerCase();
      const matchSearch =
        p.nickname.toLowerCase().includes(q) ||
        p.email.toLowerCase().includes(q) ||
        p.character_name.toLowerCase().includes(q);
      const matchStatus = playerStatusFilter === 'ALL' || p.status === playerStatusFilter;
      return matchSearch && matchStatus;
    });
  }, [players, playerSearch, playerStatusFilter]);

  return (
    <div className="space-y-5">
      {/* Фильтры и поиск */}
      <div className="bg-slate-900 border border-slate-800 rounded-2xl p-4 flex flex-col sm:flex-row gap-3 justify-between">
        <div className="relative flex-1">
          <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={playerSearch}
            onChange={(e) => setPlayerSearch(e.target.value)}
            placeholder="Поиск по никнейму, email или имени персонажа..."
            className="w-full bg-slate-950 border border-slate-800 rounded-xl pl-10 pr-4 py-2.5 text-sm text-white placeholder-slate-500 focus:outline-none focus:border-purple-500"
          />
        </div>
        <div className="flex flex-wrap gap-2">
          {[
            { id: 'ALL', label: 'Все' },
            { id: 'ACTIVE', label: 'Активные' },
            { id: 'SUSPICIOUS', label: 'Под подозрением' },
            { id: 'BANNED', label: 'Забаненные' }
          ].map((f) => (
            <button
              key={f.id}
              onClick={() => setPlayerStatusFilter(f.id)}
              className={`px-3.5 py-2 rounded-xl text-xs font-semibold transition-colors ${
                playerStatusFilter === f.id
                  ? 'bg-purple-600 text-white'
                  : 'bg-slate-950 text-slate-400 border border-slate-800 hover:text-white'
              }`}
            >
              {f.label}
            </button>
          ))}
        </div>
      </div>

      {/* Таблица / карточки игроков */}
      <div className="space-y-3">
        {!filteredPlayers.length && <p className="text-sm text-slate-400">Игроки не найдены</p>}
        {filteredPlayers.map((player) => (
          <div
            key={player.id}
            className={`bg-slate-900 border rounded-2xl p-4 sm:p-5 transition-all ${
              player.status === 'BANNED'
                ? 'border-rose-500/30 bg-rose-950/10'
                : player.status === 'SUSPICIOUS'
                ? 'border-amber-500/30'
                : 'border-slate-800'
            }`}
          >
            <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
              {/* Информация об игроке */}
              <div className="flex items-start gap-4">
                <div
                  className={`w-12 h-12 rounded-xl flex items-center justify-center font-bold text-lg shrink-0 border ${
                    player.status === 'BANNED'
                      ? 'bg-rose-500/15 text-rose-400 border-rose-500/30'
                      : player.status === 'SUSPICIOUS'
                      ? 'bg-amber-500/15 text-amber-400 border-amber-500/30'
                      : 'bg-emerald-500/15 text-emerald-400 border-emerald-500/30'
                  }`}
                >
                  {player.nickname.slice(0, 2).toUpperCase()}
                </div>
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <h4 className="font-bold text-white text-base">{player.nickname}</h4>
                    <span className="text-xs text-slate-400">
                      «{player.character_name}»
                    </span>
                    {player.status === 'ACTIVE' && (
                      <span className="px-2 py-0.5 rounded-md text-[11px] font-semibold bg-emerald-500/15 text-emerald-400">
                        Активен
                      </span>
                    )}
                    {player.status === 'SUSPICIOUS' && (
                      <span className="px-2 py-0.5 rounded-md text-[11px] font-semibold bg-amber-500/15 text-amber-400">
                        Под подозрением
                      </span>
                    )}
                    {player.status === 'BANNED' && (
                      <span className="px-2 py-0.5 rounded-md text-[11px] font-semibold bg-rose-500/20 text-rose-400">
                        Забанен
                      </span>
                    )}
                    {(player.excluded_from_leaderboard || player.ban_info) && (
                      <span className="px-2 py-0.5 rounded-md text-[11px] font-semibold bg-slate-800 text-slate-300 border border-slate-700">
                        Вне рейтинга
                      </span>
                    )}
                  </div>
                  <p className="text-xs text-slate-400">{player.email}</p>

                  {/* Статы и прогресс */}
                  <div className="flex flex-wrap items-center gap-3 pt-1 text-xs">
                    <span className="font-semibold text-purple-300">
                      Ур. {player.level} ({player.total_xp} XP)
                    </span>
                    <span className="inline-flex items-center gap-1 text-amber-400 font-semibold">
                      <Flame className="w-3.5 h-3.5" />
                      Стрик: {player.current_streak} дн.
                    </span>
                    <span className="text-slate-500">|</span>
                    <span className="text-rose-300">STR {player.stats.STR}</span>
                    <span className="text-purple-300">INT {player.stats.INT}</span>
                    <span className="text-amber-300">WIL {player.stats.WIL}</span>
                  </div>
                </div>
              </div>

              {/* Кнопки управления */}
              <div className="flex flex-wrap items-center gap-2 shrink-0">
                <button
                  onClick={() => setPlayerEditModal({ open: true, player })}
                  className="flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs font-medium transition-colors"
                >
                  <Sliders className="w-3.5 h-3.5" />
                  Профиль / Редактировать
                </button>
                {player.ban_info ? (
                  <button
                    onClick={() => handleUnbanPlayer(player)}
                    className="flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-emerald-600/20 hover:bg-emerald-600/30 text-emerald-400 border border-emerald-500/30 text-xs font-semibold transition-colors"
                  >
                    <Unlock className="w-3.5 h-3.5" />
                    Снять санкцию
                  </button>
                ) : (
                  <button
                    onClick={() =>
                      setBanModal({ open: true, player, presetReason: '' })
                    }
                    className="flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-rose-500/15 hover:bg-rose-500/25 text-rose-400 border border-rose-500/25 text-xs font-semibold transition-colors"
                  >
                    <Ban className="w-3.5 h-3.5" />
                    Забанить
                  </button>
                )}
              </div>
            </div>

            {/* Плашка с информацией о бане */}
            {player.ban_info && (
              <div className="mt-3 pt-3 border-t border-rose-500/20 flex flex-wrap items-center justify-between gap-2 text-xs text-rose-300">
                <div>
                  <span className="font-bold">{player.ban_info.type}:</span>{' '}
                  {player.ban_info.reason}
                  {player.ban_info.comment && (
                    <span className="text-slate-400"> — {player.ban_info.comment}</span>
                  )}
                </div>
                <span className="text-slate-500">{player.ban_info.date}</span>
              </div>
            )}
          </div>
        ))}
      </div>
    </div>
  );
}
