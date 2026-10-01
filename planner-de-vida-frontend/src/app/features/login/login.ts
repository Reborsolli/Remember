import { ChangeDetectorRef, Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { finalize, timeout } from 'rxjs/operators';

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
  private cdr = inject(ChangeDetectorRef);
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
      finalize(() => {
        this.loading = false;
        this.cdr.detectChanges();
      })
    ).subscribe({
      next: result => {
        if (!result.authenticated) {
          const message = result.message === 'USER_NOT_FOUND'
            ? 'Usuário não existe.'
            : 'Senha incorreta.';
          const type = result.message === 'USER_NOT_FOUND' ? 'user' : 'password';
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
        this.cdr.detectChanges();
        this.router.navigateByUrl('/today');
      },
      error: error => {
        console.error('[LOGIN] Falha na autenticação:', error);
        const code = error?.error?.message;
        const message = code === 'USER_NOT_FOUND'
          ? 'Usuário não existe.'
          : error?.status === 401
            ? 'Senha incorreta.'
            : 'Não foi possível conectar ao servidor.';
        const type = code === 'USER_NOT_FOUND'
          ? 'user'
          : error?.status === 401
            ? 'password'
            : 'connection';
        this.showPopup(message, type);
      }
    });;;
  }

  private showPopup(message: string, type: 'user' | 'password' | 'connection') {
    this.popupMessage = message;
    this.popupType = type;
    this.loading = false;
    this.cdr.detectChanges();
  }
  closePopup() { this.popupMessage = ''; }
}
