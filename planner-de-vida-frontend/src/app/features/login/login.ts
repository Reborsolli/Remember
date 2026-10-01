import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { catchError, finalize, timeout } from 'rxjs/operators';
import { of } from 'rxjs';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './login.html',
  styleUrl: './login.scss'
})
export class Login {
  private router = inject(Router);
  private api = inject(ApiService);
  loading = false;

  email = '';
  password = '';
  rememberMe = true;
  error = '';
  popupMessage = '';
  popupType: 'user' | 'password' | 'connection' = 'user';

  submit() {
    if (this.loading) return;

    this.error = '';

    if (!this.email.trim() || !this.password.trim()) {
      this.showPopup('Preencha seu e-mail e sua senha.', 'user');
      return;
    }

    this.loading = true;

    this.api.login(this.email.trim(), this.password).pipe(
      timeout(8000),
      catchError(error => of({
        authenticated: false,
        message: error?.error?.message || (error?.status === 401 ? 'INVALID_PASSWORD' : 'CONNECTION_ERROR')
      })),
      finalize(() => {
        this.loading = false;
      })
    ).subscribe({
      next: result => {
        if (!result.authenticated) {
          const message = result.message === 'USER_NOT_FOUND'
            ? 'Usuário não existe.'
            : result.message === 'CONNECTION_ERROR'
              ? 'Não foi possível conectar ao servidor.'
              : 'Senha incorreta.';
          const type = result.message === 'USER_NOT_FOUND'
            ? 'user'
            : result.message === 'CONNECTION_ERROR'
              ? 'connection'
              : 'password';
          this.showPopup(message, type);
          return;
        }

        if (!('token' in result) || !('user' in result) || !result.token || !result.user) {
          this.showPopup('Não foi possível concluir o login. Tente novamente.', 'connection');
          return;
        }

        const token = result.token;
        const user = result.user;

        if (typeof window !== 'undefined') {
          window.localStorage.setItem('remember-auth', 'true');
          window.localStorage.setItem('remember-auth-token', token);
          window.localStorage.setItem('remember-user-email', user.email);
          window.localStorage.setItem('remember-user-name', user.name);
        }
        this.router.navigateByUrl('/today');
      },
      error: error => {
        console.error('[LOGIN] Falha inesperada:', error);
        this.showPopup('Não foi possível conectar ao servidor.', 'connection');
      }
    });;
  }

  private showPopup(message: string, type: 'user' | 'password' | 'connection') { this.popupMessage = message; this.popupType = type; }
  closePopup() { this.popupMessage = ''; }
}
