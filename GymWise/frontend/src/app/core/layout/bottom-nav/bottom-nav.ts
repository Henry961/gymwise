import { Component, computed, inject, output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { AuthService } from '../../services/auth.service';
import { QrAccessService } from '../../services/qr-access.service';

export interface MobileNavItem {
  label: string;
  icon: string;
  route?: string;
  action?: 'QR' | 'MENU';
  highlight?: boolean;
}

@Component({
  selector: 'app-bottom-nav',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './bottom-nav.html',
  styleUrl: './bottom-nav.scss'
})
export class BottomNav {
  private authService = inject(AuthService);
  private qrAccess = inject(QrAccessService);

  openDrawer = output<void>();

  readonly navItems = computed<MobileNavItem[]>(() => {
    // React to auth state changes
    this.authService.isAuthenticated();
    const role = this.authService.getUserRole() || 3;

    if (role === 1) {
      return [
        { label: 'Panel', icon: 'dashboard', route: '/dashboard' },
        { label: 'Socios', icon: 'group', route: '/members' },
        { label: 'QR Acceso', icon: 'qr_code_scanner', action: 'QR', highlight: true },
        { label: 'Pagos', icon: 'payments', route: '/payments' },
        { label: 'Menú', icon: 'menu', action: 'MENU' }
      ];
    }

    if (role === 2) {
      return [
        { label: 'Panel', icon: 'dashboard', route: '/dashboard' },
        { label: 'Socios', icon: 'group', route: '/members' },
        { label: 'QR Acceso', icon: 'qr_code_scanner', action: 'QR', highlight: true },
        { label: 'Agenda VIP', icon: 'calendar_month', route: '/vip-sessions' },
        { label: 'Menú', icon: 'menu', action: 'MENU' }
      ];
    }

    return [
      { label: 'Mi Portal', icon: 'dashboard', route: '/dashboard' },
      { label: 'Clases', icon: 'event_available', route: '/classes' },
      { label: 'Check-in QR', icon: 'qr_code_scanner', action: 'QR', highlight: true },
      { label: 'Ejercicios', icon: 'directions_run', route: '/exercises' },
      { label: 'Menú', icon: 'menu', action: 'MENU' }
    ];
  });

  onAction(item: MobileNavItem): void {
    if (item.action === 'QR') {
      const role = this.authService.getUserRole() || 3;
      this.qrAccess.open(role === 3 ? 'CARD' : 'SCAN');
    } else if (item.action === 'MENU') {
      this.openDrawer.emit();
    }
  }
}
