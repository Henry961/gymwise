import { Component, OnInit, AfterViewInit, OnDestroy, ElementRef, ViewChild, inject, signal, effect } from '@angular/core';
import { finalize, timeout } from 'rxjs';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule, Router } from '@angular/router';
import { DashboardService, ClientDashboardOverview } from '../../../../core/services/dashboard.service';
import { AuthService } from '../../../../core/services/auth.service';
import { QrAccessService } from '../../../../core/services/qr-access.service';
import { extractApiError, validateOnlinePaymentInput } from '../../../../core/utils/validation.utils';
import Chart from 'chart.js/auto';

@Component({
  selector: 'app-client-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './client-dashboard.html',
  styleUrl: './client-dashboard.scss'
})
export class ClientDashboard implements OnInit, AfterViewInit, OnDestroy {
  @ViewChild('clientChartCanvas') clientChartCanvas!: ElementRef<HTMLCanvasElement>;

  private dashboardService = inject(DashboardService);
  private authService = inject(AuthService);
  private qrAccess = inject(QrAccessService);
  private router = inject(Router);

  constructor() {
    effect(() => {
      if (this.qrAccess.checkInTick() > 0) {
        this.loadClientData();
      }
    });
  }

  private chartInstance: Chart | null = null;
  private isViewInitialized = false;

  clientOverview = signal<ClientDashboardOverview | null>(null);
  isLoading = signal<boolean>(true);
  errorMessage = signal<string>('');
  actionFeedback = signal<{ type: 'success' | 'error'; text: string } | null>(null);

  // Modals
  showRoutineModal = signal<boolean>(false);
  showBiometricsModal = signal<boolean>(false);
  showRenewModal = signal<boolean>(false);

  // Processing states
  isCheckingIn = signal<boolean>(false);
  isSavingBiometrics = signal<boolean>(false);
  isGeneratingAi = signal<boolean>(false);
  isProcessingPayment = signal<boolean>(false);

  // Biometrics Form Model
  bioForm = {
    weight: 70,
    height: 1.72,
    waist: 80,
    chest: 96,
    leftArm: 34,
    hip: 95,
    leftThigh: 54,
    goal: 'Hipertrofia y Recomposición Corporal',
    limitations: 'Ninguna lesión ni limitación médica reportada',
    dietaryRestrictions: 'Alta en proteína magra'
  };

  fitnessGoals = [
    'Hipertrofia y Recomposición Corporal',
    'Reducción de Porcentaje Graso y Definición',
    'Fuerza Máxima y Potencia Muscular',
    'Acondicionamiento Físico General y Salud',
    'Resistencia Cardiovascular y Movilidad'
  ];

  // Online Renewal Form Model
  pseStep = signal<boolean>(false);
  cusCodePreview = signal<string>('CUS-' + Math.floor(10000000 + Math.random() * 90000000));

  pseBanksList = [
    { code: '1007', name: 'Bancolombia' },
    { code: '1507', name: 'Nequi' },
    { code: '1051', name: 'Banco Davivienda' },
    { code: '1551', name: 'Daviplata' },
    { code: '1001', name: 'Banco de Bogotá' },
    { code: '1013', name: 'BBVA Colombia' },
    { code: '1019', name: 'Scotiabank Colpatria' },
    { code: '1023', name: 'Banco de Occidente' },
    { code: '1002', name: 'Banco Popular' },
    { code: '1052', name: 'Banco AV Villas' },
    { code: '1062', name: 'Banco Falabella' },
    { code: '1809', name: 'Nu Colombia' },
    { code: '1070', name: 'Lulo Bank' }
  ];

  renewForm = {
    membershipId: 1,
    paymentMethod: 'PSE',
    bankCode: '1007',
    personType: 'NATURAL',
    documentType: 'CC',
    documentNumber: '1020456789',
    customerPhone: '3001234567',
    cardNumber: '',
    cardHolder: '',
    cardExpiry: '',
    cardCvv: '',
    installments: 1
  };

  availablePlans = [
    {
      id: 1,
      name: 'Plan General',
      priceCOP: 35000,
      period: '30 días',
      badge: 'Estándar',
      features: ['Musculación y cardio ilimitado', 'Reserva de clases grupales', 'Rutina inteligente con IA (4 semanas)']
    },
    {
      id: 2,
      name: 'Plan Personalizado',
      priceCOP: 60000,
      period: '30 días',
      badge: 'Popular • VIP',
      features: ['Todo lo del Plan General', 'Entrenador personal dedicado 1-a-1', 'Sesiones VIP de 1 hora programables']
    },
    {
      id: 3,
      name: 'Plan VIP Anual',
      priceCOP: 350000,
      period: '365 días',
      badge: 'Mejor Valor • Oro',
      features: ['Acceso total por 1 año completo', 'Coach 1-a-1 + seguimiento antropométrico', 'Ahorro de más del 40% anual']
    }
  ];

