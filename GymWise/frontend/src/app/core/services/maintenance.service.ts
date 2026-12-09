import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { MachineMaintenance } from '../models/maintenance.model';
import { environment } from '../../../environments/environment';

@Injectable({
  providedIn: 'root'
})
export class MaintenanceService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/machinemaintenance`;

  getByMachine(machineId: number): Observable<MachineMaintenance[]> {
    return this.http.get<MachineMaintenance[]>(`${this.baseUrl}/machine/${machineId}`);
  }

  getActiveAlerts(): Observable<MachineMaintenance[]> {
    return this.http.get<MachineMaintenance[]>(`${this.baseUrl}/active`);
  }

  getAll(): Observable<MachineMaintenance[]> {
    return this.http.get<MachineMaintenance[]>(`${this.baseUrl}/all`);
  }

  create(alert: Partial<MachineMaintenance>): Observable<MachineMaintenance> {
    return this.http.post<MachineMaintenance>(this.baseUrl, alert);
  }

  resolve(alertId: number): Observable<MachineMaintenance> {
    return this.http.put<MachineMaintenance>(`${this.baseUrl}/${alertId}/resolve`, {});
  }

  updateStatus(alertId: number, status: string): Observable<MachineMaintenance> {
    return this.http.put<MachineMaintenance>(`${this.baseUrl}/${alertId}/status`, { status });
  }

  delete(alertId: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${alertId}`);
  }
}

