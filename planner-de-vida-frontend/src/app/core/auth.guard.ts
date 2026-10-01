import { CanActivateFn, Router } from '@angular/router';
import { inject } from '@angular/core';

export const authGuard: CanActivateFn = () => {
  if (typeof window !== 'undefined' && window.localStorage.getItem('remember-auth') === 'true' && !!window.localStorage.getItem('remember-auth-token')) {
    return true;
  }

  return inject(Router).createUrlTree(['/login']);
};