  toggleRoutineModal() {
    this.showRoutineModal.update(v => !v);
  }

  openBiometricsModal() {
    const bio = this.clientOverview()?.biometrics;
    if (bio) {
      this.bioForm = {
        weight: bio.weight ?? 70,
        height: bio.height ?? 1.72,
        waist: bio.waist ?? 80,
        chest: bio.chest ?? 96,
        leftArm: bio.leftArm ?? 34,
        hip: bio.hip ?? 95,
        leftThigh: bio.leftThigh ?? 54,
        goal: bio.goal || 'Hipertrofia y Recomposición Corporal',
        limitations: bio.limitations || 'Ninguna lesión ni limitación médica reportada',
        dietaryRestrictions: bio.dietaryRestrictions || 'Alta en proteína magra'
      };
    }
    this.showBiometricsModal.set(true);
  }

  closeBiometricsModal() {
    this.showBiometricsModal.set(false);
  }

  openRenewModal(preselectedPlanId?: number) {
    const currentType = preselectedPlanId || this.clientOverview()?.membership?.typeMembershipId || 1;
    this.renewForm.membershipId = currentType;
    this.renewForm.paymentMethod = 'PSE';
    this.renewForm.cardHolder = (this.clientOverview()?.fullName || 'SOCIO STEEL BODY GYM').toUpperCase();
    this.pseStep.set(false);
    this.cusCodePreview.set('CUS-' + Math.floor(10000000 + Math.random() * 90000000));
    this.showRenewModal.set(true);
  }

  closeRenewModal() {
    this.showRenewModal.set(false);
    this.pseStep.set(false);
  }

  getSelectedPlan() {
    return this.availablePlans.find(p => p.id === this.renewForm.membershipId) || this.availablePlans[0];
  }

  getSelectedPseBankName(): string {
    return this.pseBanksList.find(b => b.code === this.renewForm.bankCode)?.name || 'Bancolombia';
  }

  getDetectedCardBrand(): string {
    const raw = (this.renewForm.cardNumber || '').replace(/\D/g, '');
    if (raw.startsWith('4')) return 'VISA';
    if (/^(5[1-5]|2[2-7])/.test(raw)) return 'MASTERCARD';
    if (/^3[47]/.test(raw)) return 'AMEX';
    return 'VISA';
  }

  formatClientCardNumber(event: any): void {
    const digits = (event.target.value || '').replace(/\D/g, '').substring(0, 16);
    const groups = digits.match(/.{1,4}/g);
    this.renewForm.cardNumber = groups ? groups.join(' ') : digits;
  }

  formatClientCardExpiry(event: any): void {
    const digits = (event.target.value || '').replace(/\D/g, '').substring(0, 4);
    if (digits.length >= 3) {
      this.renewForm.cardExpiry = digits.substring(0, 2) + '/' + digits.substring(2, 4);
    } else {
      this.renewForm.cardExpiry = digits;
    }
  }

  fillClientDemoCard(brand: 'VISA' | 'MASTERCARD' = 'VISA'): void {
    this.renewForm.cardNumber = brand === 'VISA' ? '4532 8910 4242 4242' : '5412 7534 8899 5100';
    this.renewForm.cardHolder = (this.clientOverview()?.fullName || 'SOCIO STEEL BODY GYM').toUpperCase();
    this.renewForm.cardExpiry = '08/29';
    this.renewForm.cardCvv = '384';
    this.renewForm.installments = 1;
  }

  proceedClientPseBank(): void {
    const err = validateOnlinePaymentInput({
      paymentMethod: 'PSE',
      bankCode: this.renewForm.bankCode,
      documentNumber: this.renewForm.documentNumber,
      customerEmail: this.clientOverview()?.email || '',
      customerPhone: this.renewForm.customerPhone
    });
    if (err) {
      this.showFlashMessage('error', err);
      return;
    }
    this.pseStep.set(true);
  }

