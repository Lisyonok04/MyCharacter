import { useState } from 'react';
import { login, register, logout } from '../../api/authApi.js';
import { resetDemo } from '../../api/characterApi.js';
import './auth.css';

export default function LoginScreen({ onAuthed }) {
  const [mode, setMode] = useState('login');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [nickname, setNickname] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      if (mode === 'login') await login({ email, password });
      else await register({ email, password, nickname });
      onAuthed();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };


  const handleReset = async () => {
    // /dev/reset есть в реальном бэкенде, поэтому ошибку сети показываем, а не глотаем.
    try {
      await resetDemo();
      setError(null);
    } catch (err) {
      setError(`Не удалось сбросить демо: ${err.message}`);
    }
    logout();
  };

  return (
    <section className="auth">
      <form className="auth__card" onSubmit={handleSubmit}>
        <span className="auth__castle" aria-hidden>🏰</span>
        <h1 className="auth__title">MyCharacter</h1>
        <p className="auth__subtitle">
          {mode === 'login' ? 'С возвращением, путник' : 'Создай своего путника'}
        </p>

        {mode === 'register' && (
          <label className="auth__field">
            Никнейм
            <input value={nickname} onChange={(e) => setNickname(e.target.value)} required placeholder="Крутой никнейм" />
          </label>
        )}
        <label className="auth__field">
          Почта
          <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required placeholder="you@example.com" />
        </label>
        <label className="auth__field">
          Пароль
          <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required placeholder="••••••" />
        </label>

        {error && <span className="auth__error">{error}</span>}

        <button className="auth__submit" disabled={busy} type="submit">
          {busy ? 'Секунду…' : mode === 'login' ? 'Войти' : 'Зарегистрироваться'}
        </button>
        <button
          className="auth__switch"
          type="button"
          onClick={() => { setMode(mode === 'login' ? 'register' : 'login'); setError(null); }}
        >
          {mode === 'login' ? 'Нет аккаунта? Зарегистрируйся' : 'Уже есть аккаунт? Войти'}
        </button>
        <button className="auth__reset" type="button" onClick={handleReset}>
          Сбросить демо
        </button>
        <p className="auth__hint">Демо-режим: подходит любой пароль.</p>
      </form>
    </section>
  );
}