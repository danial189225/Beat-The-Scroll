import type { ReactNode } from 'react';
import type { AppTab, StudyPlace, UserProfile } from '../types';

interface NavigationShellProps {
  activeTab: AppTab;
  onSelectTab: (tab: AppTab) => void;
  profile: UserProfile;
  activeStudySpot: StudyPlace;
  isDemoMode: boolean;
  onSignOut: () => void;
  onOpenAuth: () => void;
  children: ReactNode;
}

const NAV_ITEMS: { id: AppTab; label: string; icon: string }[] = [
  { id: 'home', label: 'Home', icon: 'home' },
  { id: 'timer', label: 'Timer', icon: 'timer' },
  { id: 'places', label: 'Places', icon: 'explore' },
  { id: 'favourites', label: 'Favourites', icon: 'bookmark' },
];

export function NavigationShell({
  activeTab,
  onSelectTab,
  profile,
  activeStudySpot,
  isDemoMode,
  onSignOut,
  onOpenAuth,
  children,
}: NavigationShellProps) {
  return (
    <div className="min-h-screen w-full bg-dark-surface text-dark-on-surface flex flex-col lg:flex-row">
      {/* Desktop Sidebar Navigation Rail */}
      <aside className="hidden lg:flex lg:flex-col lg:w-72 lg:shrink-0 lg:sticky lg:top-0 lg:h-screen bg-dark-surface-container-low border-r border-dark-outline-variant p-6 justify-between">
        <div className="flex flex-col gap-8">
          {/* Brand Wordmark */}
          <div className="flex items-center justify-between">
            <span className="font-headline text-lg font-bold tracking-tight text-dark-on-surface whitespace-nowrap">
              BEAT THE SCROLL
            </span>
          </div>

          {/* Primary Nav Links */}
          <nav aria-label="Main navigation" className="flex flex-col gap-2">
            {NAV_ITEMS.map((item) => {
              const active = activeTab === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => onSelectTab(item.id)}
                  aria-current={active ? 'page' : undefined}
                  className={`w-full min-h-[48px] px-4 rounded-xl flex items-center gap-3 font-label text-sm font-semibold transition-colors whitespace-nowrap ${
                    active
                      ? 'bg-dark-primary-container text-dark-on-primary-container'
                      : 'text-dark-on-surface-variant hover:bg-dark-surface-container hover:text-dark-on-surface'
                  }`}
                >
                  <span
                    className="material-symbols-outlined text-xl"
                    style={active ? { fontVariationSettings: "'FILL' 1" } : undefined}
                    aria-hidden="true"
                  >
                    {item.icon}
                  </span>
                  <span>{item.label}</span>
                </button>
              );
            })}
          </nav>

          {/* Active Geofence Spot Summary */}
          <div className="p-4 rounded-xl bg-dark-surface-container border border-dark-outline-variant flex flex-col gap-1.5">
            <span className="font-label text-xs font-semibold text-dark-tertiary">
              ACTIVE STUDY SPOT
            </span>
            <p className="font-title text-sm font-semibold text-dark-on-surface truncate">
              {activeStudySpot.name}
            </p>
            <p className="font-body text-xs text-dark-on-surface-variant">
              {activeStudySpot.sector} · +20% Geofence XP
            </p>
          </div>
        </div>

        {/* User Profile & Auth Action */}
        <div className="flex flex-col gap-3 pt-4 border-t border-dark-outline-variant">
          <div className="flex items-center justify-between gap-2">
            <div className="min-w-0">
              <p className="font-title text-sm font-semibold text-dark-on-surface truncate">
                {profile.displayName}
              </p>
              <p className="font-mono text-xs text-dark-primary tabular-nums">
                {profile.xp.toLocaleString()} XP · Level {profile.level}
              </p>
            </div>
          </div>

          {isDemoMode ? (
            <button
              type="button"
              onClick={onOpenAuth}
              className="w-full min-h-[44px] px-4 rounded-xl bg-dark-primary text-dark-on-primary font-label text-sm font-semibold hover:opacity-90 transition-opacity whitespace-nowrap"
            >
              Sign in with Google
            </button>
          ) : (
            <button
              type="button"
              onClick={onSignOut}
              className="w-full min-h-[44px] px-4 rounded-xl bg-dark-surface-container-high border border-dark-outline-variant text-dark-on-surface font-label text-sm font-semibold hover:bg-dark-surface-bright transition-colors whitespace-nowrap"
            >
              Sign Out
            </button>
          )}
        </div>
      </aside>

      {/* Main Scrollable Content Area */}
      <div className="flex-1 min-w-0 pb-24 lg:pb-10">
        <div className="w-full max-w-md lg:max-w-5xl mx-auto px-4 sm:px-6 lg:px-10 pt-5 sm:pt-6">
          {children}
        </div>
      </div>

      {/* Mobile Material 3 Bottom Navigation Bar */}
      <nav
        aria-label="Main navigation"
        className="lg:hidden fixed bottom-0 left-0 right-0 z-30 bg-dark-surface-container-low/95 backdrop-blur-md border-t border-dark-outline-variant px-2 py-1.5"
      >
        <div className="max-w-md mx-auto grid grid-cols-4 gap-1">
          {NAV_ITEMS.map((item) => {
            const active = activeTab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => onSelectTab(item.id)}
                aria-current={active ? 'page' : undefined}
                className={`min-h-[48px] flex flex-col items-center justify-center gap-1 py-1 transition-colors ${
                  active
                    ? 'text-dark-primary'
                    : 'text-dark-on-surface-variant hover:text-dark-on-surface'
                }`}
              >
                <span
                  className={`px-4 py-1 rounded-full flex items-center justify-center transition-colors ${
                    active ? 'bg-dark-primary-container text-dark-on-primary-container' : ''
                  }`}
                >
                  <span
                    className="material-symbols-outlined text-lg"
                    style={active ? { fontVariationSettings: "'FILL' 1" } : undefined}
                    aria-hidden="true"
                  >
                    {item.icon}
                  </span>
                </span>
                <span className="font-label text-[11px] font-medium whitespace-nowrap">
                  {item.label}
                </span>
              </button>
            );
          })}
        </div>
      </nav>
    </div>
  );
}
