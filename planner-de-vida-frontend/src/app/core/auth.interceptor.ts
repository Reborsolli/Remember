import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (req.url.includes('/api/auth/login') || req.url.includes('/api/auth/logout')) {
    return next(req);
  }

  if (typeof window === 'undefined') return next(req);

  const router = inject(Router);
  const token = window.localStorage.getItem('remember-auth-token');
  const request = token
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;

  return next(request).pipe(
    catchError(error => {
      if (error instanceof HttpErrorResponse && error.status === 401) {
        window.localStorage.removeItem('remember-auth');
        window.localStorage.removeItem('remember-auth-token');
        window.localStorage.removeItem('remember-user-email');
        window.localStorage.removeItem('remember-user-name');

        router.navigateByUrl('/login');
      }

      return throwError(() => error);
    })
  );
};