  saveBiometrics(generateRoutine: boolean) {
    if (this.isSavingBiometrics() || this.isGeneratingAi()) return;
    const userId = this.clientOverview()?.userId || this.authService.getUserId();
    if (!userId) return;

    if (this.bioForm.weight != null && (this.bioForm.weight < 20 || this.bioForm.weight > 400)) {
      this.showFlashMessage('error', 'El peso debe estar entre 20 kg y 400 kg.');
      return;
    }
    if (this.bioForm.height != null && (this.bioForm.height < 0.5 || this.bioForm.height > 300)) {
      this.showFlashMessage('error', 'La estatura debe ser un valor positivo válido.');
      return;
    }

    if (generateRoutine) {
      this.isGeneratingAi.set(true);
    } else {
      this.isSavingBiometrics.set(true);
    }

    const payload = {
      ...this.bioForm,
      generateRoutine
    };

    this.dashboardService.saveUserBiometrics(userId, payload).pipe(
      timeout(35000),
      finalize(() => {
        this.isSavingBiometrics.set(false);
        this.isGeneratingAi.set(false);
      })
    ).subscribe({
      next: (res) => {
        this.showBiometricsModal.set(false);
        this.showFlashMessage('success', res.message || 'Datos biométricos actualizados.');
        this.loadClientData();
      },
      error: (err) => {
        this.showFlashMessage('error', extractApiError(err, 'No se pudieron guardar las medidas o el servidor tardó demasiado.'));
      }
    });
  }

  triggerAiRoutineDirectly() {
    if (this.isGeneratingAi() || this.isSavingBiometrics()) return;
    const bio = this.clientOverview()?.biometrics;
    if (!bio || !bio.weight) {
      this.openBiometricsModal();
      return;
    }
    const userId = this.clientOverview()?.userId || this.authService.getUserId();
    if (!userId) return;

    this.isGeneratingAi.set(true);
    this.dashboardService.saveUserBiometrics(userId, {
      weight: bio.weight,
      height: bio.height,
      waist: bio.waist,
      chest: bio.chest,
      leftArm: bio.leftArm,
      hip: bio.hip,
      leftThigh: bio.leftThigh,
      goal: bio.goal,
      limitations: bio.limitations,
      dietaryRestrictions: bio.dietaryRestrictions,
      generateRoutine: true
    }).pipe(
      timeout(35000),
      finalize(() => this.isGeneratingAi.set(false))
    ).subscribe({
      next: (res) => {
        this.showFlashMessage('success', res.message || '¡Rutina de 4 semanas calibrada con IA exitosamente!');
        this.loadClientData();
      },
      error: (err) => {
        this.showFlashMessage('error', extractApiError(err, 'No se pudo generar la rutina con IA.'));
      }
    });
  }

  openQrCheckInScanner() {
    this.qrAccess.open('SCAN');
  }

  openMyDigitalQrCard() {
    this.qrAccess.open('CARD');
  }

  registerSelfCheckIn() {
    if (this.isCheckingIn()) return;
    this.isCheckingIn.set(true);
    this.dashboardService.registerCheckIn().subscribe({
      next: (res) => {
        this.isCheckingIn.set(false);
        this.showFlashMessage('success', res.message || '¡Check-in de asistencia registrado!');
        this.loadClientData();
      },
      error: (err) => {
        this.isCheckingIn.set(false);
        this.showFlashMessage('error', extractApiError(err, 'Error al registrar asistencia.'));
      }
    });
  }

  confirmOnlineRenewal() {
    if (this.isProcessingPayment()) return;
    const validationErr = validateOnlinePaymentInput({
      ...this.renewForm,
      customerEmail: this.clientOverview()?.email || ''
    });
    if (validationErr) {
      this.showFlashMessage('error', validationErr);
      return;
    }
    this.isProcessingPayment.set(true);
    const rawCard = (this.renewForm.cardNumber || '').replace(/\D/g, '');
    const last4 = rawCard.slice(-4);

    const payload = {
      ...this.renewForm,
      bankName: this.getSelectedPseBankName(),
      cardBrand: this.getDetectedCardBrand(),
      cardLast4: last4,
      nequiPhone: this.renewForm.customerPhone
    };

    this.dashboardService.renewClientMembership(payload).subscribe({
      next: (res) => {
        this.isProcessingPayment.set(false);
        this.showRenewModal.set(false);
        this.pseStep.set(false);
        this.showFlashMessage('success', res.message || '¡Membresía renovada y activada exitosamente!');
        this.loadClientData();
      },
      error: (err) => {
        this.isProcessingPayment.set(false);
        this.showFlashMessage('error', extractApiError(err, 'Error al procesar el pago en línea.'));
      }
    });
  }

