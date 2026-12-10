import { Component, OnInit, inject, signal, computed, output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, NavigationEnd, RouterModule } from '@angular/router';
import { filter } from 'rxjs/operators';
import { AuthService } from '../../services/auth.service';
import { DashboardService } from '../../services/dashboard.service';
import { QrAccessService } from '../../services/qr-access.service';

interface QuickRouteItem {
  label: string;
  subtitle: string;
  route: string;
  icon: string;
  roles: number[];
}

@Component({
  selector: 'app-topbar',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './topbar.html',
  styleUrl: './topbar.scss'
})
export class Topbar implements OnInit {
  private router = inject(Router);
  private authService = inject(AuthService);
  private dashboardService = inject(DashboardService);
  private qrAccess = inject(QrAccessService);

  toggleMenu = output<void>();

  currentUrl = signal<string>('/dashboard');
  searchQuery = signal<string>('');
  showSearchResults = signal<boolean>(false);
  showNotifications = signal<boolean>(false);
  notifications = signal<any[]>([]);
  unreadCount = signal<number>(0);

  private allRoutes: QuickRouteItem[] = [
    { label: 'Panel Principal', subtitle: 'Resumen general, métricas y mi portal', route: '/dashboard', icon: 'dashboard', roles: [1, 2, 3] },
    { label: 'Directorio de Socios', subtitle: 'Gestión de usuarios, roles y biometría IA', route: '/members', icon: 'group', roles: [1, 2] },
    { label: 'Máquinas del Gimnasio', subtitle: 'Catálogo de equipos y estado operativo', route: '/machines', icon: 'fitness_center', roles: [1, 2, 3] },
    { label: 'Catálogo de Ejercicios', subtitle: 'Biblioteca técnica con video y grupo muscular', route: '/exercises', icon: 'directions_run', roles: [1, 2, 3] },
    { label: 'Centro de Mantenimiento', subtitle: 'Alertas técnicas y bitácora CMMS', route: '/maintenance', icon: 'build_circle', roles: [1, 2, 3] },
    { label: 'Clases Grupales', subtitle: 'Calendario semanal y reserva de cupos', route: '/classes', icon: 'event_available', roles: [1, 2, 3] },
    { label: 'Agenda VIP 1-a-1', subtitle: 'Sesiones personalizadas y entrenadores dedicados', route: '/vip-sessions', icon: 'calendar_month', roles: [1, 2] },
    { label: 'Pagos y Caja POS', subtitle: 'Recaudo en efectivo y pasarela Wompi', route: '/payments', icon: 'payments', roles: [1] },
    { label: 'Reportes Ejecutivos', subtitle: 'Analítica financiera y exportación PDF/Excel', route: '/reports', icon: 'monitoring', roles: [1] }
  ];

  pageMeta = computed(() => {
    const url = this.currentUrl();
    const role = this.authService.getUserRole();
    if (url.includes('/members')) {
      return { title: 'Gestión de Socios y Biometría', subtitle: 'Administra perfiles, medidas corporales y rutinas inteligentes con IA.' };
    }
    if (url.includes('/machines')) {
      return { title: 'Inventario de Máquinas', subtitle: 'Consulta equipos por grupo muscular y su disponibilidad en tiempo real.' };
    }
    if (url.includes('/exercises')) {
      return { title: 'Biblioteca de Ejercicios', subtitle: 'Guías visuales y videos demostrativos para una ejecución biomecánica segura.' };
    }
    if (url.includes('/maintenance')) {
      return { title: 'Mantenimiento y Alertas CMMS', subtitle: 'Seguimiento de incidencias técnicas y estado operativo del equipamiento.' };
    }
    if (url.includes('/payments')) {
      return { title: 'Gestión de Pagos y Recaudo', subtitle: 'Control de mensualidades, caja en recepción y links de pago en línea.' };
    }
    if (url.includes('/classes')) {
      return { title: 'Programación de Clases Grupales', subtitle: 'Horarios semanales, control de aforo e inscripción de socios.' };
    }
    if (url.includes('/vip-sessions')) {
      return { title: 'Agenda de Entrenamiento VIP 1-a-1', subtitle: 'Coordinación de entrenadores personales y sesiones exclusivas.' };
    }
    if (url.includes('/reports')) {
      return { title: 'Centro de Reportes Ejecutivos', subtitle: 'Consolidados financieros, vencimientos y exportación oficial.' };
    }
    if (role === 3) {
      return { title: 'Mi Portal de Socio', subtitle: 'Tu progreso, carnet digital, rutina con IA y próximas clases.' };
    }
    if (role === 2) {
      return { title: 'Panel de Entrenador', subtitle: 'Supervisión deportiva, clases programadas y estado de máquinas.' };
    }
    return { title: 'Panel de Control General', subtitle: 'Resumen ejecutivo de operaciones, asistencia y alertas del gimnasio.' };
  });

  filteredRoutes = computed(() => {
    const role = this.authService.getUserRole() || 3;
    const q = this.searchQuery().trim().toLowerCase();
    const allowed = this.allRoutes.filter(r => r.roles.includes(role));
    if (!q) return allowed.slice(0, 5);
    return allowed.filter(r =>
      r.label.toLowerCase().includes(q) ||
      r.subtitle.toLowerCase().includes(q)
    );
  });

  ngOnInit() {
    this.currentUrl.set(this.router.url || '/dashboard');
    this.router.events.pipe(
      filter(e => e instanceof NavigationEnd)
    ).subscribe((e: any) => {
      this.currentUrl.set(e.urlAfterRedirects || e.url || '/dashboard');
      this.showSearchResults.set(false);
      this.showNotifications.set(false);
    });

    this.loadNotifications();
  }

  loadNotifications() {
    if (!this.authService.isAuthenticated()) return;
    this.dashboardService.getNotifications().subscribe({
      next: (data) => {
        this.notifications.set(data || []);
        this.unreadCount.set((data || []).length);
      },
      error: () => {
        this.notifications.set([]);
      }
    });
  }

  openQrAccess() {
    const role = this.authService.getUserRole() || 3;
    this.qrAccess.open(role === 3 ? 'CARD' : 'SCAN');
  }

  toggleNotifications() {
    const nextState = !this.showNotifications();
    this.showNotifications.set(nextState);
    this.showSearchResults.set(false);
    if (nextState) {
      this.loadNotifications();
    }
  }

  markAllRead() {
    this.unreadCount.set(0);
    this.showNotifications.set(false);
  }

  navigateToRoute(route: string) {
    this.searchQuery.set('');
    this.showSearchResults.set(false);
    this.router.navigate([route]);
  }

  onSearchKeydown(event: KeyboardEvent) {
    if (event.key === 'Enter') {
      const matches = this.filteredRoutes();
      if (matches.length > 0) {
        this.navigateToRoute(matches[0].route);
      }
    } else if (event.key === 'Escape') {
      this.showSearchResults.set(false);
    }
  }
}
