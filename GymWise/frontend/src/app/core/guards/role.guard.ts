import { inject } from '@angular/core';
import { Router, type CanActivateFn } from '@angular/router';
import { AuthService } from '../services/auth.service';

export const roleGuard: CanActivateFn = (route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (!authService.isAuthenticated()) {
    return router.parseUrl('/login');
  }

  const role = authService.getUserRole();
  const allowedRoles = route.data['roles'] as Array<number>;

  if (allowedRoles && role && allowedRoles.includes(role)) {
    return true;
  }

  // Redirect if unauthorized
  return router.parseUrl('/dashboard');
};
