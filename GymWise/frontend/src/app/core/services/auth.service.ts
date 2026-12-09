import { Injectable, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface LoginCredentials {
  username: string;
  password: string;
}

export interface AuthResponse {
  token: string;
}

@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/security`;
  
  // Signal to keep track of auth state reactively
  isAuthenticated = signal<boolean>(this.hasToken());

  login(credentials: LoginCredentials): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.baseUrl}/login`, credentials).pipe(
      tap(response => {
        if (response.token) {
          localStorage.setItem('auth_token', response.token);
          this.isAuthenticated.set(true);
        }
      })
    );
  }

  register(userData: any, image: File | null = null): Observable<any> {
    const formData = new FormData();
    formData.append('user', JSON.stringify(userData));
    if (image) {
      formData.append('image', image);
    }
    return this.http.post(`${environment.apiUrl}/user/save`, formData);
  }

  logout(): void {
    localStorage.removeItem('auth_token');
    this.isAuthenticated.set(false);
  }

  getToken(): string | null {
    return localStorage.getItem('auth_token');
  }

  getUserRole(): number | null {
    const payload = this.getDecodedToken();
    if (!payload) return null;
    
    const authorities = payload.authorities || [];
    if (authorities.length > 0) {
      const match = authorities[0].match(/\d+/);
      if (match) {
        return parseInt(match[0], 10);
      }
    }
    return null;
  }

  getUserEmail(): string {
    const payload = this.getDecodedToken();
    if (!payload) return '';
    return payload.sub || payload.email || '';
  }

  getUserId(): number | null {
    const payload = this.getDecodedToken();
    if (!payload) return null;
    return payload.userId || payload.id || null;
  }

  getUserName(): string {
    const payload = this.getDecodedToken();
    if (!payload) return 'Usuario';
    return payload.name || payload.sub || 'Usuario';
  }

  getUserImgUrl(): string | null {
    const payload = this.getDecodedToken();
    if (!payload) return null;
    return payload.urlImg || null;
  }

  getRoleName(): string {
    const roleId = this.getUserRole();
    switch (roleId) {
      case 1: return 'Administrador';
      case 2: return 'Entrenador';
      case 3: return 'Socio';
      default: return 'Usuario';
    }
  }

  private getDecodedToken(): any {
    const token = this.getToken();
    if (!token) return null;
    try {
      const jwtToken = token.startsWith('Bearer ') ? token.substring(7) : token;
      const base64Url = jwtToken.split('.')[1];
      if (!base64Url) return null;
      let base64 = base64Url.replace(/-/g, '+').replace(/_/g, '/');
      while (base64.length % 4 !== 0) {
        base64 += '=';
      }
      const jsonPayload = decodeURIComponent(window.atob(base64).split('').map(function(c) {
          return '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2);
      }).join(''));

      return JSON.parse(jsonPayload);
    } catch (e) {
      console.error('Failed to parse JWT token', e);
      return null;
    }
  }

  private hasToken(): boolean {
    return !!localStorage.getItem('auth_token');
  }
}
