import { Component, signal, inject, OnInit } from '@angular/core';
import { Router, RouterOutlet, NavigationEnd } from '@angular/router';
import { CommonModule } from '@angular/common';
import { filter } from 'rxjs/operators';
import { Sidebar } from './core/layout/sidebar/sidebar';
import { Topbar } from './core/layout/topbar/topbar';
import { BottomNav } from './core/layout/bottom-nav/bottom-nav';
import { QrAccessModal } from './shared/components/qr-access-modal/qr-access-modal';
import { AuthService } from './core/services/auth.service';
import { PlatformService } from './core/services/platform.service';
import { QrAccessService } from './core/services/qr-access.service';

@Component({
  imports: [RouterOutlet, CommonModule, Sidebar, Topbar, BottomNav, QrAccessModal],
  selector: 'app-root',
  styleUrl: './app.scss',
  templateUrl: './app.html',
})
export class App implements OnInit {
  authService = inject(AuthService);
  platformService = inject(PlatformService);
  qrAccess = inject(QrAccessService);
  router = inject(Router);
  
  sidebarExpanded = signal<boolean>(typeof window !== 'undefined' ? window.innerWidth > 1024 : true);
  private lastWasMobile: boolean | null = null;

  ngOnInit() {
    this.checkScreenSize();
    if (typeof window !== 'undefined') {
      window.addEventListener('resize', () => this.checkScreenSize());
    }

    this.platformService.initNativeShell(() => {
      if (this.qrAccess.isOpen()) {
        this.qrAccess.close();
        return true;
      }
      if (typeof window !== 'undefined' && window.innerWidth <= 1024 && this.sidebarExpanded()) {
        this.sidebarExpanded.set(false);
        return true;
      }
      const url = this.router.url || '';
      if (url === '/dashboard' || url === '/login' || url === '/') {
        return false; // Let PlatformService minimize the app at root
      }
      return false;
    });

    this.router.events.pipe(
      filter(e => e instanceof NavigationEnd)
    ).subscribe(() => {
      // Auto-close drawer when navigating on mobile/tablet
      if (typeof window !== 'undefined' && window.innerWidth <= 1024) {
        this.sidebarExpanded.set(false);
      }
    });
  }

  private checkScreenSize() {
    if (typeof window !== 'undefined') {
      const isMobile = window.innerWidth <= 1024;
      if (this.lastWasMobile === null) {
        this.lastWasMobile = isMobile;
        this.sidebarExpanded.set(!isMobile);
      } else if (this.lastWasMobile !== isMobile) {
        this.lastWasMobile = isMobile;
        this.sidebarExpanded.set(!isMobile);
      }
    }
  }

  isStandaloneRoute(): boolean {
    return this.router.url.startsWith('/checkout');
  }

  toggleSidebar() {
    this.sidebarExpanded.update(val => !val);
  }
}
