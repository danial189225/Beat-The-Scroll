import { useEffect, useRef, useState } from 'react';
import type { StudyPlace } from '../types';

interface FocusTimerProps {
  xp: number;
  activeStudySpot: StudyPlace;
  allSpots: StudyPlace[];
  initialDurationMins: number;
  challengeAccepted: boolean;
  onSelectStudySpot: (spot: StudyPlace) => void;
  onCompleteSession: (payload: {
    subject: string;
    durationMins: number;
    xpEarned: number;
    geofenceBonus: boolean;
    uninterrupted: boolean;
  }) => void;
  onAbandonSession: (payload: { subject: string; durationMins: number }) => void;
}

const SUBJECTS = ['Data Structures', 'Database Systems', 'Calculus', 'Algorithms'];
const PRESETS = [25, 45, 60];

function formatTime(sec: number): string {
  const m = Math.floor(sec / 60);
  const s = sec % 60;
  return `${m < 10 ? '0' : ''}${m}:${s < 10 ? '0' : ''}${s}`;
}

export function FocusTimer({
  xp,
  activeStudySpot,
  allSpots,
  initialDurationMins,
  challengeAccepted,
  onSelectStudySpot,
  onCompleteSession,
  onAbandonSession,
}: FocusTimerProps) {
  const [selectedSubject, setSelectedSubject] = useState(SUBJECTS[0]);
  const [durationMins, setDurationMins] = useState(initialDurationMins || 45);
  const [isCustomMode, setIsCustomMode] = useState(
    !PRESETS.includes(initialDurationMins || 45),
  );
  const [customInput, setCustomInput] = useState(String(initialDurationMins || 30));
  const [remainingSeconds, setRemainingSeconds] = useState((initialDurationMins || 45) * 60);
  const [isRunning, setIsRunning] = useState(false);
  const [hasStarted, setHasStarted] = useState(false);
  const [bonusForfeited, setBonusForfeited] = useState(false);
  const [spotPickerOpen, setSpotPickerOpen] = useState(false);
  const [endConfirmOpen, setEndConfirmOpen] = useState(false);
  const [completionBanner, setCompletionBanner] = useState<{
    xpEarned: number;
    subject: string;
    durationMins: number;
  } | null>(null);
  const [lastSyncLabel, setLastSyncLabel] = useState(() =>
    new Date().toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit', timeZone: 'UTC' }),
  );

  const sessionTokenRef = useRef<string>(
    `tok_${Math.random().toString(36).slice(2, 8).toUpperCase()}`,
  );

  // Sync preset if user clicked "Jump to 25m Timer" or "Start 45m" from Home
  useEffect(() => {
    if (!isRunning && !hasStarted && initialDurationMins) {
      setDurationMins(initialDurationMins);
      setRemainingSeconds(initialDurationMins * 60);
      setIsCustomMode(!PRESETS.includes(initialDurationMins));
    }
  }, [initialDurationMins, isRunning, hasStarted]);

  // Real Strict Focus Lock: auto-pause & forfeit geofence bonus on tab switch
  useEffect(() => {
    function handleVisibilityChange() {
      if (document.hidden && isRunning) {
        setIsRunning(false);
        setBonusForfeited(true);
      }
    }
    document.addEventListener('visibilitychange', handleVisibilityChange);
    return () => document.removeEventListener('visibilitychange', handleVisibilityChange);
  }, [isRunning]);

  // Countdown tick
  useEffect(() => {
    if (!isRunning) return;
    const interval = window.setInterval(() => {
      setRemainingSeconds((prev) => {
        if (prev <= 1) {
          window.clearInterval(interval);
          setIsRunning(false);
          setHasStarted(false);

          const baseXp = durationMins;
          const geofenceApplied = !bonusForfeited;
          const geofenceExtra = geofenceApplied ? Math.round(baseXp * 0.2) : 0;
          const totalXp = baseXp + geofenceExtra;

          onCompleteSession({
            subject: selectedSubject,
            durationMins,
            xpEarned: totalXp,
            geofenceBonus: geofenceApplied,
            uninterrupted: !bonusForfeited,
          });

          setCompletionBanner({
            xpEarned: totalXp,
            subject: selectedSubject,
            durationMins,
          });
          setLastSyncLabel(
            new Date().toLocaleTimeString('en-GB', {
              hour: '2-digit',
              minute: '2-digit',
              timeZone: 'UTC',
            }),
          );
          sessionTokenRef.current = `tok_${Math.random().toString(36).slice(2, 8).toUpperCase()}`;
          return durationMins * 60;
        }
        return prev - 1;
      });
    }, 1000);

    return () => window.clearInterval(interval);
  }, [isRunning, durationMins, bonusForfeited, selectedSubject, onCompleteSession]);

  function selectDurationPreset(mins: number) {
    if (isRunning) return;
    setIsCustomMode(false);
    setDurationMins(mins);
    setRemainingSeconds(mins * 60);
    setHasStarted(false);
    setBonusForfeited(false);
    setCompletionBanner(null);
  }

  function applyCustomDuration(rawValue: string) {
    setCustomInput(rawValue);
    if (isRunning) return;
    const parsed = Math.max(5, Math.min(180, Number.parseInt(rawValue || '15', 10) || 15));
    setDurationMins(parsed);
    setRemainingSeconds(parsed * 60);
    setHasStarted(false);
    setBonusForfeited(false);
    setCompletionBanner(null);
  }

  function handleToggleTimer() {
    setCompletionBanner(null);
    if (!isRunning) {
      setHasStarted(true);
      setIsRunning(true);
      setLastSyncLabel(
        new Date().toLocaleTimeString('en-GB', {
          hour: '2-digit',
          minute: '2-digit',
          timeZone: 'UTC',
        }),
      );
    } else {
      setIsRunning(false);
    }
  }

  function handleConfirmAbandon() {
    setIsRunning(false);
    setHasStarted(false);
    setBonusForfeited(false);
    setEndConfirmOpen(false);
    setRemainingSeconds(durationMins * 60);
    onAbandonSession({ subject: selectedSubject, durationMins });
  }

  const totalSeconds = durationMins * 60;
  const progress = totalSeconds > 0 ? 1 - remainingSeconds / totalSeconds : 0;
  const circumference = 2 * Math.PI * 112; // ~703.7
  const strokeDashoffset = circumference * (1 - progress);
  const potentialGeofenceXp = bonusForfeited ? 0 : Math.round(durationMins * 0.2);

  return (
    <div className="flex flex-col gap-5">
      {/* Top Context Header */}
      <header className="flex flex-col gap-3">
        <div className="flex items-center justify-between gap-3">
          <h1 className="font-headline text-2xl font-bold text-dark-on-surface">Focus Timer</h1>
          <span className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-dark-surface-container border border-dark-outline-variant font-mono text-xs font-semibold text-dark-amber tabular-nums">
            <span
              className="material-symbols-outlined text-base"
              style={{ fontVariationSettings: "'FILL' 1" }}
              aria-hidden="true"
            >
              bolt
            </span>
            {xp.toLocaleString()} XP
          </span>
        </div>

        {/* Active Study Location Geofence Banner */}
        <div className="relative">
          <button
            type="button"
            onClick={() => setSpotPickerOpen((o) => !o)}
            className="w-full inline-flex items-center justify-between gap-2 px-3.5 py-2.5 rounded-xl bg-dark-tertiary-container text-dark-on-tertiary-container text-left transition-opacity hover:opacity-95"
          >
            <span className="inline-flex items-center gap-2 min-w-0">
              <span
                className="material-symbols-outlined text-lg shrink-0"
                style={{ fontVariationSettings: "'FILL' 1" }}
                aria-hidden="true"
              >
                location_on
              </span>
              <span className="font-label text-xs font-semibold truncate">
                Studying at: {activeStudySpot.name} ·{' '}
                {bonusForfeited ? 'Geofence Bonus Forfeited' : '+20% Geofence XP'}
              </span>
            </span>
            <span className="material-symbols-outlined text-lg shrink-0" aria-hidden="true">
              {spotPickerOpen ? 'expand_less' : 'expand_more'}
            </span>
          </button>

          {spotPickerOpen ? (
            <div className="mt-2 p-2 rounded-xl bg-dark-surface-container-low border border-dark-outline-variant flex flex-col gap-1">
              {allSpots.map((spot) => (
                <button
                  key={spot.id}
                  type="button"
                  onClick={() => {
                    onSelectStudySpot(spot);
                    setSpotPickerOpen(false);
                  }}
                  className={`min-h-[44px] px-3 rounded-lg flex items-center justify-between text-left text-xs font-label transition-colors ${
                    spot.id === activeStudySpot.id
                      ? 'bg-dark-primary-container text-dark-on-primary-container font-semibold'
                      : 'text-dark-on-surface hover:bg-dark-surface-container'
                  }`}
                >
                  <span className="truncate">{spot.name}</span>
                  <span className="font-mono text-dark-on-surface-variant shrink-0 ml-2">
                    {spot.sector}
                  </span>
                </button>
              ))}
            </div>
          ) : null}
        </div>

        {/* Subject Tag Selector */}
        <div className="flex items-center gap-2 overflow-x-auto py-1" role="group" aria-label="Subject tag">
          {SUBJECTS.map((subj) => {
            const active = selectedSubject === subj;
            return (
              <button
                key={subj}
                type="button"
                onClick={() => setSelectedSubject(subj)}
                aria-pressed={active}
                className={`shrink-0 min-h-[44px] px-4 rounded-xl border font-label text-xs font-semibold transition-colors whitespace-nowrap ${
                  active
                    ? 'bg-dark-primary-container text-dark-on-primary-container border-dark-primary'
                    : 'bg-dark-surface-container-low text-dark-on-surface-variant border-dark-outline-variant hover:text-dark-on-surface'
                }`}
              >
                {subj}
              </button>
            );
          })}
        </div>
      </header>

      {/* Completion Feedback Banner */}
      {completionBanner ? (
        <div
          role="status"
          className="p-4 rounded-2xl bg-dark-tertiary-container text-dark-on-tertiary-container flex items-center justify-between gap-3"
        >
          <div className="flex items-center gap-3">
            <span className="material-symbols-outlined text-2xl" aria-hidden="true">
              task_alt
            </span>
            <div>
              <p className="font-title text-sm font-semibold">
                {completionBanner.durationMins}m {completionBanner.subject} Complete
              </p>
              <p className="font-body text-xs">
                Earned +{completionBanner.xpEarned} XP and updated your daily focus streak.
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => setCompletionBanner(null)}
            aria-label="Dismiss completion notice"
            className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-lg hover:bg-black/15"
          >
            <span className="material-symbols-outlined text-lg" aria-hidden="true">
              close
            </span>
          </button>
        </div>
      ) : null}

      {/* Main Layout: Countdown Ring + Controls & Integrity */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-center">
        {/* Countdown Ring */}
        <section
          aria-label="Countdown timer"
          className="lg:col-span-6 flex flex-col items-center justify-center py-2"
        >
          <div className="relative w-64 h-64 sm:w-72 sm:h-72 flex items-center justify-center">
            <svg className="w-full h-full -rotate-90" viewBox="0 0 256 256" aria-hidden="true">
              <defs>
                <linearGradient id="cyan-indigo-ring" x1="0%" y1="0%" x2="100%" y2="100%">
                  <stop offset="0%" stopColor="#22D3EE" />
                  <stop offset="100%" stopColor="#3B82F6" />
                </linearGradient>
              </defs>
              <circle
                cx="128"
                cy="128"
                r="112"
                stroke="currentColor"
                strokeWidth="12"
                fill="none"
                className="text-dark-surface-container-low"
              />
              <circle
                cx="128"
                cy="128"
                r="112"
                stroke="url(#cyan-indigo-ring)"
                strokeWidth="12"
                fill="none"
                strokeLinecap="round"
                strokeDasharray={circumference}
                strokeDashoffset={strokeDashoffset}
                className="transition-all duration-300"
              />
            </svg>
            <div className="absolute flex flex-col items-center gap-1.5 text-center px-6">
              <span className="px-3 py-1 rounded-lg bg-dark-surface-container text-dark-primary font-label text-xs font-semibold tabular-nums">
                {durationMins}m Goal
              </span>
              <span className="font-mono text-4xl sm:text-[44px] leading-none font-bold text-dark-on-surface tabular-nums">
                {formatTime(remainingSeconds)}
              </span>
              <span className="font-body text-xs text-dark-on-surface-variant text-balance">
                +{durationMins + potentialGeofenceXp} XP · Token {sessionTokenRef.current}
              </span>
            </div>
          </div>
        </section>

        {/* Controls & Integrity Column */}
        <div className="lg:col-span-6 flex flex-col gap-4">
          {/* Duration Selector Chips */}
          <section aria-label="Session duration" className="flex flex-col gap-2.5">
            <div className="grid grid-cols-4 gap-2">
              {PRESETS.map((mins) => {
                const active = !isCustomMode && durationMins === mins;
                return (
                  <button
                    key={mins}
                    type="button"
                    disabled={isRunning}
                    onClick={() => selectDurationPreset(mins)}
                    aria-pressed={active}
                    className={`min-h-[48px] rounded-xl border font-mono text-sm font-semibold tabular-nums transition-colors disabled:opacity-60 ${
                      active
                        ? 'bg-dark-primary-container text-dark-on-primary-container border-dark-primary'
                        : 'bg-dark-surface-container-low text-dark-on-surface-variant border-dark-outline-variant hover:text-dark-on-surface'
                    }`}
                  >
                    {mins}m
                  </button>
                );
              })}

              <button
                type="button"
                disabled={isRunning}
                onClick={() => {
                  setIsCustomMode(true);
                  applyCustomDuration(customInput);
                }}
                aria-pressed={isCustomMode}
                className={`min-h-[48px] rounded-xl border font-label text-xs font-semibold transition-colors disabled:opacity-60 ${
                  isCustomMode
                    ? 'bg-dark-primary-container text-dark-on-primary-container border-dark-primary'
                    : 'bg-dark-surface-container-low text-dark-on-surface-variant border-dark-outline-variant hover:text-dark-on-surface'
                }`}
              >
                Custom
              </button>
            </div>

            {isCustomMode ? (
              <div className="p-3.5 rounded-xl bg-dark-surface-container-low border border-dark-outline-variant flex items-center justify-between gap-3">
                <label htmlFor="custom-minutes" className="font-label text-xs font-semibold text-dark-on-surface">
                  Custom Minutes (5–180)
                </label>
                <input
                  id="custom-minutes"
                  type="number"
                  min={5}
                  max={180}
                  disabled={isRunning}
                  value={customInput}
                  onChange={(e) => applyCustomDuration(e.target.value)}
                  className="w-24 min-h-[40px] px-3 rounded-lg bg-dark-surface-container border border-dark-outline-variant text-dark-on-surface font-mono text-sm text-center tabular-nums focus:border-dark-primary focus:outline-none"
                />
              </div>
            ) : null}
          </section>

          {/* Anti-Cheat & Integrity Status Card */}
          <section aria-label="Anti-cheat integrity status">
            <article className="p-4 rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant flex flex-col gap-3">
              <div className="flex items-start gap-3">
                <span
                  className={`material-symbols-outlined text-xl shrink-0 ${
                    bonusForfeited ? 'text-dark-amber' : 'text-dark-tertiary'
                  }`}
                  style={{ fontVariationSettings: "'FILL' 1" }}
                  aria-hidden="true"
                >
                  {bonusForfeited ? 'warning' : 'verified_user'}
                </span>
                <div>
                  <h2 className="font-label text-xs font-semibold text-dark-on-surface">
                    {bonusForfeited ? 'Focus Lock Triggered — Timer Paused' : 'Strict Focus Lock Active'}
                  </h2>
                  <p className="font-body text-xs text-dark-on-surface-variant mt-0.5">
                    {bonusForfeited
                      ? 'Tab switch detected. Geofence bonus XP is forfeited for this block, but you can resume for base XP.'
                      : 'Leaving the app pauses timer & forfeits bonus XP.'}
                  </p>
                </div>
              </div>

              <div className="flex items-center justify-between pt-2.5 border-t border-dark-outline-variant text-xs">
                <span className="inline-flex items-center gap-1.5 font-mono text-dark-tertiary tabular-nums">
                  <span className="material-symbols-outlined text-sm" aria-hidden="true">
                    schedule
                  </span>
                  Last Sync · {lastSyncLabel} UTC
                </span>
                <span className="font-label text-dark-outline">
                  {challengeAccepted && durationMins >= 45 ? 'Challenge Eligible' : 'Tamper Guard'}
                </span>
              </div>
            </article>
          </section>

          {/* Primary Controls: Start / Pause / Resume / End Session */}
          <section aria-label="Timer controls" className="grid grid-cols-2 gap-3">
            <button
              type="button"
              onClick={handleToggleTimer}
              className="min-h-[48px] px-4 rounded-xl bg-dark-primary text-dark-on-primary font-label text-sm font-semibold inline-flex items-center justify-center gap-2 transition-opacity hover:opacity-90 whitespace-nowrap"
            >
              <span className="material-symbols-outlined text-lg" aria-hidden="true">
                {isRunning ? 'pause' : 'play_arrow'}
              </span>
              <span>{isRunning ? 'Pause' : hasStarted ? 'Resume' : 'Start'}</span>
            </button>

            <button
              type="button"
              disabled={!hasStarted && remainingSeconds === totalSeconds}
              onClick={() => setEndConfirmOpen(true)}
              className="min-h-[48px] px-4 rounded-xl bg-dark-surface-container-high border border-dark-outline-variant text-dark-on-surface font-label text-sm font-semibold inline-flex items-center justify-center gap-2 hover:bg-dark-surface-bright transition-colors disabled:opacity-50 whitespace-nowrap"
            >
              <span className="material-symbols-outlined text-dark-error text-lg" aria-hidden="true">
                stop_circle
              </span>
              <span>End Session</span>
            </button>
          </section>
        </div>
      </div>

      {/* Abandon Session Confirmation Dialog */}
      {endConfirmOpen ? (
        <div className="fixed inset-0 z-40 bg-black/75 backdrop-blur-sm flex items-center justify-center px-4">
          <div
            role="dialog"
            aria-modal="true"
            aria-labelledby="confirm-title"
            className="w-full max-w-sm rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant p-6 flex flex-col gap-4"
          >
            <div className="flex items-center gap-2.5">
              <span
                className="material-symbols-outlined text-dark-amber text-2xl"
                style={{ fontVariationSettings: "'FILL' 1" }}
                aria-hidden="true"
              >
                warning
              </span>
              <h2 id="confirm-title" className="font-headline text-lg font-bold text-dark-on-surface">
                End Focus Session?
              </h2>
            </div>
            <p className="font-body text-sm text-dark-on-surface-variant">
              Ending early voids your +20% Geofence XP bonus and invalidates this session token.
            </p>
            <div className="grid grid-cols-2 gap-2.5 pt-1">
              <button
                type="button"
                onClick={() => setEndConfirmOpen(false)}
                className="min-h-[48px] px-4 rounded-xl bg-dark-primary text-dark-on-primary font-label text-sm font-semibold"
              >
                Keep Focusing
              </button>
              <button
                type="button"
                onClick={handleConfirmAbandon}
                className="min-h-[48px] px-4 rounded-xl bg-dark-error-container text-dark-on-error-container font-label text-sm font-semibold"
              >
                End Now
              </button>
            </div>
          </div>
        </div>
      ) : null}
    </div>
  );
}
