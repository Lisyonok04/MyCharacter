import { useCallback, useEffect, useState } from 'react';
import { XpToastProvider } from './components/toast/XpToast.jsx';
import LoginScreen from './components/auth/LoginScreen.jsx';
import OnboardingScreen from './components/onboarding/OnboardingScreen.jsx';
import Dashboard from './components/dashboard/Dashboard.jsx';
import { fetchMe } from './api/characterApi.js';
import { getToken } from './api/http.js';

export default function App() {
  const [screen, setScreen] = useState(() => getToken() ? 'loading' : 'login');
  const [characterId, setCharacterId] = useState(null);

  const routeByCharacter = useCallback((character) => {
    setCharacterId(character.id);
    // У нового аккаунта нет выбранных веток — отправляем онбордить их.
    setScreen(character.selectedBranches?.length ? 'dashboard' : 'onboarding');
  }, []);

  useEffect(() => {
    if (!getToken()) {
      return;
    }
    fetchMe()
      .then(routeByCharacter)
      .catch(() => setScreen('login'));
  }, [routeByCharacter]);

  const handleAuthed = () => {
    setScreen('loading');
    fetchMe()
      .then(routeByCharacter)
      .catch(() => setScreen('login'));
  };

  return (
    <XpToastProvider>
      {screen === 'loading' && <div className="dashboard__state">Загружаем путника…</div>}
      {screen === 'login' && <LoginScreen onAuthed={handleAuthed} />}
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