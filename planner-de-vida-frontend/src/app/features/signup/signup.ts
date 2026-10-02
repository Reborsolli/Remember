import { ChangeDetectorRef, Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { finalize, timeout } from 'rxjs/operators';

@Component({
  selector: 'app-signup',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './signup.html',
  styleUrl: './signup.scss'
})
export class Signup {
  private router = inject(Router);
  private api = inject(ApiService);
  private cdr = inject(ChangeDetectorRef);

  name = '';
  email = '';
  password = '';
  confirmPassword = '';
  loading = false;
  error = '';

  submit() {
    if (this.loading) return;

    const name = this.name.trim();
    const email = this.email.trim().toLowerCase();

    if (name.length < 2) {
      this.error = 'Digite seu nome.';
      return;
    }

    if (!email.includes('@')) {
      this.error = 'Digite um e-mail válido.';
      return;
    }

    if (this.password.length < 6) {
      this.error = 'A senha precisa ter pelo menos 6 caracteres.';
      return;
    }

    if (this.password !== this.confirmPassword) {
      this.error = 'As senhas não conferem.';
      return;
    }

    this.error = '';
    this.loading = true;

    this.api.register(name, email, this.password).pipe(
      timeout(10000),
      finalize(() => {
        this.loading = false;
        this.cdr.detectChanges();
      })
    ).subscribe({
      next: result => {
        if (!result.authenticated || !result.token || !result.user) {
          this.error = 'Não foi possível criar a conta.';
          return;
        }

        localStorage.setItem('remember-auth', 'true');
        localStorage.setItem('remember-auth-token', result.token);
        localStorage.setItem('remember-user-email', result.user.email);
        localStorage.setItem('remember-user-name', result.user.name);

        this.router.navigateByUrl('/today');
      },
      error: error => {
        const code = error?.error?.message;
        this.error = code === 'EMAIL_ALREADY_EXISTS'
          ? 'Já existe uma conta com esse e-mail.'
          : 'Não foi possível criar sua conta. Tente novamente.';
      }
    });
  }

  backToLogin() {
    this.router.navigateByUrl('/login');
  }
}
