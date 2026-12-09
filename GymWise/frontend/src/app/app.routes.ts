import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';
import { roleGuard } from './core/guards/role.guard';

export const routes: Routes = [
  { path: 'login', loadComponent: () => import('./features/auth/login/login').then(m => m.Login) },
  { path: 'checkout/:reference', loadComponent: () => import('./features/payments/checkout/checkout').then(m => m.Checkout) },
  { path: 'dashboard', loadComponent: () => import('./features/dashboard/dashboard').then(m => m.Dashboard), canActivate: [authGuard] },
  { path: 'members', loadComponent: () => import('./features/members/members').then(m => m.Members), canActivate: [authGuard, roleGuard], data: { roles: [1, 2] } },
  { path: 'machines', loadComponent: () => import('./features/machines/machines').then(m => m.Machines), canActivate: [authGuard, roleGuard], data: { roles: [1, 2, 3] } },
  { path: 'exercises', loadComponent: () => import('./features/exercises/exercises').then(m => m.Exercises), canActivate: [authGuard, roleGuard], data: { roles: [1, 2, 3] } },
  { path: 'maintenance', loadComponent: () => import('./features/maintenance/maintenance').then(m => m.Maintenance), canActivate: [authGuard, roleGuard], data: { roles: [1, 2, 3] } },
  { path: 'payments', loadComponent: () => import('./features/payments/payments').then(m => m.Payments), canActivate: [authGuard, roleGuard], data: { roles: [1] } },
  { path: 'classes', loadComponent: () => import('./features/classes/classes').then(m => m.Classes), canActivate: [authGuard] },
  { path: 'vip-sessions', loadComponent: () => import('./features/vip-sessions/vip-sessions').then(m => m.VipSessions), canActivate: [authGuard, roleGuard], data: { roles: [1, 2] } },
  { path: 'reports', loadComponent: () => import('./features/reports/reports').then(m => m.Reports), canActivate: [authGuard, roleGuard], data: { roles: [1] } },
  { path: '', loadComponent: () => import('./features/landing/landing').then(m => m.Landing) },
  { path: '**', redirectTo: '' }
];
