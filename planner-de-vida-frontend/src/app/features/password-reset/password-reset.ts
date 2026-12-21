import { ChangeDetectorRef, Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { finalize, timeout } from 'rxjs';
import { ApiService } from '../../core/api.service';

@Component({
  selector: 'app-password-reset',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './password-reset.html',
  styleUrl: './password-reset.scss'
})
export class PasswordReset {
  private api = inject(ApiService);
  private router = inject(Router);
  private cdr = inject(ChangeDetectorRef);

  email = '';
  token = '';
  code = '';
  password = '';
  confirmPassword = '';
  loading = false;
  message = '';
  error = '';
  step: 'request' | 'confirm' | 'success' = 'request';

  requestReset() {
    const email = this.email.trim().toLowerCase();
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      this.error = 'Digite um e-mail válido.';
      return;
    }

    this.loading = true;
    this.error = '';
    this.api.requestPasswordReset(email).pipe(timeout(20000), finalize(() => {
      this.loading = false;
      this.cdr.detectChanges();
    })).subscribe({
      next: result => {
        if (result.resetToken) {
          this.token = result.resetToken;
          this.step = 'confirm';
          this.message = 'Código enviado para seu e-mail.';
        } else {
          this.message = 'Se o e-mail estiver cadastrado, enviaremos um código de recuperação.';
        }
      },
      error: () => this.error = 'Não foi possível solicitar a recuperação. Tente novamente.'
    });
  }

  confirmReset() {
    if (!/^\d{6}$/.test(this.code)) {
      this.error = 'Digite o código de 6 números.';
      return;
    }
    if (this.password.length < 6) {
      this.error = 'A nova senha precisa ter pelo menos 6 caracteres.';
      return;
    }
    if (this.password !== this.confirmPassword) {
      this.error = 'As senhas não conferem.';
      return;
    }

    this.loading = true;
    this.error = '';
    this.api.confirmPasswordReset(this.token, this.code, this.password).pipe(
      timeout(20000),
      finalize(() => {
        this.loading = false;
        this.cdr.detectChanges();
      })
    ).subscribe({
      next: () => {
        this.step = 'success';
        this.message = 'Sua senha foi redefinida.';
      },
      error: error => {
        const code = error?.error?.message;
        const messages: Record<string, string> = {
          INVALID_RESET_CODE: 'Código inválido.',
          RESET_CODE_EXPIRED: 'O código expirou. Solicite outro código.',
          RESET_ATTEMPTS_EXCEEDED: 'Muitas tentativas. Solicite outro código.',
          WEAK_PASSWORD: 'A nova senha precisa ter pelo menos 6 caracteres.'
        };
        this.error = messages[code] || 'Não foi possível redefinir a senha.';
      }
    });
  }

  backToLogin() {
    void this.router.navigateByUrl('/login');
  }
}
