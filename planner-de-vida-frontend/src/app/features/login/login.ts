import { AfterViewInit, ChangeDetectorRef, Component, ElementRef, ViewChild, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { AuthStorage } from '../../core/auth-storage';
import { EmailVerificationStorage } from '../../core/email-verification-storage';
import { GoogleIdentityService } from '../../core/google-identity.service';
import { finalize, timeout } from 'rxjs/operators';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './login.html',
  styleUrl: './login.scss'
})
export class Login implements AfterViewInit {
  private router = inject(Router);
  private api = inject(ApiService);
  private authStorage = inject(AuthStorage);
  private emailVerificationStorage = inject(EmailVerificationStorage);
  private googleIdentity = inject(GoogleIdentityService);
  private cdr = inject(ChangeDetectorRef);

  @ViewChild('googleButton', { static: false })
  googleButton?: ElementRef<HTMLDivElement>;

  loading = false;
  googleLoading = true;
  googleReady = false;
  googleError = '';
  private googleClientId = '';
  email = '';
  password = '';
  rememberMe = true;
  error = '';
  popupMessage = '';
  popupType: 'user' | 'password' | 'connection' = 'user';

  ngAfterViewInit() {
    if (this.emailVerificationStorage.get()) {
      this.router.navigateByUrl('/confirm-email');
      return;
    }
    this.setupGoogle();
  }

  submit() {
    if (this.loading) return;

    this.error = '';

    if (!this.email.trim() || !this.password.trim()) {
      this.showPopup('Preencha seu e-mail e sua senha.', 'user');
      return;
    }

    this.loading = true;

    this.api.login(this.email.trim(), this.password, this.rememberMe).pipe(
      timeout(8000),
      finalize(() => {
        this.loading = false;
        this.cdr.detectChanges();
      })
    ).subscribe({
      next: result => {
        if (result.verificationRequired && result.verificationToken) {
          this.startEmailVerification(result.verificationToken, result.email || this.email.trim());
          return;
        }

        if (!result.authenticated || !result.token || !result.user) {
          this.showPopup(
            result.message === 'USER_NOT_FOUND' ? 'Usuário não existe.' : 'Senha incorreta.',
            result.message === 'USER_NOT_FOUND' ? 'user' : 'password'
          );
          return;
        }

        this.finishLogin(result.token, result.user);
      },
      error: error => {
        console.error('[LOGIN] Falha na autenticação:', error);
        const code = error?.error?.message;
        const type = code === 'USER_NOT_FOUND' ? 'user' : error?.status === 401 ? 'password' : 'connection';
        const message = code === 'USER_NOT_FOUND'
          ? 'Usuário não existe.'
          : error?.status === 401
            ? 'Senha incorreta.'
            : 'Não foi possível conectar ao servidor.';
        this.showPopup(message, type);
      }
    });
  }

  private setupGoogle() {
    this.api.googleConfig().pipe(timeout(60000)).subscribe({
      next: config => {
        this.googleClientId = config.clientId || '';
        if (!this.googleClientId) {
          this.googleLoading = false;
          this.googleReady = false;
          this.googleError = 'O login com Google não está configurado neste servidor.';
          this.cdr.detectChanges();
          return;
        }
        this.googleError = '';
        this.waitForGoogle(this.googleClientId, 0);
      },
      error: error => {
        console.error('[GOOGLE CONFIG]', error);
        this.googleLoading = false;
        this.googleReady = false;
        this.googleError = 'Não foi possível carregar a configuração do Google. Você ainda pode tentar novamente pelo botão.';
        this.cdr.detectChanges();
      }
    });
  }

  connectGoogle() {
    if (this.googleReady || this.googleLoading) return;
    this.googleError = '';

    if (!this.googleClientId) {
      this.googleLoading = true;
      this.api.googleConfig().pipe(timeout(60000)).subscribe({
        next: config => {
          this.googleClientId = config.clientId || '';
          if (!this.googleClientId) {
            this.googleLoading = false;
            this.googleError = 'O login com Google não está configurado neste servidor.';
            this.cdr.detectChanges();
            return;
          }
          this.waitForGoogle(this.googleClientId, 0);
        },
        error: error => {
          console.error('[GOOGLE CONFIG]', error);
          this.googleLoading = false;
          this.googleError = 'Não foi possível conectar ao servidor para iniciar o Google. Tente novamente.';
          this.cdr.detectChanges();
        }
      });
      return;
    }

    this.googleLoading = true;
    this.waitForGoogle(this.googleClientId, 0);
  }

