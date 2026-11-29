import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { catchError, finalize, map, Observable, of, shareReplay, tap, throwError } from 'rxjs';
import { Session, Tokens } from './models';

@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly http = inject(HttpClient);
  private readonly current = signal<Session | null>(null);
  private readonly epoch = signal(0);
  readonly sessionVersion = this.epoch.asReadonly();
  private refreshing?: { sessionVersion: number; request: Observable<Tokens> };
  readonly email = computed(() => this.current()?.email ?? null);
  readonly signedIn = computed(() => this.current() !== null);

  accessToken(): string | null {
    return this.current()?.accessToken ?? null;
  }

  register(email: string, password: string, fullName: string) {
    return this.http.post('/api/v1/auth/register', { email, password, fullName });
  }

  login(email: string, password: string) {
    return this.http.post<Tokens>('/api/v1/auth/login', { email, password }).pipe(
      tap((tokens) => {
        this.current.set({ ...tokens, email });
        this.epoch.update((value) => value + 1);
      }),
    );
  }

  refresh(): Observable<Tokens> {
    const original = this.current();
    if (!original) return throwError(() => new Error('Sign in to continue.'));
    const sessionVersion = this.sessionVersion();
    if (this.refreshing?.sessionVersion === sessionVersion) return this.refreshing.request;

    const request = this.http
      .post<Tokens>('/api/v1/auth/refresh', {
        refreshToken: original.refreshToken,
      })
      .pipe(
        map((tokens) => {
          // A late response must never restore a session that has already been closed.
          if (this.current() !== original) throw new Error('The session changed. Sign in again.');
          this.current.set({ ...original, ...tokens });
          return tokens;
        }),
        catchError((error) => {
          if (this.current() === original) {
            this.current.set(null);
            this.epoch.update((value) => value + 1);
          }
          return throwError(() => error);
        }),
        finalize(() => {
          if (this.refreshing?.request === request) this.refreshing = undefined;
        }),
        shareReplay({ bufferSize: 1, refCount: false }),
      );
    this.refreshing = { sessionVersion, request };
    return request;
  }

  logout(): Observable<unknown> {
    const session = this.current();
    this.current.set(null);
    if (!session) return of(null);
    this.epoch.update((value) => value + 1);
    return this.http.post('/api/v1/auth/logout', { refreshToken: session.refreshToken });
  }
}
