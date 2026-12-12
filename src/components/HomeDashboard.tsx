import type { FocusSession, StudyPlace, UserProfile } from '../types';
import { STUDENT_AVATAR_IMAGE } from '../data/studyPlaces';
import { SafeImage } from './SafeImage';

interface HomeDashboardProps {
  profile: UserProfile;
  sessions: FocusSession[];
  nearbyCount: number;
  activeStudySpot: StudyPlace;
  isDemoMode: boolean;
  onJumpToTimer: (presetMins?: number) => void;
  onOpenPlaces: () => void;
  onAcceptChallenge: () => void;
  onOpenAuth: () => void;
  onSignOut: () => void;
}

const BADGE_CATALOG = [
  {
    id: 'deep-worker',
    title: 'Deep Worker',
    subtitle: '4h+ week',
    icon: 'psychology',
    colorClass: 'text-dark-primary',
  },
  {
    id: 'scroll-beater',
    title: 'Scroll Beater',
    subtitle: '12d clean',
    icon: 'shield',
    colorClass: 'text-dark-tertiary',
  },
  {
    id: 'early-bird',
    title: 'Early Bird',
    subtitle: 'Pre-8 AM',
    icon: 'wb_twilight',
    colorClass: 'text-dark-amber',
  },
];

export function HomeDashboard({
  profile,
  sessions,
  nearbyCount,
  activeStudySpot,
  isDemoMode,
  onJumpToTimer,
  onOpenPlaces,
  onAcceptChallenge,
  onOpenAuth,
  onSignOut,
}: HomeDashboardProps) {
  const firstName = profile.displayName.split(' ')[0] || 'Hamza';
  const progressPct = Math.min(
    100,
    Math.round((profile.todayFocusMins / Math.max(1, profile.dailyGoalMins)) * 100),
  );
  const remainingMins = Math.max(0, profile.dailyGoalMins - profile.todayFocusMins);
  const circumference = 2 * Math.PI * 34; // ~213.6
  const strokeDashoffset = circumference * (1 - progressPct / 100);

  const todayWeekday = new Intl.DateTimeFormat('en-US', { weekday: 'long' }).format(new Date());

  return (
    <div className="flex flex-col gap-6">
      {/* Top Greeting & Stats Header */}
      <header className="flex flex-col gap-3">
        <div className="flex items-center justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <SafeImage
              src={profile.photoUrl || STUDENT_AVATAR_IMAGE}
              alt={`${profile.displayName} profile photo`}
              className="w-12 h-12 rounded-full object-cover border border-dark-outline-variant shrink-0"
              fallbackIcon="person"
            />
            <div className="min-w-0">
              <p className="font-body text-xs text-dark-on-surface-variant">
                {todayWeekday} · Islamabad
              </p>
              <h1 className="font-headline text-2xl font-bold text-dark-on-surface truncate">
                Salam, {firstName}
              </h1>
            </div>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <div className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl bg-dark-surface-container border border-dark-outline-variant">
              <span
                className="material-symbols-outlined text-dark-primary text-base"
                style={{ fontVariationSettings: "'FILL' 1" }}
                aria-hidden="true"
              >
                bolt
              </span>
              <span className="font-mono text-sm font-semibold text-dark-on-surface tabular-nums whitespace-nowrap">
                {profile.xp.toLocaleString()} XP
              </span>
            </div>
            <button
              type="button"
              onClick={isDemoMode ? onOpenAuth : onSignOut}
              className="lg:hidden min-h-[44px] px-3 rounded-xl bg-dark-surface-container-low border border-dark-outline-variant font-label text-xs font-semibold text-dark-on-surface-variant hover:text-dark-on-surface whitespace-nowrap"
            >
              {isDemoMode ? 'Sign In' : 'Sign Out'}
            </button>
          </div>
        </div>

        {/* Streak & Level Metadata Row */}
        <div className="flex items-center gap-4 flex-wrap text-xs">
          <div className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-dark-amber-container text-dark-on-amber-container">
            <span
              className="material-symbols-outlined text-dark-amber text-base"
              style={{ fontVariationSettings: "'FILL' 1" }}
              aria-hidden="true"
            >
              local_fire_department
            </span>
            <span className="font-label font-semibold tabular-nums">
              {profile.streakDays}-Day Streak
            </span>
          </div>

          <div className="inline-flex items-center gap-1.5 text-dark-on-surface-variant font-label font-medium">
            <span className="material-symbols-outlined text-dark-tertiary text-base" aria-hidden="true">
              verified
            </span>
            <span>
              Level {profile.level} · {profile.levelTitle}
            </span>
          </div>
        </div>
      </header>

      {/* Responsive 2-Column Main Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        {/* Left Primary Column */}
        <div className="lg:col-span-7 flex flex-col gap-5">
          {/* Daily Goal Progress Card */}
          <section aria-label="Daily study goal">
            <article className="p-5 rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant flex flex-col gap-4">
              <div className="flex items-center justify-between gap-4">
                <div className="flex flex-col gap-1">
                  <span className="font-label text-xs font-semibold tracking-wide text-dark-primary">
                    TODAY&apos;S FOCUS GOAL
                  </span>
                  <h2 className="font-headline text-xl sm:text-2xl font-bold text-dark-on-surface tabular-nums">
                    {profile.todayFocusMins} / {profile.dailyGoalMins} mins
                  </h2>
                  <p className="font-body text-xs sm:text-sm text-dark-on-surface-variant">
                    {remainingMins > 0
                      ? `${remainingMins}m left to lock your daily streak`
                      : 'Daily focus goal locked in — keep the momentum!'}
                  </p>
                </div>

                {/* Progress Ring */}
                <div className="relative w-20 h-20 flex items-center justify-center shrink-0">
                  <svg className="w-20 h-20 -rotate-90" viewBox="0 0 80 80" aria-hidden="true">
                    <circle
                      cx="40"
                      cy="40"
                      r="34"
                      stroke="currentColor"
                      strokeWidth="7"
                      fill="none"
                      className="text-dark-surface-container-highest"
                    />
                    <circle
                      cx="40"
                      cy="40"
                      r="34"
                      stroke="currentColor"
                      strokeWidth="7"
                      fill="none"
                      strokeLinecap="round"
                      strokeDasharray={circumference}
                      strokeDashoffset={strokeDashoffset}
                      className="text-dark-tertiary transition-all duration-300"
                    />
                  </svg>
                  <span className="absolute font-mono text-sm font-semibold text-dark-on-surface tabular-nums">
                    {progressPct}%
                  </span>
                </div>
              </div>

              <button
                type="button"
                onClick={() => onJumpToTimer(25)}
                className="w-full inline-flex items-center justify-center gap-2 min-h-[48px] px-4 rounded-xl bg-dark-primary text-dark-on-primary font-label text-sm font-semibold transition-opacity hover:opacity-90 active:scale-[0.99] whitespace-nowrap"
              >
                <span className="material-symbols-outlined text-lg" aria-hidden="true">
                  play_arrow
                </span>
                <span>Jump to 25m Timer</span>
              </button>
            </article>
          </section>

          {/* Quick Action Shortcuts */}
          <section aria-label="Quick actions" className="grid grid-cols-2 gap-3">
            <button
              type="button"
              onClick={() => onJumpToTimer()}
              className="p-4 rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant flex flex-col items-start text-left gap-2.5 min-h-[48px] hover:bg-dark-surface-container transition-colors"
            >
              <div className="w-10 h-10 rounded-xl bg-dark-primary-container text-dark-on-primary-container flex items-center justify-center">
                <span className="material-symbols-outlined" aria-hidden="true">
                  timer
                </span>
              </div>
              <div>
                <h3 className="font-title text-base font-semibold text-dark-on-surface">
                  Start Timer
                </h3>
                <p className="font-body text-xs text-dark-on-surface-variant">Anti-scroll lock</p>
              </div>
            </button>

            <button
              type="button"
              onClick={onOpenPlaces}
              className="p-4 rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant flex flex-col items-start text-left gap-2.5 min-h-[48px] hover:bg-dark-surface-container transition-colors"
            >
              <div className="w-10 h-10 rounded-xl bg-dark-secondary-container text-dark-on-secondary-container flex items-center justify-center">
                <span className="material-symbols-outlined" aria-hidden="true">
                  location_on
                </span>
              </div>
              <div>
                <h3 className="font-title text-base font-semibold text-dark-on-surface">
                  Study Spots
                </h3>
                <p className="font-body text-xs text-dark-on-surface-variant">
                  {nearbyCount} nearby in ISB
                </p>
              </div>
            </button>
          </section>

          {/* Daily Challenge Card */}
          <section aria-label="Daily challenge">
            <article className="p-5 rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant flex flex-col gap-4">
              <header className="flex items-start justify-between gap-3">
                <div className="flex flex-col gap-1">
                  <span className="font-label text-xs font-semibold tracking-wide text-dark-amber">
                    DAILY CHALLENGE
                  </span>
                  <h2 className="font-title text-lg font-semibold text-dark-on-surface">
                    Zero-Switch Deep Work
                  </h2>
                  <p className="font-body text-sm text-dark-on-surface-variant">
                    Finish one 45m block without leaving the app.
                  </p>
                </div>
                <span className="shrink-0 px-3 py-1 rounded-lg bg-dark-amber-container text-dark-on-amber-container font-mono text-xs font-medium tabular-nums">
                  +150 XP
                </span>
              </header>

              <footer className="flex items-center justify-between gap-4">
                <span className="font-mono text-xs text-dark-on-surface-variant tabular-nums">
                  {profile.challengeCompleted ? '1 / 1 session' : '0 / 1 session'}
                </span>

                {profile.challengeCompleted ? (
                  <span className="min-h-[48px] px-4 rounded-xl bg-dark-tertiary-container text-dark-on-tertiary-container font-label text-sm font-semibold inline-flex items-center gap-1.5">
                    <span className="material-symbols-outlined text-base" aria-hidden="true">
                      check_circle
                    </span>
                    <span>Completed</span>
                  </span>
                ) : profile.challengeAccepted ? (
                  <button
                    type="button"
                    onClick={() => onJumpToTimer(45)}
                    className="min-h-[48px] px-4 rounded-xl bg-dark-tertiary-container text-dark-on-tertiary-container font-label text-sm font-semibold hover:opacity-90 transition-opacity whitespace-nowrap"
                  >
                    Challenge Active · Start 45m
                  </button>
                ) : (
                  <button
                    type="button"
                    onClick={onAcceptChallenge}
                    className="min-h-[48px] px-4 rounded-xl bg-dark-surface-container-high border border-dark-outline-variant text-dark-on-surface font-label text-sm font-semibold hover:bg-dark-surface-bright transition-colors whitespace-nowrap"
                  >
                    Start Challenge
                  </button>
                )}
              </footer>
            </article>
          </section>
        </div>

        {/* Right Secondary Column: Badges & Session History */}
        <div className="lg:col-span-5 flex flex-col gap-5">
          {/* Active Badges Strip */}
          <section aria-label="Active badges" className="flex flex-col gap-3">
            <div className="flex items-center justify-between">
              <h2 className="font-title text-base font-semibold text-dark-on-surface">
                Active Badges
              </h2>
              <span className="font-label text-xs text-dark-on-surface-variant tabular-nums">
                {profile.badges.length} earned
              </span>
            </div>
            <div className="grid grid-cols-3 gap-2.5">
              {BADGE_CATALOG.map((badge) => (
                <div
                  key={badge.id}
                  className="p-3 rounded-xl bg-dark-surface-container-low border border-dark-outline-variant flex flex-col items-center text-center gap-1.5"
                >
                  <span
                    className={`material-symbols-outlined text-2xl ${badge.colorClass}`}
                    style={{ fontVariationSettings: "'FILL' 1" }}
                    aria-hidden="true"
                  >
                    {badge.icon}
                  </span>
                  <span className="font-label text-xs font-semibold text-dark-on-surface">
                    {badge.title}
                  </span>
                  <span className="font-body text-[11px] text-dark-on-surface-variant">
                    {badge.subtitle}
                  </span>
                </div>
              ))}
            </div>
          </section>

          {/* Active Geofence & Recent Focus Log */}
          <section
            aria-label="Recent focus sessions"
            className="p-5 rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant flex flex-col gap-4"
          >
            <div className="flex items-center justify-between gap-2">
              <h2 className="font-title text-base font-semibold text-dark-on-surface">
                Recent Focus Blocks
              </h2>
              <button
                type="button"
                onClick={onOpenPlaces}
                className="font-label text-xs font-semibold text-dark-primary hover:underline whitespace-nowrap"
              >
                {activeStudySpot.sector}
              </button>
            </div>

            {sessions.length === 0 ? (
              <p className="font-body text-sm text-dark-on-surface-variant">
                Complete a focus timer block to record your first verified study session.
              </p>
            ) : (
              <div className="flex flex-col divide-y divide-dark-outline-variant">
                {sessions.slice(0, 4).map((sess) => (
                  <div key={sess.id} className="py-3 first:pt-0 last:pb-0 flex items-center justify-between gap-3">
                    <div className="min-w-0">
                      <p className="font-title text-sm font-semibold text-dark-on-surface truncate">
                        {sess.subject}
                      </p>
                      <p className="font-body text-xs text-dark-on-surface-variant truncate">
                        {sess.placeName} · {sess.durationMins}m · {sess.completedAtLabel}
                      </p>
                    </div>
                    <span
                      className={`font-mono text-xs font-semibold tabular-nums shrink-0 ${
                        sess.status === 'completed' ? 'text-dark-tertiary' : 'text-dark-error'
                      }`}
                    >
                      {sess.status === 'completed' ? `+${sess.xpEarned} XP` : 'Ended early'}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </section>
        </div>
      </div>
    </div>
  );
}
