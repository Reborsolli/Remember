import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { timeout } from 'rxjs/operators';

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
      timeout(8000)
    ).subscribe({
      next: result => {
        this.loading = false;

        if (!result.authenticated) {
          const message = result.message === 'USER_NOT_FOUND'
            ? 'Usuário não existe.'
            : 'Senha incorreta.';
          const type = result.message === 'USER_NOT_FOUND' ? 'user' : 'password';
          this.showPopup(message, type);
          return;
        }

        if (!result.token || !result.user) {
          this.showPopup('Não foi possível concluir o login. Tente novamente.', 'connection');
          return;
        }

        if (typeof window !== 'undefined') {
          window.localStorage.setItem('remember-auth', 'true');
          window.localStorage.setItem('remember-auth-token', result.token);
          window.localStorage.setItem('remember-user-email', result.user.email);
          window.localStorage.setItem('remember-user-name', result.user.name);
        }
        this.router.navigateByUrl('/today');
      },
      error: error => {
        this.loading = false;
        console.error('[LOGIN] Falha na autenticação:', error);
        const code = error?.error?.message;
        const message = error?.status === 401
          ? (code === 'USER_NOT_FOUND' ? 'Usuário não existe.' : 'Senha incorreta.')
          : 'Não foi possível conectar ao servidor. Confira se o Spring Boot está aberto.';
        const type = error?.status === 401
          ? (code === 'USER_NOT_FOUND' ? 'user' : 'password')
          : 'connection';
        this.showPopup(message, type);
      }
    });
  }

  private showPopup(message: string, type: 'user' | 'password' | 'connection') { this.popupMessage = message; this.popupType = type; }
  closePopup() { this.popupMessage = ''; }
}
