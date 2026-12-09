import { Component, signal, inject, OnInit } from '@angular/core';
import { Router, RouterOutlet, NavigationEnd } from '@angular/router';
import { CommonModule } from '@angular/common';
import { filter } from 'rxjs/operators';
import { Sidebar } from './core/layout/sidebar/sidebar';
import { Topbar } from './core/layout/topbar/topbar';
import { AuthService } from './core/services/auth.service';

@Component({
  imports: [RouterOutlet, CommonModule, Sidebar, Topbar],
  selector: 'app-root',
  styleUrl: './app.scss',
  templateUrl: './app.html',
})
export class App implements OnInit {
  authService = inject(AuthService);
  router = inject(Router);
  
  sidebarExpanded = signal<boolean>(typeof window !== 'undefined' ? window.innerWidth > 1024 : true);
  private lastWasMobile: boolean | null = null;

  ngOnInit() {
    this.checkScreenSize();
    if (typeof window !== 'undefined') {
      window.addEventListener('resize', () => this.checkScreenSize());
    }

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
