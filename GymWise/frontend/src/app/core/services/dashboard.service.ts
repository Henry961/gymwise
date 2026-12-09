import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface Kpis {
  activeMembers: number;
  activeMembersTrend: string;
  totalRevenue: number;
  totalRevenueFormatted: string;
  revenueTrend: string;
  newSignups: number;
  signupsTrend: string;
  pendingDues: number;
  pendingDuesFormatted: string;
  pendingDuesTrend: string;
}

export interface AttendanceTrend {
  labels: string[];
  general: number[];
  classes: number[];
}

export interface EquipmentAlert {
  id: number;
  machineName: string;
  issue: string;
  priority: string;
  reportedTime: string;
}

export interface UpcomingClass {
  id: number;
  className: string;
  time: string;
  instructor: string;
  room: string;
  enrolledCount: number;
  maxCapacity: number;
  occupancyPercentage: number;
}

export interface DashboardOverview {
  kpis: Kpis;
  attendanceTrend: AttendanceTrend;
  equipmentAlerts: EquipmentAlert[];
  upcomingClasses: UpcomingClass[];
}

export interface ClientMembershipCard {
  typeMembershipId?: number;
  planName: string;
  status: 'ACTIVA' | 'VENCIDA' | 'INACTIVA' | 'SIN_PLAN';
  expirationDate: string;
  daysRemaining: number;
  isVip: boolean;
  planTypeBadge: string;
}

export interface ClientBiometrics {
  userId?: number;
  fullName?: string;
  weight?: number | null;
  height?: number | null;
  bmi?: number | null;
  bmiCategory?: string;
  waist?: number | null;
  chest?: number | null;
  leftArm?: number | null;
  rightArm?: number | null;
  hip?: number | null;
  leftThigh?: number | null;
  goal?: string;
  limitations?: string;
  dietaryRestrictions?: string;
  lastUpdated?: string;
}

export interface ClientKpis {
  attendancesThisMonth: number;
  monthlyGoal: number;
  goalPercentage: number;
  streakDays: number;
  activeClassesCount: number;
  membershipDaysLeft: number;
  caloriesEstimate: string;
}

export interface ClientDedicatedTrainer {
  trainerId: number;
  name: string;
  email: string;
  photoUrl?: string;
  specialty: string;
}

export interface ClientUpcomingVipSession {
  sessionId: number;
  sessionDate: string;
  startTime: string;
  endTime: string;
  trainerName: string;
  status: string;
  notes?: string;
  isToday: boolean;
}

export interface ClientAttendanceTrend {
  labels: string[];
  sessions: number[];
  target: number[];
}

export interface ClientClassItem {
  scheduleId: number;
  className: string;
  instructorName: string;
  room: string;
  dayOfWeek: string;
  time: string;
  isEnrolled: boolean;
}

export interface ClientActiveRoutine {
  recommendationId: number;
  dateCreated: string;
  routineText: string;
}

export interface ClientDashboardOverview {
  userId: number;
  fullName: string;
  email: string;
  photoUrl?: string;
  memberCode: string;
  memberLevel: string;
  greeting: string;
  motivationalQuote: string;
  membership: ClientMembershipCard;
  kpis: ClientKpis;
  dedicatedTrainer?: ClientDedicatedTrainer;
  nextVipSession?: ClientUpcomingVipSession;
  attendanceTrend: ClientAttendanceTrend;
  upcomingClasses: ClientClassItem[];
  dailyTip: string;
  activeRoutine?: ClientActiveRoutine;
  biometrics?: ClientBiometrics;
  checkedInToday?: boolean;
}

@Injectable({
  providedIn: 'root'
})
export class DashboardService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/dashboard`;

  getOverview(): Observable<DashboardOverview> {
    return this.http.get<DashboardOverview>(`${this.baseUrl}/overview`);
  }

  getClientOverview(): Observable<ClientDashboardOverview> {
    return this.http.get<ClientDashboardOverview>(`${this.baseUrl}/client-overview`);
  }

  getUserBiometrics(userId: number): Observable<{ biometrics: ClientBiometrics; activeRoutine?: ClientActiveRoutine }> {
    return this.http.get<{ biometrics: ClientBiometrics; activeRoutine?: ClientActiveRoutine }>(`${this.baseUrl}/biometrics/${userId}`);
  }

  saveUserBiometrics(userId: number, payload: any): Observable<{ biometrics: ClientBiometrics; activeRoutine?: ClientActiveRoutine; message: string }> {
    return this.http.post<{ biometrics: ClientBiometrics; activeRoutine?: ClientActiveRoutine; message: string }>(`${this.baseUrl}/biometrics/${userId}`, payload);
  }

  registerCheckIn(identifier?: string): Observable<any> {
    return this.http.post<any>(`${this.baseUrl}/check-in`, identifier ? { identifier } : {});
  }

  renewClientMembership(payload: { membershipId: number; paymentMethod: string }): Observable<any> {
    return this.http.post<any>(`${this.baseUrl}/client-renew`, payload);
  }

  getNotifications(): Observable<any[]> {
    return this.http.get<any[]>(`${this.baseUrl}/notifications`);
  }
}

