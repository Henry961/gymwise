import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface FinancialReportItem {
  id: number;
  reference: string;
  customerName: string;
  customerEmail: string;
  concept: string;
  paymentMethod: string;
  gateway: string;
  amount: number;
  currency: string;
  status: string;
  date: string;
}

export interface FinancialReport {
  totalRevenue: number;
  totalTransactions: number;
  approvedTransactions: number;
  pendingTransactions: number;
  pendingAmount: number;
  averageTicket: number;
  items: FinancialReportItem[];
}

export interface MembershipReportItem {
  id: number;
  userId: number;
  memberName: string;
  email: string;
  phoneNumber: string;
  document: string;
  membershipName: string;
  expirationDate: string;
  daysRemaining: number;
  status: 'AL_DIA' | 'POR_VENCER' | 'VENCIDO' | 'SIN_PLAN';
}

export interface MembershipReport {
  totalEvaluated: number;
  activeCount: number;
  expiringSoonCount: number;
  expiredCount: number;
  items: MembershipReportItem[];
}

export interface ClassReportItem {
  scheduleId: number;
  className: string;
  instructorName: string;
  startTime: string;
  endTime: string;
  room: string;
  maxCapacity: number;
  enrolledCount: number;
  attendedCount: number;
  absentCount: number;
  occupancyRate: number;
}

export interface ClassReport {
  totalSessions: number;
  totalEnrollments: number;
  totalAttendances: number;
  totalAbsences: number;
  averageOccupancyPercent: number;
  items: ClassReportItem[];
}

export interface VipTrainerReportItem {
  trainerId: number;
  trainerName: string;
  email: string;
  phoneNumber: string;
  photoUrl?: string;
  assignedVipMembersCount: number;
  completedSessionsCount: number;
  scheduledSessionsCount: number;
  totalHoursDedicated: number;
  demandSharePercent: number;
  assignedMemberNames: string[];
  workloadStatus: 'ALTA_DEMANDA' | 'MODERADA' | 'DISPONIBLE';
}

export interface VipSessionDetail {
  sessionId: number;
  memberId: number;
  memberName: string;
  memberEmail: string;
  membershipName: string;
  trainerId: number;
  trainerName: string;
  sessionDate: string;
  startTime: string;
  endTime: string;
  durationMinutes: number;
  status: 'COMPLETED' | 'SCHEDULED' | 'CANCELLED';
  notes: string;
}

export interface VipTrainerReport {
  topTrainerName: string;
  topTrainerId: number;
  topTrainerPhoto?: string;
  topTrainerHours: number;
  totalVipMembersWithTrainer: number;
  totalDedicatedHours: number;
  totalCompletedSessions: number;
  totalScheduledSessions: number;
  assignmentCoverageRate: number;
  trainers: VipTrainerReportItem[];
  recentSessions: VipSessionDetail[];
}

export interface CreateVipSessionDTO {
  userId: number;
  trainerId: number;
  sessionDate: string;
  startTime: string;
  notes?: string;
}

@Injectable({
  providedIn: 'root'
})
export class ReportService {
  private http = inject(HttpClient);
  private apiUrl = `${environment.apiUrl}/reports`;

  getFinancialReport(startDate?: string, endDate?: string): Observable<FinancialReport> {
    let params = new HttpParams();
    if (startDate) params = params.set('startDate', startDate);
    if (endDate) params = params.set('endDate', endDate);
    return this.http.get<FinancialReport>(`${this.apiUrl}/financial`, { params });
  }

  getMembershipReport(startDate?: string, endDate?: string): Observable<MembershipReport> {
    let params = new HttpParams();
    if (startDate) params = params.set('startDate', startDate);
    if (endDate) params = params.set('endDate', endDate);
    return this.http.get<MembershipReport>(`${this.apiUrl}/memberships`, { params });
  }

  getClassReport(startDate?: string, endDate?: string): Observable<ClassReport> {
    let params = new HttpParams();
    if (startDate) params = params.set('startDate', startDate);
    if (endDate) params = params.set('endDate', endDate);
    return this.http.get<ClassReport>(`${this.apiUrl}/classes`, { params });
  }

  getVipTrainerReport(startDate?: string, endDate?: string): Observable<VipTrainerReport> {
    let params = new HttpParams();
    if (startDate) params = params.set('startDate', startDate);
    if (endDate) params = params.set('endDate', endDate);
    return this.http.get<VipTrainerReport>(`${this.apiUrl}/vip-trainers`, { params });
  }

  scheduleVipSession(dto: CreateVipSessionDTO): Observable<VipSessionDetail> {
    return this.http.post<VipSessionDetail>(`${this.apiUrl}/vip-sessions`, dto);
  }

  assignTrainer(userId: number, trainerId: number): Observable<boolean> {
    return this.http.put<boolean>(`${this.apiUrl}/assign-trainer`, { userId, trainerId });
  }
}