  private waitForGoogle(clientId: string, attempt: number) {
    const googleApi = (window as any).google;
    if (googleApi?.accounts?.id && this.googleButton?.nativeElement) {
      const initialization = this.googleIdentity.initialize(
        clientId,
        credential => this.handleGoogleCredential(credential)
      );
      if (initialization === 'client-mismatch') {
        this.googleLoading = false;
        this.googleError = 'A configuração do Google mudou. Atualize a página e tente novamente.';
        this.cdr.detectChanges();
        return;
      }
      if (initialization !== 'ready') {
        if (attempt < 100) {
          window.setTimeout(() => this.waitForGoogle(clientId, attempt + 1), 50);
          return;
        }
        this.googleLoading = false;
        this.googleError = 'O serviço de login do Google não carregou. Verifique sua conexão e tente novamente.';
        this.cdr.detectChanges();
        return;
      }

      this.googleButton.nativeElement.innerHTML = '';
      googleApi.accounts.id.renderButton(this.googleButton.nativeElement, {
        type: 'standard',
        theme: 'filled_blue',
        size: 'large',
        text: 'continue_with',
        shape: 'pill',
        logo_alignment: 'left',
        width: Math.min(400, this.googleButton.nativeElement.clientWidth || 400),
        locale: 'pt-BR'
      });
      this.googleReady = true;
      this.googleLoading = false;
      this.googleError = '';
      this.cdr.detectChanges();
      return;
    }

    if (attempt < 100) {
      window.setTimeout(() => this.waitForGoogle(clientId, attempt + 1), 50);
    } else {
      this.googleLoading = false;
      this.googleError = 'O serviço de login do Google não carregou. Verifique sua conexão e tente novamente.';
      this.cdr.detectChanges();
    }
  }

  private handleGoogleCredential(credential: string) {
    if (!credential || this.loading || this.googleLoading) return;

    this.googleLoading = true;
    this.googleError = '';
    this.cdr.detectChanges();

    this.api.googleLogin(credential, this.rememberMe).pipe(
      timeout(60000),
      finalize(() => {
        this.googleLoading = false;
        this.cdr.detectChanges();
      })
    ).subscribe({
      next: result => {
        if (result.verificationRequired && result.verificationToken) {
          this.startEmailVerification(result.verificationToken, result.email || '');
          return;
        }

        if (!result.authenticated || !result.token || !result.user) {
          this.showPopup(
            result.message === 'GOOGLE_NOT_CONFIGURED'
              ? 'O login com Google ainda não foi configurado no servidor.'
              : 'Não foi possível validar sua conta Google.',
            'connection'
          );
          return;
        }

        this.finishLogin(result.token, result.user);
      },
      error: error => {
        console.error('[GOOGLE LOGIN]', error);
        const code = error?.error?.message;
        this.showPopup(
          code === 'GOOGLE_NOT_CONFIGURED'
            ? 'O login com Google ainda não foi configurado no servidor.'
            : code === 'EMAIL_SEND_FAILED'
              ? 'Não foi possível enviar o código de confirmação. Verifique as configurações de e-mail do servidor.'
              : 'Não foi possível entrar com o Google.',
          'connection'
        );
      }
    });
  }

  private startEmailVerification(token: string, email: string) {
    this.emailVerificationStorage.save(token, email, this.rememberMe);
    this.router.navigateByUrl('/confirm-email');
  }

  private finishLogin(token: string, user: { id: number; name: string; email: string }) {
    this.authStorage.saveSession(token, user, this.rememberMe);

    this.cdr.detectChanges();
    this.router.navigateByUrl('/today');
  }

  goToSignup() {
    this.router.navigateByUrl('/signup');
  }

  goToPasswordReset() {
    this.router.navigateByUrl('/password-reset');
  }

  private showPopup(message: string, type: 'user' | 'password' | 'connection') {
    this.popupMessage = message;
    this.popupType = type;
    this.loading = false;
    this.cdr.detectChanges();
  }

  closePopup() {
    this.popupMessage = '';
  }
}
