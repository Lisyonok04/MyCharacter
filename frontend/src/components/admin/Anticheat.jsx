import { ShieldAlert, Ban, CheckCircle2, Settings, RefreshCw } from 'lucide-react';

export default function Anticheat({ data, suspiciousCount, anticheatConfig, setSettings, handleSaveAnticheatConfig, handleApproveIncident, handleRejectIncident, handleOpenBanFromAnticheat }) {
  const { anticheatLogs } = data;
  return (
    <div className="grid grid-cols-1 xl:grid-cols-3 gap-6">
      {/* Очередь событий (2 колонки) */}
      <div className="xl:col-span-2 space-y-4">
        <div className="flex items-center justify-between">
          <h3 className="text-sm font-semibold text-white flex items-center gap-2">
            <ShieldAlert className="w-4 h-4 text-rose-400" />
            Очередь событий (mc.anticheat_logs)
          </h3>
          <span className="text-xs text-slate-400">
            Требуют проверки: <strong className="text-rose-400">{suspiciousCount}</strong>
          </span>
        </div>

        {!anticheatLogs.length && <p className="text-sm text-slate-400">Событий пока нет</p>}
        {anticheatLogs.map((log) => {
          const riskColor =
            log.risk_score >= 80
              ? 'bg-rose-500'
              : log.risk_score >= 50
              ? 'bg-amber-500'
              : 'bg-emerald-500';

          return (
            <div
              key={log.id}
              className="bg-slate-900 border border-slate-800 rounded-2xl p-5 space-y-4"
            >
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="text-xs font-mono text-slate-500">#{log.id}</span>
                    <span className="font-bold text-white">{log.player_nickname}</span>
                    <span
                      className={`px-2 py-0.5 rounded-md text-[11px] font-bold ${
                        log.verdict === 'SUSPICIOUS'
                          ? 'bg-amber-500/20 text-amber-400'
                          : log.verdict === 'APPROVED'
                          ? 'bg-emerald-500/20 text-emerald-400'
                          : 'bg-rose-500/20 text-rose-400'
                      }`}
                    >
                      {log.verdict}
                    </span>
                  </div>
                  <p className="text-xs text-slate-400">
                    Квест: <span className="text-slate-200">{log.quest_title}</span> (+
                    {log.xp_awarded} XP)
                  </p>
                </div>
                <span className="text-xs text-slate-500">{log.checked_at}</span>
              </div>

              {/* Причина */}
              <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-3 text-xs text-slate-200">
                {log.reason}
              </div>

              {/* Шкала risk_score */}
              <div>
                <div className="flex justify-between text-xs mb-1">
                  <span className="text-slate-400">Оценка риска (risk_score)</span>
                  <span className="font-bold text-white">{log.risk_score} / 100</span>
                </div>
                <div className="w-full h-2 bg-slate-800 rounded-full overflow-hidden">
                  <div
                    className={`h-full ${riskColor} rounded-full`}
                    style={{ width: `${log.risk_score}%` }}
                  />
                </div>
              </div>

              {/* Кнопки модерации */}
              {log.verdict === 'SUSPICIOUS' && (
                <div className="flex flex-wrap gap-2 pt-1">
                  <button
                    onClick={() => handleApproveIncident(log)}
                    className="flex items-center gap-1.5 px-3 py-2 rounded-xl bg-emerald-500/15 hover:bg-emerald-500/25 text-emerald-400 border border-emerald-500/25 text-xs font-semibold transition-colors"
                  >
                    <CheckCircle2 className="w-3.5 h-3.5" />
                    Одобрить (Ложная тревога)
                  </button>
                  <button
                    onClick={() => handleRejectIncident(log)}
                    className="flex items-center gap-1.5 px-3 py-2 rounded-xl bg-amber-500/15 hover:bg-amber-500/25 text-amber-400 border border-amber-500/25 text-xs font-semibold transition-colors"
                  >
                    <RefreshCw className="w-3.5 h-3.5" />
                    {log.xp_awarded ? 'Отклонить и отменить награду' : 'Подтвердить нарушение'}
                  </button>
                  <button
                    onClick={() => handleOpenBanFromAnticheat(log)}
                    className="flex items-center gap-1.5 px-3 py-2 rounded-xl bg-rose-500/15 hover:bg-rose-500/25 text-rose-400 border border-rose-500/25 text-xs font-semibold transition-colors"
                  >
                    <Ban className="w-3.5 h-3.5" />
                    Забанить игрока
                  </button>
                </div>
              )}
            </div>
          );
        })}
      </div>

      {/* Блок настроек порогов античита */}
      <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5 h-fit sticky top-24">
        <h3 className="text-sm font-semibold text-white flex items-center gap-2 mb-4">
          <Settings className="w-4 h-4 text-purple-400" />
          Пороги античита
        </h3>
        <form onSubmit={handleSaveAnticheatConfig} className="space-y-4">
          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1.5">
              Суточный порог XP (100% риска)
            </label>
            <input
              type="number" required
              min={50}
              max={2000}
              value={anticheatConfig.dailyXpHardCap}
              onChange={(e) =>
                setSettings({
                  ...anticheatConfig,
                  dailyXpHardCap: Number(e.target.value)
                })
              }
              className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2.5 text-sm text-white focus:outline-none focus:border-purple-500"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1.5">
              Мин. интервал между кликами (мс)
            </label>
            <input
              type="number" required
              min={100}
              max={10000}
              step={1}
              value={anticheatConfig.minClickIntervalMs}
              onChange={(e) =>
                setSettings({
                  ...anticheatConfig,
                  minClickIntervalMs: Number(e.target.value)
                })
              }
              className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3.5 py-2.5 text-sm text-white focus:outline-none focus:border-purple-500"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-300 mb-1.5">
              Порог риска для проверки ({anticheatConfig.autoFlagRiskScore})
            </label>
            <input
              type="range"
              min={30}
              max={95}
              value={anticheatConfig.autoFlagRiskScore}
              onChange={(e) =>
                setSettings({
                  ...anticheatConfig,
                  autoFlagRiskScore: Number(e.target.value)
                })
              }
              className="w-full accent-purple-500"
            />
          </div>

          <button
            type="submit"
            className="w-full py-2.5 rounded-xl bg-purple-600 hover:bg-purple-500 text-white text-sm font-semibold transition-colors"
          >
            Сохранить параметры
          </button>
        </form>
      </div>
    </div>
  );
}
