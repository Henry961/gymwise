import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface PaymentTransaction {
  id: number;
  publicId: string;
  reference: string;
  idempotencyKey?: string;
  userId: number;
  paymentId?: number;
  membershipId?: number;
  gateway: 'WOMPI' | 'PAYPAL';
  paymentMethod: string;
  amountInCents: number;
  currency: string;
  status: 'PENDING' | 'PROCESSING' | 'APPROVED' | 'DECLINED' | 'VOIDED' | 'ERROR' | 'EXPIRED' | 'REFUNDED';
  gatewayTransactionId?: string;
  gatewayStatus?: string;
  redirectUrl?: string;
  failureCode?: string;
  failureMessage?: string;
  customerEmail: string;
  customerIp?: string;
  metadata?: Record<string, any>;
  expiresAt: string;
  approvedAt?: string;
  finalizedAt?: string;
  createdAt: string;
  updatedAt: string;
}

export interface PaymentOrderCommand {
  userId: number;
  membershipId?: number;
  paymentId?: number;
  gateway: 'WOMPI' | 'PAYPAL';
  paymentMethod: string;
  amountInCents: number;
  currency: string;
  customerEmail: string;
  customerName?: string;
  customerPhone?: string;
  customerDocument?: string;
  customerDocumentType?: string;
  redirectUrl?: string;
  idempotencyKey?: string;
}

export interface PaymentInitiateResponse {
  reference: string;
  gateway: 'WOMPI' | 'PAYPAL';
  gatewayTransactionId: string;
  gatewayStatus: string;
  status: string;
  redirectUrl: string;
  requiresRedirect: boolean;
}

export interface CashPaymentCommand {
  userId: number;
  membershipId?: number;
  paymentId?: number;
  amountInCents: number;
  currency?: string;
  paymentMethod?: string;
  notes?: string;
}

export interface PseBank {
  code: string;
  name: string;
}

export interface MemberAccountRow {
  userId: number;
  fullName: string;
  email: string;
  phoneNumber?: string;
  document?: string;
  urlImg?: string;
  membershipId?: number;
  membershipName: string;
  expirationDate?: string;
  daysRemaining: number;
  status: 'AL_DIA' | 'POR_VENCER' | 'VENCIDO' | 'SIN_PLAN';
  dueAmount: number;
  pendingPaymentId?: number;
}

@Injectable({
  providedIn: 'root'
})
export class PaymentService {
  private http = inject(HttpClient);
  private paymentsApi = `${environment.apiUrl}/v1/payments`;
  private userApi = `${environment.apiUrl}/user`;
  private membershipTypeApi = `${environment.apiUrl}/membershiptype`;
  private userMembershipApi = `${environment.apiUrl}/usermembership`;

  getAllTransactions(): Observable<PaymentTransaction[]> {
    return this.http.get<PaymentTransaction[]>(`${this.paymentsApi}/all`);
  }

  getTransactionsByUserId(userId: number): Observable<PaymentTransaction[]> {
    return this.http.get<PaymentTransaction[]>(`${this.paymentsApi}/user/${userId}`);
  }

  getPendingDues(): Observable<any[]> {
    return this.http.get<any[]>(`${this.paymentsApi}/dues`);
  }

  getPseBanks(): Observable<PseBank[]> {
    return this.http.get<PseBank[]>(`${this.paymentsApi}/banks`);
  }

  getCheckoutSession(reference: string): Observable<any> {
    return this.http.get<any>(`${this.paymentsApi}/checkout/${reference}`);
  }

  processOnlineCheckout(reference: string, payload: Record<string, any>): Observable<PaymentTransaction> {
    return this.http.post<PaymentTransaction>(`${this.paymentsApi}/checkout/${reference}/process`, payload);
  }

  initiatePayment(command: PaymentOrderCommand): Observable<PaymentInitiateResponse> {
    return this.http.post<PaymentInitiateResponse>(`${this.paymentsApi}/initiate`, command);
  }

  recordCashPayment(command: CashPaymentCommand): Observable<PaymentTransaction> {
    return this.http.post<PaymentTransaction>(`${this.paymentsApi}/cash`, command);
  }

  getUsers(): Observable<any[]> {
    return this.http.get<any[]>(`${this.userApi}/findAll`);
  }

  getMembershipTypes(): Observable<any[]> {
    return this.http.get<any[]>(`${this.membershipTypeApi}/findAll`);
  }

  getUserMemberships(): Observable<any[]> {
    return this.http.get<any[]>(`${this.userMembershipApi}/findAll`);
  }
}
