import { useState } from 'react';
import { XpToastProvider } from './components/toast/XpToast.jsx';
import OnboardingScreen from './components/onboarding/OnboardingScreen.jsx';
import Dashboard from './components/dashboard/Dashboard.jsx';

export default function App() {
  const [characterId, setCharacterId] = useState(null);

  return (
    <XpToastProvider>
      {characterId ? (
        <Dashboard
          characterId={characterId}
          onChangePaths={() => setCharacterId(null)}
        />
      ) : (
        <OnboardingScreen
          onCompleted={(c) => setCharacterId(c?.id ?? 1)}
        />
      )}
    </XpToastProvider>
  );
}