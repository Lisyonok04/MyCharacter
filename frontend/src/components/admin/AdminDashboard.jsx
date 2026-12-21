import { useMemo } from 'react';
import { Users, ShieldAlert, Compass, CheckCircle2, Flame, Activity, Server, Database, Cpu, Clock } from 'lucide-react';

export default function AdminDashboard({ data, health, suspiciousCount, setActiveTab }) {
  const { players, branches, activity, auditLogs } = data;
  // ВЫЧИСЛЯЕМЫЕ МЕТРИКИ ДЛЯ ДАШБОРДА

  const activePlayersCount = activity.at(-1).players;
  const maxActivity = Math.max(1, ...activity.map(day => day.quests));

  const streakRate7Days = useMemo(() => {
    if (players.length === 0) return 0;
    const withStreak = players.filter((p) => p.current_streak >= 7).length;

    return Math.round((withStreak / players.length) * 100);
  }, [players]);

  return (
    <div className="space-y-6">
      {/* Карточки ключевых метрик */}
      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
        <MetricCard
          title="Активные игроки (DAU)"
          value={activePlayersCount}
          subtitle={`Всего в БД: ${players.length} профилей`}
          icon={Users}
          accent="emerald"
        />
        <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5 flex flex-col justify-between">
          <div className="flex items-start justify-between">
            <div>
              <p className="text-xs font-medium text-slate-400">7-Day Streak Rate</p>
              <p className="text-2xl font-bold text-white mt-1">{streakRate7Days}%</p>
            </div>
            <div className="p-2.5 rounded-xl bg-amber-500/15 text-amber-400 border border-amber-500/20">
              <Flame className="w-5 h-5" />
            </div>
          </div>
          <div className="mt-3">
            <div className="flex justify-between text-xs mb-1">
              <span className="text-slate-400">Цель спринта: 30%</span>
              <span className="text-amber-400 font-semibold">
                {Math.min(100, Math.round((streakRate7Days / 30) * 100))}% от цели
              </span>
            </div>
            <div className="w-full h-2 bg-slate-800 rounded-full overflow-hidden">
              <div
                className="h-full bg-gradient-to-r from-amber-500 to-emerald-400 rounded-full transition-all duration-500"
                style={{ width: `${Math.min(100, (streakRate7Days / 30) * 100)}%` }}
              />
            </div>
          </div>
        </div>
        <MetricCard
          title="Выполнено квестов сегодня"
          value={activity.at(-1).quests}
          subtitle={`Вчера: ${activity.at(-2).quests}`}
          icon={CheckCircle2}
          accent="purple"
        />
        <MetricCard
          title="Подозрительные события"
          value={suspiciousCount}
          subtitle="Очередь Python Anti-Cheat"
          icon={ShieldAlert}
          accent="rose"
          onClick={() => setActiveTab('anticheat')}
        />
      </div>

      {/* Состояние сервисов архитектуры */}
      <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5">
        <div className="flex items-center justify-between mb-4">
          <h3 className="text-sm font-semibold text-white flex items-center gap-2">
            <Server className="w-4 h-4 text-purple-400" />
            Состояние сервисов архитектуры
          </h3>
          <span className="text-xs text-slate-400">Docker Compose Stack</span>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-3 gap-3">
          {[
            { name: 'Spring Boot', detail: 'Java 25', icon: Cpu, up: true },
            { name: 'PostgreSQL 18', detail: 'Схема mc', icon: Database, up: true },
            { name: 'Python Anti-Cheat', detail: 'FastAPI', icon: ShieldAlert, up: health },
          ].map((srv) => {
            const SrvIcon = srv.icon;
            return (
              <div
                key={srv.name}
                className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-3.5 flex items-center gap-3"
              >
                <div className="p-2 rounded-lg bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                  <SrvIcon className="w-4 h-4" />
                </div>
                <div className="min-w-0 flex-1">
                  <p className="text-xs font-semibold text-white truncate">{srv.name}</p>
                  <p className="text-[11px] text-slate-400">{srv.detail}</p>
                </div>
                <div className="text-right">
                  <span className={srv.up ? 'text-emerald-400 text-xs' : 'text-amber-400 text-xs'}>
                    {srv.up === null ? '…' : srv.up ? 'UP' : 'DOWN'}
                  </span>
                </div>
              </div>
            );
          })}
        </div>
      </div>

      {/* Графики: Популярность сфер + Активность за 7 дней */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Популярность сфер развития */}
        <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5">
          <h3 className="text-sm font-semibold text-white mb-4 flex items-center gap-2">
            <Compass className="w-4 h-4 text-emerald-400" />
            Популярность сфер развития (выбор игроков)
          </h3>
          <div className="space-y-4">
            {branches.map((branch) => {
              const count = players.filter((p) =>
                p.selected_branches.includes(branch.id)
              ).length;
              const pct = Math.round((count / Math.max(1, players.length)) * 100);
              const barColors = {
                emerald: 'bg-emerald-500',
                purple: 'bg-purple-500',
                amber: 'bg-amber-500',
                rose: 'bg-rose-500'
              };
              return (
                <div key={branch.id}>
                  <div className="flex justify-between text-xs mb-1.5">
                    <span className="font-medium text-slate-200">
                      {branch.name}{' '}
                      <span className="text-slate-500 font-mono">({branch.code})</span>
                    </span>
                    <span className="text-slate-400">
                      {count} игр. ({pct}%)
                    </span>
                  </div>
                  <div className="w-full h-2.5 bg-slate-800 rounded-full overflow-hidden">
                    <div
                      className={`h-full ${barColors[branch.color] || 'bg-purple-500'} rounded-full transition-all duration-500`}
                      style={{ width: `${pct}%` }}
                    />
                  </div>
                </div>
              );
            })}
          </div>
        </div>

        {/* Активность за 7 дней */}
        <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5 flex flex-col">
          <div className="flex items-center justify-between mb-4">
            <h3 className="text-sm font-semibold text-white flex items-center gap-2">
              <Activity className="w-4 h-4 text-purple-400" />
              Выполненные квесты за 7 дней
            </h3>
            <span className="text-xs text-emerald-400 font-medium">Всего: {activity.reduce((sum, d) => sum + d.quests, 0)}</span>
          </div>
          <div className="flex-1 flex items-end justify-between gap-2 pt-4 min-h-[170px]">
            {activity.map((item) => {
              const heightPct = Math.round((item.quests / maxActivity) * 100);
              return (
                <div key={item.day} className="flex-1 flex flex-col items-center gap-2 group">
                  <span className="text-[11px] font-semibold text-slate-400 group-hover:text-white transition-colors">
                    {item.quests}
                  </span>
                  <div className="w-full max-w-[40px] h-32 bg-slate-800/70 rounded-t-lg flex items-end overflow-hidden">
                    <div
                      className="w-full bg-gradient-to-t from-purple-600 to-emerald-400 rounded-t-lg transition-all duration-500 group-hover:brightness-110"
                      style={{ height: `${heightPct}%` }}
                    />
                  </div>
                  <span className="text-xs text-slate-400 font-medium">{item.day}</span>
                </div>
              );
            })}
          </div>
        </div>
      </div>

      {/* Живой журнал аудита */}
      <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5">
        <div className="flex items-center justify-between mb-4">
          <h3 className="text-sm font-semibold text-white flex items-center gap-2">
            <Clock className="w-4 h-4 text-amber-400" />
            Журнал действий администратора
          </h3>
          <span className="text-xs text-slate-500">Обновление каждые 30 с</span>
        </div>
        <div className="space-y-2 max-h-60 overflow-y-auto pr-1">
          {!auditLogs.length && <p className="text-sm text-slate-400">Действий пока нет</p>}
          {auditLogs.map((log) => {
            const dotColor =
              log.type === 'danger'
                ? 'bg-rose-500'
                : log.type === 'warning'
                ? 'bg-amber-500'
                : log.type === 'success'
                ? 'bg-emerald-500'
                : 'bg-purple-500';
            return (
              <div
                key={log.id}
                className="flex flex-wrap items-start gap-3 p-3 rounded-xl bg-slate-950/60 border border-slate-800/70 text-sm"
              >
                <span className={`w-2 h-2 rounded-full mt-1.5 shrink-0 ${dotColor}`} />
                <span className="text-xs font-mono text-slate-500 shrink-0 mt-0.5">
                  {log.time}
                </span>
                <span className="text-xs font-semibold text-slate-300 truncate max-w-48 mt-0.5">
                  [{log.action}]
                </span>
                <span className="text-slate-200 text-xs sm:text-sm">{log.details}</span>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}

function MetricCard({ title, value, subtitle, icon: Icon, accent, onClick }) {
  const accentClasses = {
    emerald: 'bg-emerald-500/15 text-emerald-400 border-emerald-500/20',
    purple: 'bg-purple-500/15 text-purple-400 border-purple-500/20',
    amber: 'bg-amber-500/15 text-amber-400 border-amber-500/20',
    rose: 'bg-rose-500/15 text-rose-400 border-rose-500/20'
  };

  return (
    <div
      onClick={onClick}
      className={`bg-slate-900 border border-slate-800 rounded-2xl p-5 flex flex-col justify-between ${
        onClick ? 'cursor-pointer hover:border-slate-700 transition-colors' : ''
      }`}
    >
      <div className="flex items-start justify-between">
        <div>
          <p className="text-xs font-medium text-slate-400">{title}</p>
          <p className="text-2xl font-bold text-white mt-1">{value}</p>
        </div>
        <div className={`p-2.5 rounded-xl border ${accentClasses[accent]}`}>
          <Icon className="w-5 h-5" />
        </div>
      </div>
      <p className="text-xs text-slate-400 mt-3">{subtitle}</p>
    </div>
  );
}
