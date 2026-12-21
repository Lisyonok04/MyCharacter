import { useState, useMemo, useEffect, useRef } from 'react';
import { LayoutDashboard, ScrollText, Users, ShieldAlert, Compass, Plus, CheckCircle2, X, Menu, Sparkles } from 'lucide-react';
import BranchCatalog from './BranchCatalog.jsx';
import Anticheat from './Anticheat.jsx';
import PlayerList from './PlayerList.jsx';
import QuestCatalog from './QuestCatalog.jsx';
import AdminDashboard from './AdminDashboard.jsx';
import { ModalWrapper, QuestFormModal, PlayerEditModal, BanPlayerModal, BranchFormModal } from './AdminForms.jsx';

import { canAdminister, logout, session } from '../../api/authApi.js';
import { request } from '../../api/http.js';
import { changeAdmin, fetchAdmin } from '../../api/adminApi.js';
import './admin.css';

export default function AdminPanel() {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [health, setHealth] = useState(null);
  const allowed = canAdminister();

  useEffect(() => {
    if (!allowed) return;
    let active = true;
    fetchAdmin().then(value => {
      if (active) setData(value);
    }).catch(e => {
      if (active) setError(e.message);
    });
    const check = () => request('/admin/health').then(value => {
      if (active) setHealth(value.anticheat);
    }).catch(() => { if (active) setHealth(false); });
    check();
    const timer = setInterval(check, 30000);
    return () => { active = false; clearInterval(timer); };
  }, [allowed]);

  if (!allowed || error || !data) return (
    <main className="min-h-screen bg-slate-950 grid place-content-center gap-4 text-center">
      <p role="status">{!allowed ? 'Нет доступа к панели администратора' : error || 'Загрузка панели…'}</p>
      {error && <button onClick={() => location.reload()}>Повторить</button>}
      <a href="/" className="text-purple-300">Вернуться к игре</a>
    </main>
  );
  return <Workspace data={data} setData={setData} health={health} />;
}

