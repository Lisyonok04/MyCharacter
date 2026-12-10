export default function XpProgressBar({ xp, xpToNext }) {
  const percent = xpToNext > 0 ? Math.min(100, Math.round((xp / xpToNext) * 100)) : 0;
  return (
    <div
      className="xp-bar"
      role="progressbar"
      aria-valuenow={xp}
      aria-valuemin={0}
      aria-valuemax={xpToNext}
    >
      <div className="xp-bar__fill" style={{ width: `${percent}%` }} />
    </div>
  );
}