import { useState } from 'react';
import { request } from '../../api/http.js';
import './auth.css';

export default function CreatePlayer({ onCreated }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  async function submit(event) {
    event.preventDefault();
    const data = Object.fromEntries(new FormData(event.currentTarget));
    setBusy(true);
    try {
      onCreated(await request('/character/me', { method: 'POST', body: JSON.stringify(data) }));
    } catch (e) {
      setError(e.message);
      setBusy(false);
    }
  }
  return (
    <section className="auth">
      <form className="auth__card" onSubmit={submit}>
        <h1 className="auth__title">Создать персонажа</h1>
        <label className="auth__field">Ник игрока<input name="nickname" required maxLength={64} /></label>
        <label className="auth__field">Имя персонажа<input name="characterName" required maxLength={64} /></label>
        {error && <span role="alert">{error}</span>}
        <button className="auth__submit" disabled={busy}>{busy ? "Создаём…" : "Создать"}</button>
      </form>
    </section>
  );
}
