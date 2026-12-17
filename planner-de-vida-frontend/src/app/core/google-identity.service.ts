import { Injectable } from '@angular/core';

type GoogleIdentityApi = {
  initialize(options: {
    client_id: string;
    callback: (response: { credential: string }) => void;
    ux_mode: 'popup';
  }): void;
};

type GoogleWindow = Window & {
  google?: {
    accounts?: {
      id?: GoogleIdentityApi;
    };
  };
};

@Injectable({ providedIn: 'root' })
export class GoogleIdentityService {
  private initializedClientId: string | null = null;
  private credentialHandler: ((credential: string) => void) | null = null;

  initialize(
    clientId: string,
    credentialHandler: (credential: string) => void
  ): 'ready' | 'unavailable' | 'client-mismatch' {
    const googleIdentity = (window as GoogleWindow).google?.accounts?.id;
    if (!googleIdentity) return 'unavailable';
    if (this.initializedClientId && this.initializedClientId !== clientId) {
      return 'client-mismatch';
    }

    this.credentialHandler = credentialHandler;

    if (!this.initializedClientId) {
      googleIdentity.initialize({
        client_id: clientId,
        callback: response => this.credentialHandler?.(response.credential),
        ux_mode: 'popup'
      });
      this.initializedClientId = clientId;
    }

    return 'ready';
  }
}
