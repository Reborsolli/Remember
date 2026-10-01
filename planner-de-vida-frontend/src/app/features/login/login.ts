import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { ApiService } from '../../core/api.service';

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

  submit() {
    this.error = '';

    if (!this.email.trim() || !this.password.trim()) {
      this.error = 'Preencha seu e-mail e sua senha.';
      return;
    }

    this.loading = true;

    this.api.login(this.email.trim(), this.password).subscribe({
      next: result => {
        if (typeof window !== 'undefined') {
          window.localStorage.setItem('remember-auth', 'true');
          window.localStorage.setItem('remember-auth-token', result.token);
          window.localStorage.setItem('remember-user-email', result.user.email);
          window.localStorage.setItem('remember-user-name', result.user.name);
        }
        this.loading = false;
        this.router.navigateByUrl('/today');
      },
      error: error => {
        console.error('[LOGIN] Falha na autenticação:', error);
        this.loading = false;
        this.error = error?.status === 401
          ? 'E-mail ou senha incorretos.'
          : 'Não foi possível conectar ao servidor. Confira se o Spring Boot está aberto.';
      }
    });
  }
}
