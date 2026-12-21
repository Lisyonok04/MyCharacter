import { useCallback, useEffect, useState } from 'react';
import { XpToastProvider } from './components/toast/XpToast.jsx';
import OnboardingScreen from './components/onboarding/OnboardingScreen.jsx';
import Dashboard from './components/dashboard/Dashboard.jsx';
import { openMyCharacter } from './api/characterApi.js';
import { logout } from './api/authApi.js';

export default function App() {
  const [screen, setScreen] = useState('loading');
  const [profile, setProfile] = useState(null);

  const routeByCharacter = useCallback((character) => {
    setProfile(character);
    setScreen(character.selectedBranches?.length ? 'dashboard' : 'onboarding');
  }, []);

  useEffect(() => {
    let active = true;
    openMyCharacter().then(profile => {
      if (active) routeByCharacter(profile);
    }).catch(() => {
      if (active) setScreen('error');
    });
    return () => { active = false; };
  }, [routeByCharacter]);

  return (
    <XpToastProvider>
      {screen === 'loading' && <div className="dashboard__state">Загружаем путника…</div>}
      <button type="button" className="session-logout" onClick={logout}>Выйти</button>
      {screen === 'error' && <p role="alert">Не удалось загрузить профиль. <button onClick={() => location.reload()}>Повторить</button></p>}
      {screen === 'onboarding' && (
        <OnboardingScreen
          characterId={profile.id}
          welcomeName={profile.selectedBranches?.length ? null : profile.characterName}
          onCompleted={routeByCharacter}
        />
      )}
      {screen === 'dashboard' && (
        <Dashboard
          characterId={profile.id}
          onChangePaths={() => setScreen('onboarding')}
        />
      )}
    </XpToastProvider>
  );
}