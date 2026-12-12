import { useState, type FormEvent } from 'react';
import {
  createUserWithEmailAndPassword,
  signInWithEmailAndPassword,
  signInWithPopup,
  updateProfile,
} from 'firebase/auth';
import { auth, googleProvider } from '../firebase';
import { HERO_WELCOME_IMAGE } from '../data/studyPlaces';
import { SafeImage } from './SafeImage';

interface LoginWelcomeProps {
  onContinueDemo: () => void;
}

export function LoginWelcome({ onContinueDemo }: LoginWelcomeProps) {
  const [sheetOpen, setSheetOpen] = useState(false);
  const [authMode, setAuthMode] = useState<'signin' | 'register'>('signin');
  const [studentName, setStudentName] = useState('');
  const [email, setEmail] = useState('hamza.tariq@seecs.edu.pk');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [emailError, setEmailError] = useState('');
  const [passwordError, setPasswordError] = useState('');
  const [authMessage, setAuthMessage] = useState<{ type: 'error' | 'info'; text: string } | null>(
    null,
  );
  const [loadingGoogle, setLoadingGoogle] = useState(false);
  const [loadingEmail, setLoadingEmail] = useState(false);

  function openAuthSheet(mode: 'signin' | 'register') {
    setAuthMode(mode);
    setEmailError('');
    setPasswordError('');
    setAuthMessage(null);
    setSheetOpen(true);
  }

  async function handleGoogleAuth() {
    setAuthMessage(null);
    setLoadingGoogle(true);
    try {
      await signInWithPopup(auth, googleProvider);
    } catch (err: unknown) {
      const code = (err as { code?: string })?.code || '';
      if (code === 'auth/popup-closed-by-user') {
        setAuthMessage({
          type: 'info',
          text: 'Google sign-in was cancelled. You can retry or continue in Demo Mode.',
        });
      } else {
        setAuthMessage({
          type: 'error',
          text:
            err instanceof Error
              ? err.message
              : 'Could not sign in with Google. Please try again.',
        });
      }
    } finally {
      setLoadingGoogle(false);
    }
  }

  async function handleEmailSubmit(e: FormEvent) {
    e.preventDefault();
    const trimmedEmail = email.trim();
    let valid = true;

    if (!trimmedEmail || !trimmedEmail.includes('@')) {
      setEmailError('Enter a valid email address.');
      valid = false;
    } else {
      setEmailError('');
    }

    if (!password || password.length < 6) {
      setPasswordError('Password must be at least 6 characters.');
      valid = false;
    } else {
      setPasswordError('');
    }

    if (!valid) return;

    setLoadingEmail(true);
    setAuthMessage(null);
    try {
      if (authMode === 'register') {
        const cred = await createUserWithEmailAndPassword(auth, trimmedEmail, password);
        if (studentName.trim()) {
          await updateProfile(cred.user, { displayName: studentName.trim().slice(0, 80) });
        }
      } else {
        await signInWithEmailAndPassword(auth, trimmedEmail, password);
      }
      setSheetOpen(false);
    } catch (err: unknown) {
      const code = (err as { code?: string })?.code || '';
      if (code === 'auth/operation-not-allowed') {
        setAuthMessage({
          type: 'info',
          text: 'Email/Password sign-in is not enabled in Firebase Console yet. Use "Sign in with Google" or enable Email/Password under Authentication > Sign-in method.',
        });
      } else if (
        code === 'auth/invalid-credential' ||
        code === 'auth/wrong-password' ||
        code === 'auth/user-not-found'
      ) {
        setAuthMessage({
          type: 'error',
          text: 'Incorrect email or password. Use Sign in with Google or check your credentials.',
        });
      } else {
        setAuthMessage({
          type: 'error',
          text: err instanceof Error ? err.message : 'Authentication failed.',
        });
      }
    } finally {
      setLoadingEmail(false);
    }
  }

  return (
    <div className="min-h-screen w-full bg-dark-surface text-dark-on-surface flex flex-col justify-center px-4 py-8 lg:px-10">
      <div className="w-full max-w-md lg:max-w-5xl mx-auto grid grid-cols-1 lg:grid-cols-2 gap-10 lg:gap-16 items-center">
        {/* Left / Top Hero Column */}
        <section className="flex flex-col items-center lg:items-start text-center lg:text-left gap-6">
          <div className="inline-flex items-center gap-2 text-dark-primary font-mono text-xs tracking-wide tabular-nums">
            <span
              className="material-symbols-outlined text-base"
              style={{ fontVariationSettings: "'FILL' 1" }}
              aria-hidden="true"
            >
              bolt
            </span>
            <span>CITE 2026 · ISLAMABAD</span>
          </div>

          {/* Hero Illustration inside circular dark-indigo backdrop */}
          <div className="relative w-56 h-56 sm:w-64 sm:h-64 rounded-full bg-dark-secondary-container p-2 border border-dark-outline-variant flex items-center justify-center shadow-lg shadow-black/30">
            <div className="w-full h-full rounded-full overflow-hidden bg-dark-surface-container flex items-center justify-center">
              <SafeImage
                src={HERO_WELCOME_IMAGE}
                alt="Student reading a book at a desk with a laptop, warm lamp, and plant"
                className="w-full h-full object-cover"
                fallbackIcon="menu_book"
                fallbackLabel="Deep Focus Study"
              />
            </div>
          </div>

          <header className="flex flex-col items-center lg:items-start gap-2 max-w-sm">
            <h1 className="font-headline text-[32px] leading-[38px] lg:text-[40px] lg:leading-[46px] font-bold tracking-tight uppercase text-dark-on-surface text-balance">
              BEAT THE SCROLL
            </h1>
            <p className="font-body text-sm sm:text-base text-dark-on-surface-variant text-pretty">
              Break the digital urge. Reclaim your study time.
            </p>
          </header>
        </section>

        {/* Right / Bottom Authentication Column */}
        <section
          aria-label="Sign in options"
          className="w-full rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant p-6 sm:p-8 flex flex-col gap-5"
        >
          <div className="flex flex-col gap-1">
            <h2 className="font-headline text-xl font-semibold text-dark-on-surface">
              Start Your Focus Streak
            </h2>
            <p className="font-body text-sm text-dark-on-surface-variant">
              Sync your XP, daily challenges, and saved Islamabad study spots.
            </p>
          </div>

          {authMessage ? (
            <div
              role="alert"
              className={`flex items-start gap-3 p-3.5 rounded-xl text-sm font-body ${
                authMessage.type === 'error'
                  ? 'bg-dark-error-container text-dark-on-error-container'
                  : 'bg-dark-surface-container text-dark-on-surface border border-dark-outline-variant'
              }`}
            >
              <span className="material-symbols-outlined text-lg shrink-0 mt-0.5" aria-hidden="true">
                {authMessage.type === 'error' ? 'error' : 'info'}
              </span>
              <span>{authMessage.text}</span>
            </div>
          ) : null}

          <div className="flex flex-col gap-3">
            {/* Primary Solid Cyan Google Button */}
            <button
              type="button"
              onClick={handleGoogleAuth}
              disabled={loadingGoogle}
              className="w-full inline-flex items-center justify-center gap-3 min-h-[48px] px-6 py-3 rounded-xl bg-dark-primary text-dark-on-primary font-label text-sm font-semibold transition-all duration-150 hover:opacity-90 active:scale-[0.98] disabled:opacity-60 whitespace-nowrap"
            >
              <svg className="w-5 h-5 shrink-0" viewBox="0 0 24 24" aria-hidden="true">
                <path
                  fill="#00363E"
                  d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.82-2.4 3.68v3.05h3.88c2.27-2.09 3.665-5.17 3.665-9.17Z"
                />
                <path
                  fill="#00363E"
                  d="M12 24c3.3 0 6.08-1.09 8.1-2.96l-3.88-3.05c-1.1.74-2.51 1.18-4.22 1.18-3.24 0-5.99-2.19-6.97-5.13H1.01v3.14C3.05 21.23 7.21 24 12 24Z"
                />
                <path
                  fill="#00363E"
                  d="M5.03 14.04A7.18 7.18 0 0 1 4.65 12c0-.71.13-1.4.38-2.04V6.82H1.01A11.98 11.98 0 0 0 0 12c0 1.93.46 3.76 1.01 5.18l4.02-3.14Z"
                />
                <path
                  fill="#00363E"
                  d="M12 4.75c1.8 0 3.41.62 4.68 1.84l3.51-3.51C18.07 1.19 15.3 0 12 0 7.21 0 3.05 2.77 1.01 6.82l4.02 3.14c.98-2.94 3.73-5.21 6.97-5.21Z"
                />
              </svg>
              <span>{loadingGoogle ? 'Signing in...' : 'Sign in with Google'}</span>
            </button>

            {/* Secondary Dark Outlined Button */}
            <button
              type="button"
              onClick={() => openAuthSheet('signin')}
              className="w-full inline-flex items-center justify-center gap-2.5 min-h-[48px] px-6 py-3 rounded-xl bg-dark-surface-container text-dark-on-surface border border-dark-outline-variant font-label text-sm font-semibold transition-colors duration-150 hover:bg-dark-surface-container-high whitespace-nowrap"
            >
              <span className="material-symbols-outlined text-lg text-dark-primary" aria-hidden="true">
                lock
              </span>
              <span>Sign in with Firebase</span>
            </button>
          </div>

          <div className="flex items-center gap-3">
            <div className="flex-1 h-px bg-dark-outline-variant" />
            <span className="font-label text-xs text-dark-outline">OR</span>
            <div className="flex-1 h-px bg-dark-outline-variant" />
          </div>

          <div className="flex flex-col sm:flex-row items-center justify-between gap-2">
            <button
              type="button"
              onClick={() => openAuthSheet('register')}
              className="w-full sm:w-auto min-h-[44px] px-4 inline-flex items-center justify-center rounded-xl text-dark-on-surface-variant font-label text-sm font-semibold hover:text-dark-primary transition-colors whitespace-nowrap"
            >
              Create Account
            </button>

            <button
              type="button"
              onClick={onContinueDemo}
              className="w-full sm:w-auto min-h-[44px] px-4 inline-flex items-center justify-center gap-1.5 rounded-xl bg-dark-surface-container-high text-dark-on-surface font-label text-sm font-semibold hover:bg-dark-surface-bright transition-colors whitespace-nowrap"
            >
              <span>Explore Demo Workspace</span>
              <span className="material-symbols-outlined text-base" aria-hidden="true">
                arrow_forward
              </span>
            </button>
          </div>

          <p className="font-body text-xs text-dark-outline text-center pt-1">
            Built for Islamabad students · Zero ads · Offline-ready timer
          </p>
        </section>
      </div>

      {/* Email / Password Modal / Bottom Sheet Overlay */}
      {sheetOpen ? (
        <div className="fixed inset-0 z-40 bg-black/75 backdrop-blur-sm flex items-end sm:items-center justify-center p-0 sm:p-4">
          <div
            role="dialog"
            aria-modal="true"
            aria-labelledby="sheet-title"
            className="w-full max-w-md rounded-t-3xl sm:rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant p-6 flex flex-col gap-5"
          >
            <div className="flex items-center justify-between">
              <h2 id="sheet-title" className="font-headline text-xl font-semibold text-dark-on-surface">
                {authMode === 'register' ? 'Create Student Account' : 'Sign in with Firebase'}
              </h2>
              <button
                type="button"
                onClick={() => setSheetOpen(false)}
                aria-label="Close sign in sheet"
                className="min-w-[44px] min-h-[44px] inline-flex items-center justify-center rounded-full text-dark-on-surface-variant hover:bg-dark-surface-container transition-colors"
              >
                <span className="material-symbols-outlined" aria-hidden="true">
                  close
                </span>
              </button>
            </div>

            {/* Auth Mode Segmented Tabs */}
            <div
              className="grid grid-cols-2 gap-1 p-1 rounded-xl bg-dark-surface-container border border-dark-outline-variant"
              role="tablist"
              aria-label="Authentication mode"
            >
              <button
                type="button"
                role="tab"
                aria-selected={authMode === 'signin'}
                onClick={() => setAuthMode('signin')}
                className={`min-h-[44px] rounded-lg font-label text-sm font-semibold transition-colors ${
                  authMode === 'signin'
                    ? 'bg-dark-primary-container text-dark-on-primary-container'
                    : 'bg-transparent text-dark-on-surface-variant hover:text-dark-on-surface'
                }`}
              >
                Sign In
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={authMode === 'register'}
                onClick={() => setAuthMode('register')}
                className={`min-h-[44px] rounded-lg font-label text-sm font-semibold transition-colors ${
                  authMode === 'register'
                    ? 'bg-dark-primary-container text-dark-on-primary-container'
                    : 'bg-transparent text-dark-on-surface-variant hover:text-dark-on-surface'
                }`}
              >
                Create Account
              </button>
            </div>

            <form onSubmit={handleEmailSubmit} noValidate className="flex flex-col gap-4">
              {authMode === 'register' ? (
                <label className="flex flex-col gap-1.5">
                  <span className="font-label text-xs font-semibold text-dark-on-surface">
                    Student Name
                  </span>
                  <input
                    type="text"
                    value={studentName}
                    onChange={(e) => setStudentName(e.target.value)}
                    placeholder="Hamza Tariq"
                    maxLength={80}
                    className="min-h-[48px] px-4 rounded-xl bg-dark-surface-container border border-dark-outline-variant text-dark-on-surface placeholder-dark-outline font-body text-sm focus:border-dark-primary focus:ring-1 focus:ring-dark-primary focus:outline-none"
                  />
                </label>
              ) : null}

              <label className="flex flex-col gap-1.5">
                <span className="font-label text-xs font-semibold text-dark-on-surface">
                  Email Address
                </span>
                <div className="relative flex items-center">
                  <span
                    className="material-symbols-outlined absolute left-3 text-dark-on-surface-variant pointer-events-none text-lg"
                    aria-hidden="true"
                  >
                    mail
                  </span>
                  <input
                    type="email"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="student@university.edu.pk"
                    inputMode="email"
                    className="w-full min-h-[48px] pl-10 pr-4 rounded-xl bg-dark-surface-container border border-dark-outline-variant text-dark-on-surface placeholder-dark-outline font-body text-sm focus:border-dark-primary focus:ring-1 focus:ring-dark-primary focus:outline-none"
                  />
                </div>
                {emailError ? (
                  <span role="alert" className="font-body text-xs text-dark-error">
                    {emailError}
                  </span>
                ) : null}
              </label>

              <label className="flex flex-col gap-1.5">
                <span className="font-label text-xs font-semibold text-dark-on-surface">
                  Password
                </span>
                <div className="relative flex items-center">
                  <span
                    className="material-symbols-outlined absolute left-3 text-dark-on-surface-variant pointer-events-none text-lg"
                    aria-hidden="true"
                  >
                    lock
                  </span>
                  <input
                    type={showPassword ? 'text' : 'password'}
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder="Minimum 6 characters"
                    autoComplete={authMode === 'register' ? 'new-password' : 'current-password'}
                    className="w-full min-h-[48px] pl-10 pr-12 rounded-xl bg-dark-surface-container border border-dark-outline-variant text-dark-on-surface placeholder-dark-outline font-body text-sm focus:border-dark-primary focus:ring-1 focus:ring-dark-primary focus:outline-none"
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword((prev) => !prev)}
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    className="absolute right-1 min-w-[44px] min-h-[44px] flex items-center justify-center text-dark-on-surface-variant hover:text-dark-on-surface"
                  >
                    <span className="material-symbols-outlined text-lg" aria-hidden="true">
                      {showPassword ? 'visibility_off' : 'visibility'}
                    </span>
                  </button>
                </div>
                {passwordError ? (
                  <span role="alert" className="font-body text-xs text-dark-error">
                    {passwordError}
                  </span>
                ) : null}
              </label>

              {authMessage ? (
                <div
                  role="alert"
                  className="p-3 rounded-xl bg-dark-surface-container border border-dark-outline-variant text-xs text-dark-on-surface-variant"
                >
                  {authMessage.text}
                </div>
              ) : null}

              <button
                type="submit"
                disabled={loadingEmail}
                className="w-full min-h-[48px] px-6 rounded-xl bg-dark-primary text-dark-on-primary font-label text-sm font-semibold hover:opacity-90 transition-opacity disabled:opacity-60"
              >
                {loadingEmail
                  ? 'Please wait...'
                  : authMode === 'register'
                    ? 'Create Student Account'
                    : 'Sign In to Study'}
              </button>
            </form>
          </div>
        </div>
      ) : null}
    </div>
  );
}
