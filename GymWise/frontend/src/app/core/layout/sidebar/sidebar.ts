import { Component, input, output, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule, Router } from '@angular/router';
import { AuthService } from '../../services/auth.service';
import { PlatformService } from '../../services/platform.service';

@Component({
  selector: 'app-sidebar',
  imports: [CommonModule, RouterModule],
  templateUrl: './sidebar.html',
  styleUrl: './sidebar.scss'
})
export class Sidebar {
  private authService = inject(AuthService);
  private platformService = inject(PlatformService);
  private router = inject(Router);

  expanded = input.required<boolean>();
  toggle = output<void>();

  get userName(): string {
    return this.authService.getUserName();
  }

  get userImgUrl(): string | null {
    return this.authService.getUserImgUrl();
  }

  get userRoleName(): string {
    return this.authService.getRoleName();
  }

  get hasMembersAccess(): boolean {
    const role = this.authService.getUserRole();
    // Role 3 is client, clients shouldn't see members
    return role !== 3;
  }

  get isAdmin(): boolean {
    return this.authService.getUserRole() === 1;
  }

  get canAccessVipAgenda(): boolean {
    const role = this.authService.getUserRole();
    return role === 1 || role === 2;
  }

  onToggle() {
    this.toggle.emit();
  }

  onNavClick() {
    if (typeof window !== 'undefined' && window.innerWidth <= 1024) {
      this.toggle.emit();
    }
  }

  logout() {
    this.authService.logout();
    this.router.navigate([this.platformService.isInstalledApp ? '/login' : '/']);
  }
}
