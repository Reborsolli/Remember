import { Injectable } from '@angular/core';

export interface EmailVerificationChallenge {
  token: string;
  email: string;
  rememberMe: boolean;
}

@Injectable({ providedIn: 'root' })
export class EmailVerificationStorage {
  private readonly tokenKey = 'remember-verification-token';
  private readonly emailKey = 'remember-verification-email';
  private readonly rememberKey = 'remember-verification-remember';

  get(): EmailVerificationChallenge | null {
    if (typeof window === 'undefined') return null;

    const token = window.localStorage.getItem(this.tokenKey)
      || window.sessionStorage.getItem(this.tokenKey);
    if (!token) return null;

    const email = window.localStorage.getItem(this.emailKey)
      || window.sessionStorage.getItem(this.emailKey)
      || '';
    const rememberMe = (window.localStorage.getItem(this.rememberKey)
      || window.sessionStorage.getItem(this.rememberKey)) !== 'false';

    this.save(token, email, rememberMe);
    return { token, email, rememberMe };
  }

  save(token: string, email: string, rememberMe: boolean): void {
    if (typeof window === 'undefined') return;

    window.localStorage.setItem(this.tokenKey, token);
    window.localStorage.setItem(this.emailKey, email);
    window.localStorage.setItem(this.rememberKey, String(rememberMe));
    window.sessionStorage.removeItem(this.tokenKey);
    window.sessionStorage.removeItem(this.emailKey);
    window.sessionStorage.removeItem(this.rememberKey);
  }

  clear(): void {
    if (typeof window === 'undefined') return;

    for (const storage of [window.localStorage, window.sessionStorage]) {
      storage.removeItem(this.tokenKey);
      storage.removeItem(this.emailKey);
      storage.removeItem(this.rememberKey);
    }
  }
}
