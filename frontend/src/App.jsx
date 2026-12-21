import { resumePending } from './api/http.js';
import { useCallback, useEffect, useState } from 'react';
import { XpToastProvider } from './components/toast/XpToast.jsx';
import CreatePlayer from './components/auth/CreatePlayer.jsx';
import OnboardingScreen from './components/onboarding/OnboardingScreen.jsx';
import Dashboard from './components/dashboard/Dashboard.jsx';
import { fetchMe } from './api/characterApi.js';
import { logout } from './api/authApi.js';

export default function App() {
  const [screen, setScreen] = useState('loading');
  const [failure, setFailure] = useState('');
  const [characterId, setCharacterId] = useState(null);

  const routeByCharacter = useCallback((character) => {
    setCharacterId(character.id);
    // У нового аккаунта нет выбранных веток — отправляем онбордить их.
    setScreen(character.selectedBranches?.length ? 'dashboard' : 'onboarding');
  }, []);

  useEffect(() => {
    let active = true;
    resumePending().then(fetchMe).then(profile => {
      if (active) routeByCharacter(profile);
    }).catch(error => {
      if (!active) return;
      setFailure(error.message);
      setScreen(error.status === 404 && error.message === 'PLAYER_NOT_CREATED' ? 'create' : 'error');
    });
    return () => { active = false; };
  }, [routeByCharacter]);

  return (
    <XpToastProvider>
      {screen === 'loading' && <div className="dashboard__state">Загружаем путника…</div>}
      <button type="button" className="session-logout" onClick={logout}>Выйти</button>
      {screen === 'error' && <p role="alert">{failure || 'Не удалось загрузить профиль.'} <button onClick={() => location.reload()}>Повторить</button></p>}
      {screen === 'create' && <CreatePlayer onCreated={routeByCharacter} />}
      {screen === 'onboarding' && (
        <OnboardingScreen characterId={characterId} onCompleted={routeByCharacter} />
      )}
      {screen === 'dashboard' && (
        <Dashboard
          characterId={characterId}
          onChangePaths={() => setScreen('onboarding')}
        />
      )}
    </XpToastProvider>
  );
}