  private showFlashMessage(type: 'success' | 'error', text: string) {
    this.actionFeedback.set({ type, text });
    setTimeout(() => {
      this.actionFeedback.set(null);
    }, 6000);
  }

  ngOnInit() {
    this.loadClientData();
  }

  ngAfterViewInit() {
    this.isViewInitialized = true;
    this.renderChart();
  }

  ngOnDestroy() {
    if (this.chartInstance) {
      this.chartInstance.destroy();
      this.chartInstance = null;
    }
  }

  loadClientData() {
    this.isLoading.set(true);
    this.errorMessage.set('');

    this.dashboardService.getClientOverview().subscribe({
      next: (data) => {
        this.clientOverview.set(data);
        this.isLoading.set(false);
        if (this.isViewInitialized) {
          setTimeout(() => this.renderChart(), 50);
        }
      },
      error: (err) => {
        console.error('Error al cargar dashboard de cliente:', err);
        this.errorMessage.set('No se pudo cargar la información del socio.');
        this.isLoading.set(false);
      }
    });
  }

  private renderChart() {
    const canvas = this.clientChartCanvas?.nativeElement || (document.getElementById('clientAttendanceChart') as HTMLCanvasElement);
    if (!canvas) return;

    const existingChart = Chart.getChart(canvas);
    if (existingChart) {
      existingChart.destroy();
    }
    if (this.chartInstance) {
      this.chartInstance.destroy();
      this.chartInstance = null;
    }

    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    // Gradient for client sessions
    const gradientPrimary = ctx.createLinearGradient(0, 0, 0, 240);
    gradientPrimary.addColorStop(0, 'rgba(129, 140, 248, 0.45)');
    gradientPrimary.addColorStop(1, 'rgba(99, 102, 241, 0.0)');

    const trend = this.clientOverview()?.attendanceTrend;
    const labels = trend?.labels?.length ? trend.labels : ['Semana 1', 'Semana 2', 'Semana 3', 'Semana 4'];
    const sessions = trend?.sessions?.length ? trend.sessions : [3, 4, 3, 4];
    const targets = trend?.target?.length ? trend.target : [4, 4, 4, 4];

    this.chartInstance = new Chart(canvas, {
      type: 'line',
      data: {
        labels: labels,
        datasets: [
          {
            label: 'Días Entrenados',
            data: sessions,
            borderColor: '#818CF8',
            backgroundColor: gradientPrimary,
            borderWidth: 3,
            pointBackgroundColor: '#818CF8',
            pointBorderColor: '#FFFFFF',
            pointBorderWidth: 2,
            pointRadius: 5,
            pointHoverRadius: 7,
            fill: true,
            tension: 0.38
          },
          {
            label: 'Meta Semanal (Objetivo)',
            data: targets,
            borderColor: '#34D399',
            borderDash: [6, 6],
            borderWidth: 2,
            pointRadius: 0,
            fill: false,
            tension: 0.1
          }
        ]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        interaction: {
          mode: 'index',
          intersect: false
        },
        plugins: {
          legend: {
            display: true,
            position: 'top',
            align: 'end',
            labels: {
              color: '#94A3B8',
              font: {
                size: 11,
                weight: 'bold'
              },
              usePointStyle: true,
              boxWidth: 8
            }
          },
          tooltip: {
            backgroundColor: 'rgba(15, 23, 42, 0.95)',
            titleColor: '#F8FAFC',
            bodyColor: '#CBD5E1',
            borderColor: 'rgba(255, 255, 255, 0.15)',
            borderWidth: 1,
            padding: 10,
            displayColors: true,
            callbacks: {
              label: (item) => `${item.dataset.label}: ${item.parsed.y} días`
            }
          }
        },
        scales: {
          x: {
            grid: {
              color: 'rgba(255, 255, 255, 0.04)'
            },
            ticks: {
              color: '#94A3B8',
              font: {
                size: 11
              }
            }
          },
          y: {
            grid: {
              color: 'rgba(255, 255, 255, 0.06)'
            },
            ticks: {
              color: '#94A3B8',
              font: {
                size: 11
              },
              stepSize: 1
            },
            min: 0,
            max: 6
          }
        }
      }
    });
  }

  goToClasses() {
    this.router.navigate(['/classes']);
  }

  goToExercises() {
    this.router.navigate(['/exercises']);
  }

  goToMachines() {
    this.router.navigate(['/machines']);
  }
}
