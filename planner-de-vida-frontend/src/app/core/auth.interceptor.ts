import { HttpInterceptorFn } from '@angular/common/http';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (req.url.includes('/api/auth/login') || req.url.includes('/api/auth/logout')) {
    return next(req);
  }

  if (typeof window === 'undefined') return next(req);

  const token = window.localStorage.getItem('remember-auth-token');
  if (!token) return next(req);

  return next(req.clone({
    setHeaders: { Authorization: `Bearer ${token}` }
  }));
};
