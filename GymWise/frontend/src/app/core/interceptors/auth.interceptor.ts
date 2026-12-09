import { HttpInterceptorFn, HttpErrorResponse } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../services/auth.service';
import { catchError } from 'rxjs/operators';
import { throwError } from 'rxjs';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const router = inject(Router);
  const token = authService.getToken();

  // Don't intercept login requests
  if (req.url.includes('/security/login')) {
    return next(req);
  }

  let authReq = req;
  if (token) {
    const cleanToken = token.replace(/^Bearer\s+/i, '').trim();
    authReq = req.clone({
      headers: req.headers.set('Authorization', `Bearer ${cleanToken}`)
    });
  }

  return next(authReq).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401) {
        authService.logout();
        router.navigate(['/login']);
      }
      return throwError(() => error);
    })
  );
};