function Workspace({ data, setData, health }) {
  const { players, quests, branches, anticheatLogs } = data;
  const [settings, setSettings] = useState(null);
  const anticheatConfig = settings ?? data.config;
  const [saving, setSaving] = useState(false);
  const generation = useRef(0);

  const [activeTab, setActiveTab] = useState('dashboard');
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [toasts, setToasts] = useState([]);

  const addToast = (message, type = 'success') => {
    const id = Date.now() + Math.random();
    setToasts((prev) => [...prev.slice(-1), { id, message, type }]);
    setTimeout(() => {
      setToasts((prev) => prev.filter((t) => t.id !== id));
    }, 3500);
  };

  useEffect(() => {
    const timer = setInterval(async () => {
      if (saving || document.hidden) return;
      const version = ++generation.current;
      try {
        const updated = await fetchAdmin();
        if (version === generation.current) setData(updated);
      } catch {
        if (version === generation.current) addToast('Не удалось обновить данные', 'error');
      }
    }, 30000);
    return () => clearInterval(timer);
  }, [saving, setData]);

  async function save(path, method, body, message, close) {
    if (saving) return;
    generation.current++;
    setSaving(true);
    try {
      await changeAdmin(path, method, body);
      close?.();
      addToast(message);
      try {
        setData(await fetchAdmin());
      } catch {
        addToast('Изменения сохранены. Обновите страницу для загрузки данных', 'warning');
      }
    } catch (e) {
      addToast(e.message, 'error');
    } finally {
      setSaving(false);
    }
  }

  // СОСТОЯНИЯ МОДАЛЬНЫХ ОКОН

  const [questModal, setQuestModal] = useState({ open: false, editing: null });
  const [deleteQuestModal, setDeleteQuestModal] = useState({ open: false, quest: null });
  const [playerEditModal, setPlayerEditModal] = useState({ open: false, player: null });
  const [banModal, setBanModal] = useState({ open: false, player: null, presetReason: '' });
  const [branchModal, setBranchModal] = useState({ open: false, editing: null });

  const suspiciousCount = useMemo(
    () => anticheatLogs.filter((log) => log.verdict === 'SUSPICIOUS').length,
    [anticheatLogs]
  );

  const handleSaveQuest = q => save(q.id ? 'quests/' + q.id : 'quests', q.id ? 'PUT' : 'POST',
    q, 'Задание сохранено', () => setQuestModal({ open: false }));
  const handleConfirmDeleteQuest = () => save('quests/' + deleteQuestModal.quest.id, 'DELETE',
    undefined, 'Задание удалено', () => setDeleteQuestModal({ open: false }));
  const handleSavePlayer = p => save('players/' + p.id, 'PUT', {
    originalXp: playerEditModal.player.total_xp,
    total_xp: p.total_xp, level: p.level, current_streak: p.current_streak,
    stats: p.stats, selected_branches: p.selected_branches,
    excluded_from_leaderboard: p.excluded_from_leaderboard,
  }, 'Профиль обновлён', () => setPlayerEditModal({ open: false }));
  const handleApplyBan = ban => save('players/' + banModal.player.id + '/sanction', 'PUT', ban,
    'Санкция применена', () => setBanModal({ open: false }));
  const handleUnbanPlayer = p => save('players/' + p.id + '/sanction', 'DELETE', undefined, 'Санкция снята');
  const handleApproveIncident = log => save('incidents/' + log.id + '?verdict=APPROVED', 'PUT',
    undefined, 'Событие одобрено');
  const handleRejectIncident = log => save('incidents/' + log.id + '?verdict=REJECTED', 'PUT',
    undefined, 'Событие отклонено');
  const handleOpenBanFromAnticheat = log => setBanModal({
    open: true, player: players.find(p => p.id === log.player_id),
    presetReason: log.xp_awarded ? 'Обход суточного лимита XP' : 'Накрутка кликов / Auto-clicker',
  });
  const handleSaveAnticheatConfig = e => {
    e.preventDefault();
    save('config', 'PUT', anticheatConfig, 'Пороги сохранены', () => setSettings(null));
  };
  const handleSaveBranch = branch => {
    const id = branchModal.editing?.id;
    save(id ? 'branches/' + id : 'branches', id ? 'PUT' : 'POST', branch,
      'Сфера сохранена', () => setBranchModal({ open: false }));
  };
  const handleToggleBranchActive = b => save('branches/' + b.id + '/active?active=' + !b.is_active,
    'PUT', undefined, b.is_active ? 'Сфера скрыта' : 'Сфера активирована');

  // ПУНКТЫ НАВИГАЦИИ

  const navItems = [
    { id: 'dashboard', label: 'Дашборд и Аналитика', icon: LayoutDashboard },
    { id: 'quests', label: 'Задания (Квесты)', icon: ScrollText, badge: quests.length },
    { id: 'players', label: 'Игроки и Баны', icon: Users, badge: players.length },
    {
      id: 'anticheat',
      label: 'Античит-патруль',
      icon: ShieldAlert,
      badge: suspiciousCount,
      badgeAlert: suspiciousCount > 0
    },
    { id: 'branches', label: 'Сферы развития', icon: Compass, badge: branches.length }
  ];

  // РЕНДЕР ИНТЕРФЕЙСА

  return (
    <div aria-busy={saving} className="min-h-screen bg-slate-950 text-slate-100 flex font-sans selection:bg-purple-500/30">
      {saving && <div role="status" className="fixed top-0 inset-x-0 h-1 z-[70] animate-pulse bg-purple-500">
        <span className="sr-only">Сохранение…</span>
      </div>}
      {/* Мобильный оверлей меню */}
      {mobileMenuOpen && (
        <div
          className="fixed inset-0 bg-black/60 backdrop-blur-sm z-40 lg:hidden"
          onClick={() => setMobileMenuOpen(false)}
        />
      )}

      {/* ФИКСИРОВАННАЯ ЛЕВАЯ ПАНЕЛЬ НАВИГАЦИИ */}
      <aside
        className={`fixed inset-y-0 left-0 z-50 w-72 bg-slate-900 border-r border-slate-800 flex flex-col transition-transform duration-300 lg:translate-x-0 ${
          mobileMenuOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        {/* Логотип */}
        <div className="p-6 border-b border-slate-800 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-gradient-to-br from-purple-600 to-emerald-500 flex items-center justify-center shadow-lg shadow-purple-900/30">
              <Sparkles className="w-5 h-5 text-white" />
            </div>
            <div>
              <h1 className="font-bold text-lg tracking-tight text-white leading-none">
                My Character
              </h1>
              <span className="text-xs font-medium text-emerald-400">Admin Panel • v1.0</span>
            </div>
          </div>
          <button
            aria-label="Закрыть меню" onClick={() => setMobileMenuOpen(false)}
            className="lg:hidden p-1.5 text-slate-400 hover:text-white rounded-lg hover:bg-slate-800"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Навигация */}
        <nav className="flex-1 p-4 space-y-1.5 overflow-y-auto">
          <div className="px-3 mb-2 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
            Управление платформой
          </div>
          {navItems.map((item) => {
            const Icon = item.icon;
            const isActive = activeTab === item.id;
            return (
              <button
                key={item.id}
                onClick={() => {
                  setActiveTab(item.id);
                  setMobileMenuOpen(false);
                }}
                className={`w-full flex items-center justify-between px-3.5 py-3 rounded-xl text-sm font-medium transition-all ${
                  isActive
                    ? 'bg-gradient-to-r from-purple-600/20 to-emerald-500/10 text-white border border-purple-500/30 shadow-sm'
                    : 'text-slate-400 hover:text-slate-100 hover:bg-slate-800/70 border border-transparent'
                }`}
              >
                <div className="flex items-center gap-3">
                  <Icon
                    className={`w-5 h-5 ${
                      isActive ? 'text-purple-400' : 'text-slate-400'
                    }`}
                  />
                  <span>{item.label}</span>
                </div>
                {item.badge !== undefined && (
                  <span
                    className={`px-2 py-0.5 text-xs rounded-full font-semibold ${
                      item.badgeAlert
                        ? 'bg-rose-500/20 text-rose-400 border border-rose-500/30 animate-pulse'
                        : isActive
                        ? 'bg-purple-500/20 text-purple-300'
                        : 'bg-slate-800 text-slate-400'
                    }`}
                  >
                    {item.badge}
                  </span>
                )}
              </button>
            );
          })}
          <a className="block p-3 text-purple-300 text-sm" href="/">Вернуться к игре</a>
          <button className="block p-3 text-slate-400 text-sm" onClick={logout}>Выйти</button>
        </nav>

        {/* Профиль администратора внизу сайдбара */}
        <div className="p-4 border-t border-slate-800">
          <div className="bg-slate-800/60 rounded-xl p-3 flex items-center gap-3 border border-slate-700/50">
            <div className="w-9 h-9 rounded-lg bg-emerald-500/20 border border-emerald-500/30 flex items-center justify-center text-emerald-400 font-bold text-sm">
              GM
            </div>
            <div className="min-w-0 flex-1">
              <p className="text-sm font-semibold text-white truncate">{session.tokenParsed?.preferred_username || 'Администратор'}</p>
              <p className="text-xs text-slate-400 truncate">game-admin</p>
            </div>
            <div className="w-2.5 h-2.5 rounded-full bg-emerald-500 shadow-sm shadow-emerald-500/50" title="Онлайн" />
          </div>
        </div>
      </aside>

      {/* ОСНОВНАЯ ОБЛАСТЬ КОНТЕНТА */}
      <div className="flex-1 lg:pl-72 flex flex-col min-w-0">
        {/* Верхняя мобильная/планшетная шапка */}
        <header className="sticky top-0 z-30 bg-slate-950/80 backdrop-blur-md border-b border-slate-800/80 px-4 sm:px-8 py-4 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <button
              aria-label="Открыть меню" onClick={() => setMobileMenuOpen(true)}
              className="lg:hidden p-2 rounded-lg bg-slate-900 border border-slate-800 text-slate-300 hover:text-white"
            >
              <Menu className="w-5 h-5" />
            </button>
            <div>
              <h2 className="text-lg sm:text-xl font-bold text-white">
                {navItems.find((n) => n.id === activeTab)?.label}
              </h2>
              <p className="text-xs text-slate-400 hidden sm:block">
                Панель управления RPG-платформой саморазвития • PostgreSQL 18 (схема mc)
              </p>
            </div>
          </div>

          <div className="flex items-center gap-3">
            <div className="hidden md:flex items-center gap-2 px-3 py-1.5 rounded-lg bg-slate-900 border border-slate-800 text-xs text-slate-300">
              {health === null ? 'Проверяем сервисы…' : health ? 'Все сервисы в норме' : 'Античит недоступен'}
            </div>
            <button
              aria-label="Новый квест" onClick={() => {
                setActiveTab('quests');
                setQuestModal({ open: true, editing: null });
              }}
              className="flex items-center gap-2 px-3.5 py-2 rounded-xl bg-purple-600 hover:bg-purple-500 text-white text-sm font-medium transition-colors shadow-lg shadow-purple-900/20"
            >
              <Plus className="w-4 h-4" />
              <span className="hidden sm:inline">Новый квест</span>
            </button>
          </div>
        </header>

        {/* Контейнер разделов */}
        <main className="flex-1 p-4 sm:p-8 max-w-7xl w-full mx-auto space-y-6">

          {activeTab === 'dashboard' && (
            <AdminDashboard data={data}
              health={health}
              suspiciousCount={suspiciousCount}
              setActiveTab={setActiveTab}
            />
          )}

          {activeTab === 'quests' && (
            <QuestCatalog data={data}
              setQuestModal={setQuestModal}
              setDeleteQuestModal={setDeleteQuestModal}
            />
          )}

          {activeTab === 'players' && (
            <PlayerList data={data}
              setPlayerEditModal={setPlayerEditModal}
              handleUnbanPlayer={handleUnbanPlayer}
              setBanModal={setBanModal}
            />
          )}

          {activeTab === 'anticheat' && (
            <Anticheat data={data}
              suspiciousCount={suspiciousCount}
              anticheatConfig={anticheatConfig}
              setSettings={setSettings}
              handleSaveAnticheatConfig={handleSaveAnticheatConfig}
              handleApproveIncident={handleApproveIncident}
              handleRejectIncident={handleRejectIncident}
              handleOpenBanFromAnticheat={handleOpenBanFromAnticheat}
            />
          )}

          {activeTab === 'branches' && (
            <BranchCatalog data={data}
              setBranchModal={setBranchModal}
              handleToggleBranchActive={handleToggleBranchActive}
            />
          )}
        </main>
      </div>

      {/* МОДАЛЬНЫЕ ОКНА                                                       */}

      {/* 1. Модалка создания / редактирования квеста */}
      {questModal.open && (
        <QuestFormModal
          editing={questModal.editing}
          branches={branches}
          quests={quests}
          onClose={() => setQuestModal({ open: false, editing: null })}
          onSave={handleSaveQuest}
        />
      )}

      {/* 2. Модалка подтверждения удаления квеста */}
      {deleteQuestModal.open && deleteQuestModal.quest && (
        <ModalWrapper
          title="Удаление задания"
          onClose={() => setDeleteQuestModal({ open: false, quest: null })}
        >
          <p className="text-sm text-slate-300 mb-6">
            Вы уверены, что хотите удалить квест{' '}
            <strong className="text-white">«{deleteQuestModal.quest.title}»</strong>? Дочерние
            квесты в дереве навыков станут корневыми.
          </p>
          <div className="flex justify-end gap-3">
            <button
              onClick={() => setDeleteQuestModal({ open: false, quest: null })}
              className="px-4 py-2 rounded-xl bg-slate-800 hover:bg-slate-700 text-sm text-slate-200 font-medium"
            >
              Отмена
            </button>
            <button
              onClick={handleConfirmDeleteQuest}
              className="px-4 py-2 rounded-xl bg-rose-600 hover:bg-rose-500 text-sm text-white font-semibold"
            >
              Удалить задание
            </button>
          </div>
        </ModalWrapper>
      )}

      {/* 3. Модалка редактирования профиля игрока */}
      {playerEditModal.open && playerEditModal.player && (
        <PlayerEditModal
          player={playerEditModal.player}
          branches={branches}
          onClose={() => setPlayerEditModal({ open: false, player: null })}
          onSave={handleSavePlayer}
        />
      )}

      {/* 4. Модалка бана игрока */}
      {banModal.open && banModal.player && (
        <BanPlayerModal
          player={banModal.player}
          presetReason={banModal.presetReason}
          onClose={() => setBanModal({ open: false, player: null, presetReason: '' })}
          onApply={handleApplyBan}
        />
      )}

      {/* 5. Модалка создания / редактирования сферы развития */}
      {branchModal.open && (
        <BranchFormModal
          editing={branchModal.editing}
          onClose={() => setBranchModal({ open: false, editing: null })}
          onSave={handleSaveBranch}
        />
      )}

      {/* ВСПЛЫВАЮЩИЕ TOAST-УВЕДОМЛЕНИЯ                                        */}

      <div role="status" className="fixed bottom-5 right-0 sm:right-5 z-[60] flex flex-col gap-2 max-w-sm w-full pointer-events-none">
        {toasts.map((toast) => {
          const styles =
            toast.type === 'error'
              ? 'bg-rose-950/95 border-rose-500/40 text-rose-200'
              : toast.type === 'warning'
              ? 'bg-amber-950/95 border-amber-500/40 text-amber-200'
              : toast.type === 'info'
              ? 'bg-slate-900/95 border-purple-500/40 text-purple-200'
              : 'bg-emerald-950/95 border-emerald-500/40 text-emerald-200';
          return (
            <div
              key={toast.id}
              className={`pointer-events-auto px-4 py-3 rounded-xl border shadow-xl backdrop-blur-md text-sm font-medium flex items-center gap-2.5 animate-fade-in ${styles}`}
            >
              <CheckCircle2 className="w-4 h-4 shrink-0" />
              <span>{toast.message}</span>
            </div>
          );
        })}
      </div>
    </div>
  );
}
