import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './login.html',
  styleUrl: './login.scss'
})
export class Login {
  private router = inject(Router);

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

    // A autenticação real do backend será ligada nesta etapa.
    // Por enquanto, mantém a sessão local para a navegação do protótipo.
    if (typeof window !== 'undefined') {
      window.localStorage.setItem('remember-auth', 'true');
      window.localStorage.setItem('remember-user-email', this.email.trim());
    }

    this.router.navigateByUrl('/today');
  }
}
