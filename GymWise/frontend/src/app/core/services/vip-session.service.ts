import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface VipSession {
  sessionId: number;
  memberId: number;
  memberName: string;
  memberEmail: string;
  memberPhone?: string;
  membershipName: string;
  trainerId: number;
  trainerName: string;
  trainerEmail?: string;
  sessionDate: string; // YYYY-MM-DD
  startTime: string;   // HH:mm:ss or HH:mm
  endTime: string;     // HH:mm:ss or HH:mm
  durationMinutes: number;
  status: 'SCHEDULED' | 'ATTENDED' | 'ABSENT' | 'CANCELLED' | 'COMPLETED';
  notes?: string;
  recurringGroupId?: string;
  isRecurring?: boolean;
  createdAt?: string;
}

export interface VipClientDetail {
  userMembershipId: number;
  userId: number;
  clientName: string;
  clientEmail: string;
  clientPhone?: string;
  membershipTypeId: number;
  membershipName: string;
  expirationDate?: string;
  active: boolean;
  assignedTrainerId?: number;
  assignedTrainerName: string;
}

export interface CreateVipSessionPayload {
  userId: number;
  trainerId: number;
  sessionDate: string;
  startTime: string;
  notes?: string;
  isRecurring?: boolean;
  repeatDays?: string[];
}

export interface UpdateVipSessionPayload {
  userId?: number;
  trainerId?: number;
  sessionDate?: string;
  startTime?: string;
  status?: string;
  notes?: string;
  updateSeries?: boolean;
}

export interface AssignTrainerPayload {
  userId: number;
  trainerId: number;
}

@Injectable({
  providedIn: 'root'
})
export class VipSessionService {
  private http = inject(HttpClient);
  private apiUrl = `${environment.apiUrl}/vip-sessions`;

  getSessions(filters?: {
    startDate?: string;
    endDate?: string;
    trainerId?: number;
    userId?: number;
    status?: string;
  }): Observable<VipSession[]> {
    let params = new HttpParams();
    if (filters?.startDate) params = params.set('startDate', filters.startDate);
    if (filters?.endDate) params = params.set('endDate', filters.endDate);
    if (filters?.trainerId) params = params.set('trainerId', filters.trainerId.toString());
    if (filters?.userId) params = params.set('userId', filters.userId.toString());
    if (filters?.status) params = params.set('status', filters.status);

    return this.http.get<VipSession[]>(this.apiUrl, { params });
  }

  getSessionById(id: number): Observable<VipSession> {
    return this.http.get<VipSession>(`${this.apiUrl}/${id}`);
  }

  createSession(payload: CreateVipSessionPayload): Observable<VipSession> {
    return this.http.post<VipSession>(this.apiUrl, payload);
  }

  updateSession(id: number, payload: UpdateVipSessionPayload): Observable<VipSession> {
    return this.http.put<VipSession>(`${this.apiUrl}/${id}`, payload);
  }

  deleteSession(id: number, deleteSeries: boolean = false): Observable<void> {
    const params = new HttpParams().set('deleteSeries', String(deleteSeries));
    return this.http.delete<void>(`${this.apiUrl}/${id}`, { params });
  }

  getVipClients(): Observable<VipClientDetail[]> {
    return this.http.get<VipClientDetail[]>(`${this.apiUrl}/vip-clients`);
  }

  assignTrainer(payload: AssignTrainerPayload): Observable<{ success: boolean; message: string }> {
    return this.http.put<{ success: boolean; message: string }>(`${this.apiUrl}/assign-trainer`, payload);
  }
}
