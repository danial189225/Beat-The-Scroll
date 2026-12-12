import { Component, type ErrorInfo, type ReactNode } from 'react';

interface Props {
  children: ReactNode;
}

interface State {
  hasError: boolean;
  message: string;
}

export class ErrorBoundary extends Component<Props, State> {
  public state: State = {
    hasError: false,
    message: '',
  };

  public static getDerivedStateFromError(error: Error): State {
    return {
      hasError: true,
      message: error.message || 'An unexpected error occurred.',
    };
  }

  public componentDidCatch(error: Error, errorInfo: ErrorInfo) {
    console.error('Uncaught error:', error, errorInfo);
  }

  public render() {
    if (this.state.hasError) {
      let friendly = this.state.message;
      try {
        const parsed = JSON.parse(this.state.message) as { error?: string; path?: string };
        if (parsed.error) {
          friendly = `Sync error${parsed.path ? ` (${parsed.path})` : ''}: ${parsed.error}`;
        }
      } catch {
        // Use raw message when not JSON
      }

      return (
        <div className="min-h-screen bg-dark-surface text-dark-on-surface flex items-center justify-center p-6">
          <div className="w-full max-w-md rounded-2xl bg-dark-surface-container-low border border-dark-outline-variant p-6 flex flex-col gap-4">
            <div className="flex items-center gap-3">
              <span className="material-symbols-outlined text-dark-amber text-2xl" aria-hidden="true">
                error
              </span>
              <h1 className="font-headline text-lg font-semibold text-dark-on-surface">
                Unable to complete sync
              </h1>
            </div>
            <p className="font-body text-sm text-dark-on-surface-variant leading-relaxed">
              {friendly}
            </p>
            <button
              type="button"
              onClick={() => window.location.reload()}
              className="min-h-[48px] px-5 rounded-xl bg-dark-primary text-dark-on-primary font-label text-sm font-semibold hover:opacity-90 transition-opacity"
            >
              Reload App
            </button>
          </div>
        </div>
      );
    }

    return this.props.children;
  }
}
