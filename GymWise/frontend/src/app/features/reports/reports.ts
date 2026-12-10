import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { 
  ReportService, 
  FinancialReport, 
  FinancialReportItem, 
  MembershipReport, 
  MembershipReportItem, 
  ClassReport, 
  ClassReportItem,
  VipTrainerReport,
  VipTrainerReportItem,
  VipSessionDetail,
  CreateVipSessionDTO
} from '../../core/services/report.service';
import { AuthService } from '../../core/services/auth.service';
import { UserService } from '../../core/services/user.service';
import { PlatformService } from '../../core/services/platform.service';
import { extractApiError } from '../../core/utils/validation.utils';
import { UserProfile } from '../../core/models/user-profile.model';
import * as ExcelJS from 'exceljs';

export type ReportCategory = 'FINANCIAL' | 'MEMBERSHIPS' | 'CLASSES' | 'VIP_TRAINERS';
export type PeriodFilter = 'TODAY' | 'THIS_WEEK' | 'THIS_MONTH' | 'LAST_MONTH' | 'CUSTOM';

@Component({
  selector: 'app-reports',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './reports.html',
  styleUrl: './reports.scss'
})
export class Reports implements OnInit {
  private reportService = inject(ReportService);
  private authService = inject(AuthService);
  private userService = inject(UserService);
  private platformService = inject(PlatformService);

  // Active Category & Period
  activeCategory = signal<ReportCategory>('FINANCIAL');
  selectedPeriod = signal<PeriodFilter>('THIS_MONTH');

  // Custom Dates (YYYY-MM-DD)
  customStartDate = signal<string>('');
  customEndDate = signal<string>('');

  // Search & Loading
  searchQuery = signal<string>('');
  loading = signal<boolean>(false);
  errorMessage = signal<string>('');

  // Report Data
  financialData = signal<FinancialReport | null>(null);
  membershipData = signal<MembershipReport | null>(null);
  classData = signal<ClassReport | null>(null);
  vipTrainerData = signal<VipTrainerReport | null>(null);

  // VIP Sub-view (Ranking vs. 1-Hour Sessions Calendar/List)
  activeVipSubView = signal<'RANKING' | 'SESSIONS'>('RANKING');

  // Trainers & VIP Clients list for modal & quick assignment
  trainersList = signal<UserProfile[]>([]);
  vipClientsList = signal<any[]>([]);

  // 1-Hour VIP Session Schedule Modal State
  showScheduleModal = signal<boolean>(false);
  scheduleForm = {
    userId: 0,
    trainerId: 0,
    sessionDate: new Date().toISOString().split('T')[0],
    startTime: '08:00',
    notes: ''
  };
  scheduleSubmitting = signal<boolean>(false);
  scheduleMsg = signal<string>('');
  scheduleErr = signal<string>('');

  // Metadata for print/export
  generationDate = new Date();

  ngOnInit() {
    this.setDefaultDatesForPeriod('THIS_MONTH');
    this.loadCurrentReport();
  }

  // ==========================================
  // Period & Date Handlers
  // ==========================================
  setCategory(cat: ReportCategory) {
    this.activeCategory.set(cat);
    this.searchQuery.set('');
    this.loadCurrentReport();
  }

  setPeriod(period: PeriodFilter) {
    this.selectedPeriod.set(period);
    if (period !== 'CUSTOM') {
      this.setDefaultDatesForPeriod(period);
      this.loadCurrentReport();
    }
  }

  applyCustomDates() {
    if (this.customStartDate() && this.customEndDate()) {
      this.loadCurrentReport();
    }
  }

  private setDefaultDatesForPeriod(period: PeriodFilter) {
    const now = new Date();
    const y = now.getFullYear();
    const m = now.getMonth();

    const formatDate = (d: Date) => {
      const year = d.getFullYear();
      const month = String(d.getMonth() + 1).padStart(2, '0');
      const day = String(d.getDate()).padStart(2, '0');
      return `${year}-${month}-${day}`;
    };

    switch (period) {
      case 'TODAY': {
        const todayStr = formatDate(now);
        this.customStartDate.set(todayStr);
        this.customEndDate.set(todayStr);
        break;
      }
      case 'THIS_WEEK': {
        const currentDay = now.getDay();
        const diff = now.getDate() - currentDay + (currentDay === 0 ? -6 : 1); // Monday
        const monday = new Date(now.setDate(diff));
        const sunday = new Date(monday);
        sunday.setDate(monday.getDate() + 6);
        this.customStartDate.set(formatDate(monday));
        this.customEndDate.set(formatDate(sunday));
        break;
      }
      case 'THIS_MONTH': {
        const start = new Date(y, m, 1);
        const end = new Date(y, m + 1, 0);
        this.customStartDate.set(formatDate(start));
        this.customEndDate.set(formatDate(end));
        break;
      }
      case 'LAST_MONTH': {
        const start = new Date(y, m - 1, 1);
        const end = new Date(y, m, 0);
        this.customStartDate.set(formatDate(start));
        this.customEndDate.set(formatDate(end));
        break;
      }
      case 'CUSTOM':
        break;
    }
  }

  // ==========================================
  // Load Report Data
  // ==========================================
  loadCurrentReport() {
    this.loading.set(true);
    this.errorMessage.set('');
    this.generationDate = new Date();

    const start = this.customStartDate();
    const end = this.customEndDate();
    const category = this.activeCategory();

    if (category === 'FINANCIAL') {
      this.reportService.getFinancialReport(start, end).subscribe({
        next: (data) => {
          this.financialData.set(data);
          this.loading.set(false);
        },
        error: (err) => {
          this.errorMessage.set('Error al cargar reporte financiero: ' + extractApiError(err, 'Intenta nuevamente.'));
          this.loading.set(false);
        }
      });
    } else if (category === 'MEMBERSHIPS') {
      this.reportService.getMembershipReport(start, end).subscribe({
        next: (data) => {
          this.membershipData.set(data);
          this.loading.set(false);
        },
        error: (err) => {
          this.errorMessage.set('Error al cargar reporte de membresías: ' + extractApiError(err, 'Intenta nuevamente.'));
          this.loading.set(false);
        }
      });
    } else if (category === 'CLASSES') {
      this.reportService.getClassReport(start, end).subscribe({
        next: (data) => {
          this.classData.set(data);
          this.loading.set(false);
        },
        error: (err) => {
          this.errorMessage.set('Error al cargar reporte de clases: ' + extractApiError(err, 'Intenta nuevamente.'));
          this.loading.set(false);
        }
      });
    } else if (category === 'VIP_TRAINERS') {
      this.reportService.getVipTrainerReport(start, end).subscribe({
        next: (data) => {
          this.vipTrainerData.set(data);
          this.loading.set(false);
        },
        error: (err) => {
          this.errorMessage.set('Error al cargar reporte de entrenadores VIP: ' + extractApiError(err, 'Intenta nuevamente.'));
          this.loading.set(false);
        }
      });
      this.ensureTrainersAndClientsLoaded();
    }
  }

  // ==========================================
  // Computed Filtered Tables
  // ==========================================
  filteredFinancialItems = computed<FinancialReportItem[]>(() => {
    const report = this.financialData();
    if (!report) return [];
    const q = this.searchQuery().toLowerCase().trim();
    if (!q) return report.items;
    return report.items.filter(item => 
      item.customerName?.toLowerCase().includes(q) ||
      item.customerEmail?.toLowerCase().includes(q) ||
      item.reference?.toLowerCase().includes(q) ||
      item.paymentMethod?.toLowerCase().includes(q) ||
      item.status?.toLowerCase().includes(q)
    );
  });

  filteredMembershipItems = computed<MembershipReportItem[]>(() => {
    const report = this.membershipData();
    if (!report) return [];
    const q = this.searchQuery().toLowerCase().trim();
    if (!q) return report.items;
    return report.items.filter(item => 
      item.memberName?.toLowerCase().includes(q) ||
      item.email?.toLowerCase().includes(q) ||
      item.document?.toLowerCase().includes(q) ||
      item.membershipName?.toLowerCase().includes(q) ||
      item.status?.toLowerCase().includes(q)
    );
  });

  filteredClassItems = computed<ClassReportItem[]>(() => {
    const report = this.classData();
    if (!report) return [];
    const q = this.searchQuery().toLowerCase().trim();
    if (!q) return report.items;
    return report.items.filter(item => 
      item.className?.toLowerCase().includes(q) ||
      item.instructorName?.toLowerCase().includes(q) ||
      item.room?.toLowerCase().includes(q)
    );
  });

  filteredVipTrainers = computed<VipTrainerReportItem[]>(() => {
    const report = this.vipTrainerData();
    if (!report) return [];
    const q = this.searchQuery().toLowerCase().trim();
    if (!q) return report.trainers;
    return report.trainers.filter(t => 
      t.trainerName?.toLowerCase().includes(q) ||
      t.email?.toLowerCase().includes(q) ||
      t.phoneNumber?.toLowerCase().includes(q) ||
      t.assignedMemberNames?.some(m => m.toLowerCase().includes(q))
    );
  });

  filteredVipSessions = computed<VipSessionDetail[]>(() => {
    const report = this.vipTrainerData();
    if (!report) return [];
    const q = this.searchQuery().toLowerCase().trim();
    if (!q) return report.recentSessions;
    return report.recentSessions.filter(s => 
      s.trainerName?.toLowerCase().includes(q) ||
      s.memberName?.toLowerCase().includes(q) ||
      s.membershipName?.toLowerCase().includes(q) ||
      s.notes?.toLowerCase().includes(q) ||
      s.status?.toLowerCase().includes(q)
    );
  });

  // ==========================================
  // VIP Trainers & Sessions Modal Handlers
  // ==========================================
  ensureTrainersAndClientsLoaded() {
    this.userService.findAll().subscribe({
      next: (users) => {
        this.trainersList.set(users.filter(u => Number(u.idRol) === 2));
      }
    });

    this.reportService.getMembershipReport().subscribe({
      next: (memReport) => {
        const vipMembers = (memReport.items || []).filter(m =>
          (m.membershipName || '').toLowerCase().includes('vip') ||
          (m.membershipName || '').toLowerCase().includes('personalizado')
        );
        this.vipClientsList.set(vipMembers);
      }
    });
  }

  setVipSubView(view: 'RANKING' | 'SESSIONS') {
    this.activeVipSubView.set(view);
  }

  openScheduleModal(trainerId?: number, userId?: number) {
    this.ensureTrainersAndClientsLoaded();
    const defaultDate = this.customStartDate() || new Date().toISOString().split('T')[0];
    this.scheduleForm = {
      userId: userId || (this.vipClientsList()[0]?.userId || 0),
      trainerId: trainerId || (this.trainersList()[0]?.idUser || 0),
      sessionDate: defaultDate,
      startTime: '08:00',
      notes: ''
    };
    this.scheduleMsg.set('');
    this.scheduleErr.set('');
    this.showScheduleModal.set(true);
  }

  closeScheduleModal() {
    this.showScheduleModal.set(false);
  }

  saveVipSession() {
    if (!this.scheduleForm.userId || !this.scheduleForm.trainerId || !this.scheduleForm.sessionDate || !this.scheduleForm.startTime) {
      this.scheduleErr.set('Por favor completa todos los campos obligatorios.');
      return;
    }
    const todayLocal = new Date();
    const todayStr = `${todayLocal.getFullYear()}-${String(todayLocal.getMonth() + 1).padStart(2, '0')}-${String(todayLocal.getDate()).padStart(2, '0')}`;
    if (this.scheduleForm.sessionDate < todayStr) {
      this.scheduleErr.set('No puedes agendar una sesión VIP en una fecha pasada.');
      return;
    }

    this.scheduleSubmitting.set(true);
    this.scheduleErr.set('');
    this.scheduleMsg.set('');

    const dto: CreateVipSessionDTO = {
      userId: Number(this.scheduleForm.userId),
      trainerId: Number(this.scheduleForm.trainerId),
      sessionDate: this.scheduleForm.sessionDate,
      startTime: this.scheduleForm.startTime,
      notes: this.scheduleForm.notes
    };

    this.reportService.scheduleVipSession(dto).subscribe({
      next: () => {
        this.scheduleSubmitting.set(false);
        this.scheduleMsg.set('¡Sesión VIP de 1 hora programada con éxito!');
        this.loadCurrentReport();
        setTimeout(() => {
          this.closeScheduleModal();
        }, 1200);
      },
      error: (err) => {
        this.scheduleSubmitting.set(false);
        this.scheduleErr.set(extractApiError(err, 'Error al agendar la sesión VIP.'));
      }
    });
  }

  assignTrainerToMember(userId: number, trainerId: number) {
    this.reportService.assignTrainer(userId, trainerId).subscribe({
      next: () => {
        this.loadCurrentReport();
      },
      error: (err) => {
        console.error('Error assigning trainer', err);
        this.errorMessage.set(extractApiError(err, 'No se pudo asignar el entrenador.'));
      }
    });
  }

  // ==========================================
  // Period Label helper
  // ==========================================
  getPeriodLabel(): string {
    switch (this.selectedPeriod()) {
      case 'TODAY': return 'Hoy';
      case 'THIS_WEEK': return 'Esta Semana';
      case 'THIS_MONTH': return 'Este Mes';
      case 'LAST_MONTH': return 'Mes Anterior';
      case 'CUSTOM': return `Personalizado (${this.customStartDate()} al ${this.customEndDate()})`;
      default: return '';
    }
  }

  getCategoryTitle(): string {
    switch (this.activeCategory()) {
      case 'FINANCIAL': return 'Reporte de Ingresos y Recaudación';
      case 'MEMBERSHIPS': return 'Reporte de Membresías y Vencimientos';
      case 'CLASSES': return 'Reporte de Asistencia a Clases';
      case 'VIP_TRAINERS': return 'Reporte de Demanda de Entrenadores VIP (1 Hora)';
    }
  }

  // ==========================================
  // Export Actions
  // ==========================================
  getSuggestedReportFilename(): string {
    let categoryPrefix = 'Reporte';
    switch (this.activeCategory()) {
      case 'FINANCIAL':
        categoryPrefix = 'Reporte_Financiero';
        break;
      case 'MEMBERSHIPS':
        categoryPrefix = 'Reporte_Membresias';
        break;
      case 'CLASSES':
        categoryPrefix = 'Reporte_Clases';
        break;
      case 'VIP_TRAINERS':
        categoryPrefix = 'Reporte_Entrenadores_VIP';
        break;
    }

    const start = this.customStartDate();
    const end = this.customEndDate();
    let datePart = '';
    if (start && end) {
      datePart = start === end ? `_${start}` : `_${start}_al_${end}`;
    } else {
      const today = new Date().toISOString().split('T')[0];
      datePart = `_${today}`;
    }

    return `SteelBodyGym_${categoryPrefix}${datePart}`;
  }

  exportPDF() {
    const filename = this.getSuggestedReportFilename();
    const html = this.generateExecutiveReportHtml(filename);

    if (this.platformService.isNative) {
      this.platformService.exportHtmlDocumentOrPrint(
        filename,
        html,
        `Reporte Ejecutivo Steel Body Gym - ${this.getCategoryTitle()}`,
        () => window.print()
      );
      return;
    }

    // Save previous document title to restore it after print dialog closes
    const originalTitle = document.title;
    document.title = filename;

    // Create an isolated hidden iframe so no app navigation or styles bleed through
    const iframe = document.createElement('iframe');
    iframe.style.position = 'fixed';
    iframe.style.right = '0';
    iframe.style.bottom = '0';
    iframe.style.width = '0';
    iframe.style.height = '0';
    iframe.style.border = '0';
    iframe.setAttribute('title', filename);
    document.body.appendChild(iframe);

    const doc = iframe.contentWindow?.document;
    if (!doc) {
      window.print();
      document.title = originalTitle;
      return;
    }

    doc.open();
    doc.write(html);
    doc.close();
    doc.title = filename;

    const restoreTitle = () => {
      document.title = originalTitle;
    };

    window.addEventListener('afterprint', restoreTitle, { once: true });
    iframe.contentWindow?.addEventListener('afterprint', restoreTitle, { once: true });

    // Trigger print once rendered
    setTimeout(() => {
      iframe.contentWindow?.focus();
      iframe.contentWindow?.print();
      setTimeout(() => {
        restoreTitle();
        if (document.body.contains(iframe)) {
          document.body.removeChild(iframe);
        }
      }, 2000);
    }, 350);
  }

  private generateExecutiveReportHtml(docFilename: string): string {
    const cat = this.activeCategory();
    const periodLabel = this.getPeriodLabel();
    const title = this.getCategoryTitle();
    const adminName = this.authService.getUserName() || 'Administrador Steel Body Gym';
    const nowStr = this.formatDateTime(new Date());
    const dateRangeStr = `${this.formatDateOnly(this.customStartDate())} - ${this.formatDateOnly(this.customEndDate())}`;

    let kpisHtml = '';
    let tableHtml = '';

    if (cat === 'FINANCIAL') {
      const data = this.financialData();
      const items = this.filteredFinancialItems();
      const totalRev = this.formatCurrency(data?.totalRevenue);
      const avgTicket = this.formatCurrency(data?.averageTicket);
      const pendingAmt = this.formatCurrency(data?.pendingAmount);

      kpisHtml = `
        <div class="kpi-grid">
          <div class="kpi-card emerald">
            <div class="kpi-label">Total Recaudado</div>
            <div class="kpi-value text-emerald">${totalRev}</div>
            <div class="kpi-hint">${data?.approvedTransactions || 0} pagos aprobados</div>
          </div>
          <div class="kpi-card indigo">
            <div class="kpi-label">Transacciones Totales</div>
            <div class="kpi-value">${data?.totalTransactions || 0}</div>
            <div class="kpi-hint">Volumen total registrado</div>
          </div>
          <div class="kpi-card cyan">
            <div class="kpi-label">Ticket Promedio</div>
            <div class="kpi-value text-cyan">${avgTicket}</div>
            <div class="kpi-hint">Ingreso medio por suscripción</div>
          </div>
          <div class="kpi-card amber">
            <div class="kpi-label">Pendiente por Cobrar</div>
            <div class="kpi-value text-amber">${pendingAmt}</div>
            <div class="kpi-hint">${data?.pendingTransactions || 0} transacciones en trámite</div>
          </div>
        </div>
      `;

      let rowsHtml = '';
      if (items.length === 0) {
        rowsHtml = `<tr><td colspan="8" class="text-center empty-cell">No se encontraron transacciones en el periodo evaluado.</td></tr>`;
      } else {
        rowsHtml = items.map(item => {
          const st = (item.status || '').toLowerCase();
          const badgeClass = (st === 'aprobado' || st === 'approved') ? 'success' : (st === 'pendiente' || st === 'pending') ? 'warning' : 'danger';
          return `
            <tr>
              <td class="code-cell">#${item.id}</td>
              <td><span class="badge-code">${this.escapeHtml(item.reference)}</span></td>
              <td>
                <strong>${this.escapeHtml(item.customerName)}</strong><br>
                <span class="sub-text">${this.escapeHtml(item.customerEmail)}</span>
              </td>
              <td>${this.escapeHtml(item.concept)}</td>
              <td><span class="pill-badge">${this.escapeHtml(item.paymentMethod)}</span></td>
              <td class="text-right"><strong>${this.formatCurrency(item.amount)}</strong></td>
              <td class="text-center"><span class="badge-status ${badgeClass}">${this.escapeHtml(item.status)}</span></td>
              <td>${this.formatDateTime(item.date)}</td>
            </tr>
          `;
        }).join('');
      }

      tableHtml = `
        <table class="report-table">
          <thead>
            <tr>
              <th style="width: 50px;">ID</th>
              <th style="width: 140px;">Referencia</th>
              <th>Socio / Cliente</th>
              <th>Concepto</th>
              <th style="width: 100px;">Método</th>
              <th style="width: 130px; text-align: right;">Monto</th>
              <th style="width: 100px; text-align: center;">Estado</th>
              <th style="width: 130px;">Fecha y Hora</th>
            </tr>
          </thead>
          <tbody>
            ${rowsHtml}
          </tbody>
          <tfoot>
            <tr>
              <td colspan="5"><strong>TOTAL GENERAL (${items.length} transacciones)</strong></td>
              <td class="text-right"><strong>${totalRev}</strong></td>
              <td colspan="2"></td>
            </tr>
          </tfoot>
        </table>
      `;

    } else if (cat === 'MEMBERSHIPS') {
      const data = this.membershipData();
      const items = this.filteredMembershipItems();

      kpisHtml = `
        <div class="kpi-grid">
          <div class="kpi-card indigo">
            <div class="kpi-label">Socios Evaluados</div>
            <div class="kpi-value">${data?.totalEvaluated || 0}</div>
            <div class="kpi-hint">Base total con membresía</div>
          </div>
          <div class="kpi-card emerald">
            <div class="kpi-label">Membresías Activas</div>
            <div class="kpi-value text-emerald">${data?.activeCount || 0}</div>
            <div class="kpi-hint">Al día con acceso vigente</div>
          </div>
          <div class="kpi-card amber">
            <div class="kpi-label">Próximas a Vencer (&le; 7 días)</div>
            <div class="kpi-value text-amber">${data?.expiringSoonCount || 0}</div>
            <div class="kpi-hint">Oportunidad de renovación</div>
          </div>
          <div class="kpi-card rose">
            <div class="kpi-label">Membresías Vencidas</div>
            <div class="kpi-value text-rose">${data?.expiredCount || 0}</div>
            <div class="kpi-hint">Requieren reactivación</div>
          </div>
        </div>
      `;

      let rowsHtml = '';
      if (items.length === 0) {
        rowsHtml = `<tr><td colspan="8" class="text-center empty-cell">No se encontraron socios para este reporte.</td></tr>`;
      } else {
        rowsHtml = items.map(m => {
          const st = m.status || '';
          const badgeClass = st === 'AL_DIA' ? 'success' : st === 'POR_VENCER' ? 'warning' : 'danger';
          const label = st === 'AL_DIA' ? 'Al Día' : st === 'POR_VENCER' ? 'Por Vencer' : st === 'VENCIDO' ? 'Vencido' : 'Sin Plan';
          const daysText = m.daysRemaining >= 0 ? `${m.daysRemaining} días` : `Venció hace ${-m.daysRemaining} d`;
          return `
            <tr>
              <td class="code-cell">#${m.id || m.userId}</td>
              <td>
                <strong>${this.escapeHtml(m.memberName)}</strong><br>
                <span class="sub-text">${this.escapeHtml(m.email)}</span>
              </td>
              <td>${this.escapeHtml(m.phoneNumber || 'Sin registro')}</td>
              <td>${this.escapeHtml(m.document || 'N/A')}</td>
              <td><span class="pill-badge">${this.escapeHtml(m.membershipName)}</span></td>
              <td>${m.expirationDate ? this.formatDateOnly(m.expirationDate) : 'Indefinida'}</td>
              <td><span class="days-text ${m.daysRemaining <= 7 && m.daysRemaining >= 0 ? 'text-amber' : m.daysRemaining < 0 ? 'text-rose' : 'text-emerald'}"><strong>${daysText}</strong></span></td>
              <td class="text-center"><span class="badge-status ${badgeClass}">${label}</span></td>
            </tr>
          `;
        }).join('');
      }

      tableHtml = `
        <table class="report-table">
          <thead>
            <tr>
              <th style="width: 50px;">ID</th>
              <th>Socio / Miembro</th>
              <th style="width: 120px;">Contacto</th>
              <th style="width: 110px;">Documento</th>
              <th style="width: 140px;">Plan / Membresía</th>
              <th style="width: 110px;">Vencimiento</th>
              <th style="width: 110px;">Días Restantes</th>
              <th style="width: 100px; text-align: center;">Estado</th>
            </tr>
          </thead>
          <tbody>
            ${rowsHtml}
          </tbody>
          <tfoot>
            <tr>
              <td colspan="8">
                <strong>RESUMEN: ${items.length} socios registrados | ${data?.activeCount || 0} Activos | ${data?.expiringSoonCount || 0} Por vencer | ${data?.expiredCount || 0} Vencidos</strong>
              </td>
            </tr>
          </tfoot>
        </table>
      `;

    } else if (cat === 'CLASSES') {
      const data = this.classData();
      const items = this.filteredClassItems();

      kpisHtml = `
        <div class="kpi-grid">
          <div class="kpi-card indigo">
            <div class="kpi-label">Sesiones Programadas</div>
            <div class="kpi-value">${data?.totalSessions || 0}</div>
            <div class="kpi-hint">Clases programadas en el periodo</div>
          </div>
          <div class="kpi-card emerald">
            <div class="kpi-label">Asistencias Efectivas</div>
            <div class="kpi-value text-emerald">${data?.totalAttendances || 0}</div>
            <div class="kpi-hint">Socios presentes confirmados</div>
          </div>
          <div class="kpi-card cyan">
            <div class="kpi-label">Ocupación Promedio</div>
            <div class="kpi-value text-cyan">${data?.averageOccupancyPercent || 0}%</div>
            <div class="kpi-hint">Uso de capacidad instalada</div>
          </div>
          <div class="kpi-card rose">
            <div class="kpi-label">Inasistencias Registradas</div>
            <div class="kpi-value text-rose">${data?.totalAbsences || 0}</div>
            <div class="kpi-hint">Inscritos que no asistieron</div>
          </div>
        </div>
      `;

      let rowsHtml = '';
      if (items.length === 0) {
        rowsHtml = `<tr><td colspan="11" class="text-center empty-cell">No se encontraron clases programadas en este periodo.</td></tr>`;
      } else {
        rowsHtml = items.map(c => {
          const occClass = c.occupancyRate >= 80 ? 'high' : c.occupancyRate >= 50 ? 'med' : 'low';
          return `
            <tr>
              <td class="code-cell">#${c.scheduleId}</td>
              <td><strong>${this.escapeHtml(c.className)}</strong></td>
              <td>${this.escapeHtml(c.instructorName)}</td>
              <td>${this.formatDateOnly(c.startTime)}</td>
              <td>${this.formatTimeOnly(c.startTime)} - ${this.formatTimeOnly(c.endTime)}</td>
              <td>${this.escapeHtml(c.room)}</td>
              <td class="text-center">${c.maxCapacity}</td>
              <td class="text-center"><strong>${c.enrolledCount}</strong></td>
              <td class="text-center"><strong style="color: #047857;">${c.attendedCount}</strong></td>
              <td class="text-center"><strong style="color: #b91c1c;">${c.absentCount}</strong></td>
              <td class="text-center">
                <span class="occupancy-pill ${occClass}">${c.occupancyRate}%</span>
              </td>
            </tr>
          `;
        }).join('');
      }

      tableHtml = `
        <table class="report-table">
          <thead>
            <tr>
              <th style="width: 45px;">ID</th>
              <th>Disciplina</th>
              <th>Instructor</th>
              <th style="width: 85px;">Fecha</th>
              <th style="width: 95px;">Horario</th>
              <th style="width: 90px;">Sala</th>
              <th style="width: 60px; text-align: center;">Aforo</th>
              <th style="width: 65px; text-align: center;">Inscritos</th>
              <th style="width: 75px; text-align: center;">Presentes</th>
              <th style="width: 75px; text-align: center;">Ausentes</th>
              <th style="width: 85px; text-align: center;">% Ocupación</th>
            </tr>
          </thead>
          <tbody>
            ${rowsHtml}
          </tbody>
          <tfoot>
            <tr>
              <td colspan="11">
                <strong>RESUMEN: ${items.length} sesiones | ${data?.totalAttendances || 0} asistencias efectivas | ${data?.totalAbsences || 0} ausencias | ${data?.averageOccupancyPercent || 0}% ocupación media</strong>
              </td>
            </tr>
          </tfoot>
        </table>
      `;
    } else if (cat === 'VIP_TRAINERS') {
      const data = this.vipTrainerData();
      const trainers = this.filteredVipTrainers();
      const sessions = this.filteredVipSessions();

      kpisHtml = `
        <div class="kpi-grid">
          <div class="kpi-card emerald">
            <div class="kpi-label">Entrenador Más Solicitado</div>
            <div class="kpi-value text-emerald" style="font-size: 13pt;">${this.escapeHtml(data?.topTrainerName || 'Sin datos')}</div>
            <div class="kpi-hint">${data?.topTrainerHours || 0} horas dedicadas acumuladas</div>
          </div>
          <div class="kpi-card indigo">
            <div class="kpi-label">Socios VIP con Entrenador</div>
            <div class="kpi-value">${data?.totalVipMembersWithTrainer || 0}</div>
            <div class="kpi-hint">Membresías VIP / Personalizadas asignadas</div>
          </div>
          <div class="kpi-card cyan">
            <div class="kpi-label">Horas 1 a 1 Realizadas</div>
            <div class="kpi-value text-cyan">${data?.totalDedicatedHours || 0} hrs</div>
            <div class="kpi-hint">${data?.totalCompletedSessions || 0} sesiones de 1h cumplidas</div>
          </div>
          <div class="kpi-card amber">
            <div class="kpi-label">Tasa de Cobertura VIP</div>
            <div class="kpi-value text-amber">${data?.assignmentCoverageRate || 0}%</div>
            <div class="kpi-hint">${data?.totalScheduledSessions || 0} citas de 1h agendadas</div>
          </div>
        </div>
      `;

      let trainerRows = '';
      if (trainers.length === 0) {
        trainerRows = `<tr><td colspan="8" class="text-center empty-cell">No se encontraron entrenadores para este periodo.</td></tr>`;
      } else {
        trainerRows = trainers.map((t, idx) => {
          const rankBadge = idx === 0 ? 'badge-rank gold' : idx === 1 ? 'badge-rank silver' : idx === 2 ? 'badge-rank bronze' : 'badge-rank';
          const membersList = (t.assignedMemberNames && t.assignedMemberNames.length > 0)
            ? t.assignedMemberNames.map(m => `<span class="pill-badge">${this.escapeHtml(m)}</span>`).join(' ')
            : '<span style="color:#94a3b8; font-style:italic;">Sin socios asignados</span>';
          const workloadClass = t.workloadStatus === 'ALTA_DEMANDA' ? 'danger' : t.workloadStatus === 'MODERADA' ? 'warning' : 'success';
          const workloadLabel = t.workloadStatus === 'ALTA_DEMANDA' ? 'Alta Demanda' : t.workloadStatus === 'MODERADA' ? 'Moderada' : 'Disponible';

          return `
            <tr>
              <td class="text-center"><span class="${rankBadge}">#${idx + 1}</span></td>
              <td>
                <strong>${this.escapeHtml(t.trainerName)}</strong><br>
                <span class="sub-text">${this.escapeHtml(t.email)}</span>
              </td>
              <td>${this.escapeHtml(t.phoneNumber || 'Sin teléfono')}</td>
              <td class="text-center"><strong>${t.assignedVipMembersCount}</strong></td>
              <td class="text-center"><strong>${t.totalHoursDedicated} hrs</strong></td>
              <td class="text-center">
                <span class="occupancy-pill ${t.demandSharePercent >= 40 ? 'high' : t.demandSharePercent >= 20 ? 'med' : 'low'}">
                  ${t.demandSharePercent}%
                </span>
              </td>
              <td class="text-center"><span class="badge-status ${workloadClass}">${workloadLabel}</span></td>
              <td>${membersList}</td>
            </tr>
          `;
        }).join('');
      }

      tableHtml = `
        <div style="margin-bottom: 6px; font-weight: 700; font-size: 8.5pt; color: #0f172a; text-transform: uppercase; letter-spacing: 0.3px;">
          Ranking y Cuota de Demanda de Entrenadores VIP
        </div>
        <table class="report-table">
          <thead>
            <tr>
              <th style="width: 45px; text-align: center;">Rank</th>
              <th>Entrenador Dedicado</th>
              <th style="width: 95px;">Teléfono</th>
              <th style="width: 75px; text-align: center;">Socios VIP</th>
              <th style="width: 80px; text-align: center;">Horas (1h)</th>
              <th style="width: 80px; text-align: center;">% Demanda</th>
              <th style="width: 95px; text-align: center;">Estado Carga</th>
              <th>Socios VIP Atendidos</th>
            </tr>
          </thead>
          <tbody>
            ${trainerRows}
          </tbody>
          <tfoot>
            <tr>
              <td colspan="3"><strong>TOTALES</strong></td>
              <td class="text-center"><strong>${data?.totalVipMembersWithTrainer || 0}</strong></td>
              <td class="text-center"><strong>${data?.totalDedicatedHours || 0} hrs</strong></td>
              <td colspan="3"><strong>${data?.totalCompletedSessions || 0} sesiones cumplidas | ${data?.totalScheduledSessions || 0} sesiones agendadas</strong></td>
            </tr>
          </tfoot>
        </table>
      `;

      if (sessions.length > 0) {
        const sessionRows = sessions.slice(0, 15).map(s => {
          const st = s.status?.toLowerCase();
          const badgeClass = st === 'completed' ? 'success' : st === 'scheduled' ? 'warning' : 'danger';
          const stLabel = st === 'completed' ? 'Realizada' : st === 'scheduled' ? 'Agendada' : 'Cancelada';
          return `
            <tr>
              <td class="code-cell">#${s.sessionId}</td>
              <td>${this.formatDateOnly(s.sessionDate)}</td>
              <td><strong>${this.formatTimeOnly(s.startTime)} - ${this.formatTimeOnly(s.endTime)}</strong></td>
              <td><strong>${this.escapeHtml(s.memberName)}</strong></td>
              <td><span class="pill-badge">${this.escapeHtml(s.membershipName)}</span></td>
              <td><strong>${this.escapeHtml(s.trainerName)}</strong></td>
              <td class="text-center"><span class="badge-status ${badgeClass}">${stLabel}</span></td>
              <td>${this.escapeHtml(s.notes)}</td>
            </tr>
          `;
        }).join('');

        tableHtml += `
          <div style="margin-top: 14px; margin-bottom: 6px; font-weight: 700; font-size: 8.5pt; color: #0f172a; text-transform: uppercase; letter-spacing: 0.3px;">
            Agenda Reciente de Sesiones Personalizadas de 1 Hora (${sessions.length} citas registradas)
          </div>
          <table class="report-table">
            <thead>
              <tr>
                <th style="width: 45px;">ID</th>
                <th style="width: 85px;">Fecha</th>
                <th style="width: 95px;">Horario (1h)</th>
                <th>Socio VIP</th>
                <th style="width: 120px;">Membresía</th>
                <th>Entrenador Asignado</th>
                <th style="width: 85px; text-align: center;">Estado</th>
                <th>Notas / Objetivo</th>
              </tr>
            </thead>
            <tbody>
              ${sessionRows}
            </tbody>
          </table>
        `;
      }
    }

    return `
      <!DOCTYPE html>
      <html lang="es">
      <head>
        <meta charset="utf-8">
        <title>${docFilename}</title>
        <style>
          @page {
            size: A4 landscape;
            margin: 10mm 12mm;
          }
          * {
            box-sizing: border-box;
            margin: 0;
            padding: 0;
            -webkit-print-color-adjust: exact !important;
            print-color-adjust: exact !important;
          }
          body {
            font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
            color: #0f172a;
            background: #ffffff;
            font-size: 8.5pt;
            line-height: 1.35;
          }
          .report-sheet {
            width: 100%;
          }
          /* HEADER */
          .doc-header {
            display: flex;
            justify-content: space-between;
            align-items: flex-start;
            border-bottom: 2.5px solid #0f172a;
            padding-bottom: 10px;
            margin-bottom: 12px;
          }
          .brand-col h1 {
            font-size: 22pt;
            font-weight: 900;
            color: #0f172a;
            letter-spacing: -0.5px;
            margin-bottom: 2px;
          }
          .brand-col h1 span {
            color: #4f46e5;
          }
          .brand-tagline {
            font-size: 8pt;
            color: #475569;
            font-weight: 500;
          }
          .meta-col {
            background: #f8fafc;
            border: 1px solid #cbd5e1;
            border-radius: 6px;
            padding: 8px 14px;
            min-width: 320px;
            text-align: right;
          }
          .meta-title {
            font-size: 8.5pt;
            font-weight: 800;
            color: #4f46e5;
            text-transform: uppercase;
            letter-spacing: 0.5px;
            border-bottom: 1px solid #e2e8f0;
            padding-bottom: 3px;
            margin-bottom: 4px;
          }
          .meta-row {
            font-size: 7.8pt;
            color: #334155;
            margin-bottom: 2px;
          }
          .meta-row strong {
            color: #0f172a;
          }

          /* KPI GRID */
          .kpi-grid {
            display: grid;
            grid-template-columns: repeat(4, 1fr);
            gap: 10px;
            margin-bottom: 14px;
          }
          .kpi-card {
            background: #f8fafc;
            border: 1px solid #cbd5e1;
            border-radius: 6px;
            padding: 8px 12px;
            border-left: 4px solid #4f46e5;
          }
          .kpi-card.emerald { border-left-color: #059669; }
          .kpi-card.indigo  { border-left-color: #4f46e5; }
          .kpi-card.cyan    { border-left-color: #0284c7; }
          .kpi-card.amber   { border-left-color: #d97706; }
          .kpi-card.rose    { border-left-color: #dc2626; }
          .kpi-label {
            font-size: 7.5pt;
            font-weight: 700;
            color: #475569;
            text-transform: uppercase;
            letter-spacing: 0.3px;
            margin-bottom: 2px;
          }
          .kpi-value {
            font-size: 15pt;
            font-weight: 800;
            color: #0f172a;
            line-height: 1.2;
          }
          .kpi-hint {
            font-size: 7.2pt;
            color: #64748b;
            margin-top: 2px;
          }
          .text-emerald { color: #047857; }
          .text-cyan    { color: #0369a1; }
          .text-amber   { color: #b45309; }
          .text-rose    { color: #b91c1c; }

          /* TABLE */
          .report-table {
            width: 100%;
            border-collapse: collapse;
            font-size: 8pt;
            margin-bottom: 14px;
          }
          .report-table thead th {
            background: #f1f5f9;
            color: #0f172a;
            font-weight: 700;
            font-size: 7.5pt;
            text-transform: uppercase;
            letter-spacing: 0.3px;
            padding: 6px 8px;
            border-top: 1.5px solid #0f172a;
            border-bottom: 1.5px solid #94a3b8;
            text-align: left;
          }
          .report-table tbody td {
            padding: 5.5px 8px;
            border-bottom: 1px solid #e2e8f0;
            color: #1e293b;
            vertical-align: middle;
          }
          .report-table tbody tr:nth-child(even) {
            background: #f8fafc;
          }
          .report-table tfoot td {
            background: #f1f5f9;
            border-top: 2px solid #0f172a;
            font-weight: 700;
            color: #0f172a;
            padding: 7px 8px;
            font-size: 8pt;
          }
          .text-center { text-align: center; }
          .text-right  { text-align: right; }
          .code-cell   { font-family: Consolas, monospace; color: #64748b; font-size: 7.5pt; }
          .sub-text    { font-size: 7.2pt; color: #64748b; }
          .empty-cell  { padding: 24px; color: #64748b; }

          /* BADGES */
          .badge-code {
            font-family: Consolas, monospace;
            background: #f1f5f9;
            border: 1px solid #cbd5e1;
            padding: 1px 4px;
            border-radius: 3px;
            font-size: 7.5pt;
            color: #1e293b;
          }
          .pill-badge {
            background: #f1f5f9;
            border: 1px solid #cbd5e1;
            padding: 1px 6px;
            border-radius: 4px;
            font-size: 7.2pt;
            font-weight: 600;
            color: #334155;
          }
          .badge-status {
            display: inline-block;
            padding: 2px 6px;
            border-radius: 4px;
            font-size: 7pt;
            font-weight: 700;
            text-transform: uppercase;
            letter-spacing: 0.3px;
          }
          .badge-status.success {
            background: #ecfdf5;
            color: #047857;
            border: 1px solid #a7f3d0;
          }
          .badge-status.warning {
            background: #fffbeb;
            color: #b45309;
            border: 1px solid #fde68a;
          }
          .badge-status.danger {
            background: #fef2f2;
            color: #b91c1c;
            border: 1px solid #fecdd3;
          }
          .occupancy-pill {
            display: inline-block;
            padding: 2px 6px;
            border-radius: 4px;
            font-weight: 700;
            font-size: 7.5pt;
          }
          .occupancy-pill.high { background: #ecfdf5; color: #047857; border: 1px solid #a7f3d0; }
          .occupancy-pill.med  { background: #f0f9ff; color: #0369a1; border: 1px solid #bae6fd; }
          .occupancy-pill.low  { background: #fef2f2; color: #b91c1c; border: 1px solid #fecdd3; }
          .badge-rank {
            display: inline-block;
            padding: 2px 7px;
            border-radius: 4px;
            font-weight: 800;
            font-size: 7.5pt;
          }
          .badge-rank.gold   { background: #fef3c7; color: #92400e; border: 1px solid #fcd34d; }
          .badge-rank.silver { background: #f1f5f9; color: #475569; border: 1px solid #cbd5e1; }
          .badge-rank.bronze { background: #ffedd5; color: #9a3412; border: 1px solid #fdba74; }
        </style>
      </head>
      <body>
        <div class="report-sheet">
          <div class="doc-header">
            <div class="brand-col">
              <h1>Steel <span>Body Gym</span></h1>
              <div class="brand-tagline">Sistema Integral de Gestión y Control Deportivo</div>
            </div>
            <div class="meta-col">
              <div class="meta-title">${title}</div>
              <div class="meta-row"><strong>Periodo:</strong> ${periodLabel}</div>
              <div class="meta-row"><strong>Rango de Fechas:</strong> ${dateRangeStr}</div>
              <div class="meta-row"><strong>Generado:</strong> ${nowStr}</div>
              <div class="meta-row"><strong>Generado por:</strong> ${this.escapeHtml(adminName)}</div>
            </div>
          </div>

          ${kpisHtml}
          ${tableHtml}
        </div>
      </body>
      </html>
    `;
  }

  private formatCurrency(val: number | null | undefined): string {
    const amount = val || 0;
    return new Intl.NumberFormat('es-CO', {
      style: 'currency',
      currency: 'COP',
      maximumFractionDigits: 0
    }).format(amount);
  }

  private formatDateTime(val: string | Date | null | undefined): string {
    if (!val) return 'N/A';
    const d = new Date(val);
    if (isNaN(d.getTime())) return String(val);
    const pad = (n: number) => n < 10 ? '0' + n : String(n);
    return `${pad(d.getDate())}/${pad(d.getMonth() + 1)}/${d.getFullYear()} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
  }

  private formatDateOnly(val: string | Date | null | undefined): string {
    if (!val) return 'N/A';
    const d = new Date(val);
    if (isNaN(d.getTime())) return String(val);
    const pad = (n: number) => n < 10 ? '0' + n : String(n);
    return `${pad(d.getDate())}/${pad(d.getMonth() + 1)}/${d.getFullYear()}`;
  }

  private formatTimeOnly(val: string | Date | null | undefined): string {
    if (!val) return '00:00';
    const d = new Date(val);
    if (isNaN(d.getTime())) return String(val);
    const pad = (n: number) => n < 10 ? '0' + n : String(n);
    return `${pad(d.getHours())}:${pad(d.getMinutes())}`;
  }

  private escapeHtml(str: any): string {
    if (str === null || str === undefined) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  async exportExcel() {
    const cat = this.activeCategory();
    const filename = this.getSuggestedReportFilename();
    const adminName = this.authService.getUserName() || 'Administrador Steel Body Gym';
    const nowStr = this.formatDateTime(new Date());
    const dateRangeStr = `${this.formatDateOnly(this.customStartDate())} al ${this.formatDateOnly(this.customEndDate())}`;

    const workbook = new ExcelJS.Workbook();
    workbook.creator = 'Steel Body Gym System';
    workbook.lastModifiedBy = adminName;
    workbook.created = new Date();
    workbook.modified = new Date();

    const borderThin: Partial<ExcelJS.Borders> = {
      top: { style: 'thin', color: { argb: 'FFCBD5E1' } },
      left: { style: 'thin', color: { argb: 'FFCBD5E1' } },
      bottom: { style: 'thin', color: { argb: 'FFCBD5E1' } },
      right: { style: 'thin', color: { argb: 'FFCBD5E1' } }
    };

    if (cat === 'FINANCIAL') {
      const data = this.financialData();
      const items = this.filteredFinancialItems();
      const sheet = workbook.addWorksheet('Ingresos_y_Finanzas', { views: [{ showGridLines: true }] });

      // Column widths
      sheet.columns = [
        { width: 8 },  // A: ID
        { width: 25 }, // B: Referencia
        { width: 28 }, // C: Socio
        { width: 32 }, // D: Email
        { width: 24 }, // E: Concepto
        { width: 14 }, // F: Metodo
        { width: 18 }, // G: Monto
        { width: 10 }, // H: Moneda
        { width: 16 }, // I: Estado
        { width: 20 }  // J: Fecha
      ];

      // Row 1: Header Banner
      sheet.mergeCells('A1:J1');
      const r1 = sheet.getCell('A1');
      r1.value = 'STEEL BODY GYM | SISTEMA INTEGRAL DE GESTIÓN Y CONTROL DEPORTIVO';
      r1.font = { name: 'Segoe UI', size: 13, bold: true, color: { argb: 'FFFFFFFF' } };
      r1.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF0F172A' } };
      r1.alignment = { horizontal: 'center', vertical: 'middle' };
      sheet.getRow(1).height = 32;

      // Row 2: Subtitle Banner
      sheet.mergeCells('A2:J2');
      const r2 = sheet.getCell('A2');
      r2.value = 'REPORTE EJECUTIVO: INGRESOS Y TRANSACCIONES FINANCIERAS';
      r2.font = { name: 'Segoe UI', size: 10.5, bold: true, color: { argb: 'FFFFFFFF' } };
      r2.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF4F46E5' } };
      r2.alignment = { horizontal: 'center', vertical: 'middle' };
      sheet.getRow(2).height = 24;

      // Row 3: Blank
      sheet.getRow(3).height = 8;

      // Row 4: Metadata Bar
      sheet.mergeCells('A4:B4');
      sheet.getCell('A4').value = `Periodo: ${this.getPeriodLabel()}`;
      sheet.mergeCells('C4:E4');
      sheet.getCell('C4').value = `Rango Fechas: ${dateRangeStr}`;
      sheet.mergeCells('F4:H4');
      sheet.getCell('F4').value = `Emisión: ${nowStr}`;
      sheet.mergeCells('I4:J4');
      sheet.getCell('I4').value = `Generado por: ${adminName}`;

      ['A4', 'C4', 'F4', 'I4'].forEach(c => {
        const cell = sheet.getCell(c);
        cell.font = { name: 'Segoe UI', size: 9, bold: true, color: { argb: 'FF334155' } };
        cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFF1F5F9' } };
        cell.alignment = { horizontal: 'center', vertical: 'middle' };
        cell.border = borderThin;
      });
      sheet.getRow(4).height = 22;

      // Row 5: Blank
      sheet.getRow(5).height = 10;

      // Row 6 & 7: 4 KPI Cards
      // Card 1: Total Recaudado
      sheet.mergeCells('A6:B6');
      sheet.getCell('A6').value = 'TOTAL RECAUDADO';
      sheet.mergeCells('A7:B7');
      sheet.getCell('A7').value = data?.totalRevenue || 0;
      sheet.getCell('A7').numFmt = '"$"#,##0';

      // Card 2: Transacciones
      sheet.mergeCells('C6:E6');
      sheet.getCell('C6').value = 'TRANSACCIONES REGISTRADAS';
      sheet.mergeCells('C7:E7');
      sheet.getCell('C7').value = `${data?.totalTransactions || 0} (${data?.approvedTransactions || 0} aprobadas)`;

      // Card 3: Ticket Promedio
      sheet.mergeCells('F6:H6');
      sheet.getCell('F6').value = 'TICKET PROMEDIO';
      sheet.mergeCells('F7:H7');
      sheet.getCell('F7').value = data?.averageTicket || 0;
      sheet.getCell('F7').numFmt = '"$"#,##0';

      // Card 4: Pendiente por Cobrar
      sheet.mergeCells('I6:J6');
      sheet.getCell('I6').value = 'PENDIENTE POR COBRAR';
      sheet.mergeCells('I7:J7');
      sheet.getCell('I7').value = data?.pendingAmount || 0;
      sheet.getCell('I7').numFmt = '"$"#,##0';

      const kpiCards = [
        { top: 'A6', val: 'A7', fg: 'FFECFDF5', text: 'FF047857' },
        { top: 'C6', val: 'C7', fg: 'FFEEF2FF', text: 'FF4338CA' },
        { top: 'F6', val: 'F7', fg: 'FFF0F9FF', text: 'FF0369A1' },
        { top: 'I6', val: 'I7', fg: 'FFFFFBEB', text: 'FFB45309' }
      ];

      kpiCards.forEach(card => {
        const topCell = sheet.getCell(card.top);
        topCell.font = { name: 'Segoe UI', size: 8.5, bold: true, color: { argb: card.text } };
        topCell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: card.fg } };
        topCell.alignment = { horizontal: 'center', vertical: 'middle' };
        topCell.border = borderThin;

        const valCell = sheet.getCell(card.val);
        valCell.font = { name: 'Segoe UI', size: 12, bold: true, color: { argb: card.text } };
        valCell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: card.fg } };
        valCell.alignment = { horizontal: 'center', vertical: 'middle' };
        valCell.border = borderThin;
      });
      sheet.getRow(6).height = 18;
      sheet.getRow(7).height = 24;

      // Row 8: Blank
      sheet.getRow(8).height = 10;

      // Row 9: Section Header
      sheet.mergeCells('A9:J9');
      const r9 = sheet.getCell('A9');
      r9.value = 'DETALLE CONSOLIDADO DE TRANSACCIONES';
      r9.font = { name: 'Segoe UI', size: 10, bold: true, color: { argb: 'FF0F172A' } };
      r9.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFF8FAFC' } };
      r9.alignment = { horizontal: 'left', vertical: 'middle', indent: 1 };
      sheet.getRow(9).height = 22;

      // Row 10: Table Column Headers
      const headers = ['ID', 'Referencia', 'Socio / Cliente', 'Email', 'Concepto', 'Método', 'Monto', 'Moneda', 'Estado', 'Fecha y Hora'];
      const headerRow = sheet.getRow(10);
      headerRow.values = headers;
      headerRow.height = 26;

      for (let c = 1; c <= 10; c++) {
        const cell = headerRow.getCell(c);
        cell.font = { name: 'Segoe UI', size: 9.5, bold: true, color: { argb: 'FFFFFFFF' } };
        cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF1E293B' } };
        cell.alignment = { horizontal: c === 7 ? 'right' : (c === 1 || c === 8 || c === 9 || c === 10 ? 'center' : 'left'), vertical: 'middle' };
        cell.border = borderThin;
      }

      // Rows 11+: Data
      let curRow = 11;
      for (const item of items) {
        const row = sheet.getRow(curRow);
        const st = (item.status || '').toUpperCase();
        const statusLabel = st === 'APPROVED' ? 'Aprobado' : st === 'PENDING' ? 'Pendiente' : st === 'DECLINED' ? 'Rechazado' : item.status;
        const rowBg = curRow % 2 === 0 ? 'FFF8FAFC' : 'FFFFFFFF';

        row.values = [
          item.id,
          item.reference,
          item.customerName,
          item.customerEmail,
          item.concept,
          item.paymentMethod,
          item.amount || 0,
          item.currency,
          statusLabel,
          this.formatDateTime(item.date)
        ];
        row.height = 22;

        for (let c = 1; c <= 10; c++) {
          const cell = row.getCell(c);
          cell.font = { name: 'Segoe UI', size: 9, color: { argb: 'FF1E293B' } };
          cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: rowBg } };
          cell.border = borderThin;
          cell.alignment = { vertical: 'middle', horizontal: c === 7 ? 'right' : (c === 1 || c === 8 || c === 9 || c === 10 ? 'center' : 'left') };

          if (c === 7) {
            cell.numFmt = '"$"#,##0';
            cell.font = { name: 'Segoe UI', size: 9, bold: true, color: { argb: 'FF065F46' } };
          }

          if (c === 9) {
            cell.font = { name: 'Segoe UI', size: 8.5, bold: true };
            if (st === 'APPROVED') {
              cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFECFDF5' } };
              cell.font = { name: 'Segoe UI', size: 8.5, bold: true, color: { argb: 'FF047857' } };
            } else if (st === 'PENDING') {
              cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFFFFBEB' } };
              cell.font = { name: 'Segoe UI', size: 8.5, bold: true, color: { argb: 'FFB45309' } };
            } else {
              cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFFEF2F2' } };
              cell.font = { name: 'Segoe UI', size: 8.5, bold: true, color: { argb: 'FFB91C1C' } };
            }
          }
        }
        curRow++;
      }

      // Total Row
      const totalRow = sheet.getRow(curRow);
      totalRow.values = ['TOTAL GENERAL', '', '', '', '', '', { formula: `SUM(G11:G${curRow - 1})` }, 'COP', `${items.length} regs`, ''];
      totalRow.height = 24;

      for (let c = 1; c <= 10; c++) {
        const cell = totalRow.getCell(c);
        cell.font = { name: 'Segoe UI', size: 9.5, bold: true, color: { argb: 'FF0F172A' } };
        cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFF1F5F9' } };
        cell.border = {
          top: { style: 'double', color: { argb: 'FF0F172A' } },
          bottom: { style: 'medium', color: { argb: 'FF0F172A' } },
          left: borderThin.left,
          right: borderThin.right
        };
        cell.alignment = { vertical: 'middle', horizontal: c === 7 ? 'right' : (c === 8 || c === 9 ? 'center' : 'left') };
        if (c === 7) cell.numFmt = '"$"#,##0';
      }

      sheet.autoFilter = { from: { row: 10, column: 1 }, to: { row: curRow - 1, column: 10 } };

    } else if (cat === 'MEMBERSHIPS') {
      const data = this.membershipData();
      const items = this.filteredMembershipItems();
      const sheet = workbook.addWorksheet('Membresias_y_Socios', { views: [{ showGridLines: true }] });

      sheet.columns = [
        { width: 8 },  // A: ID
        { width: 28 }, // B: Socio
        { width: 32 }, // C: Email
        { width: 18 }, // D: Telefono
        { width: 16 }, // E: Documento
        { width: 24 }, // F: Membresia
        { width: 18 }, // G: Vencimiento
        { width: 16 }, // H: Dias
        { width: 16 }  // I: Estado
      ];

      // Banner 1
      sheet.mergeCells('A1:I1');
      const r1 = sheet.getCell('A1');
      r1.value = 'STEEL BODY GYM | SISTEMA INTEGRAL DE GESTIÓN Y CONTROL DEPORTIVO';
      r1.font = { name: 'Segoe UI', size: 13, bold: true, color: { argb: 'FFFFFFFF' } };
      r1.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF0F172A' } };
      r1.alignment = { horizontal: 'center', vertical: 'middle' };
      sheet.getRow(1).height = 32;

      // Banner 2
      sheet.mergeCells('A2:I2');
      const r2 = sheet.getCell('A2');
      r2.value = 'REPORTE EJECUTIVO: ESTADO DE MEMBRESÍAS Y SOCIOS';
      r2.font = { name: 'Segoe UI', size: 10.5, bold: true, color: { argb: 'FFFFFFFF' } };
      r2.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF4F46E5' } };
      r2.alignment = { horizontal: 'center', vertical: 'middle' };
      sheet.getRow(2).height = 24;

      sheet.getRow(3).height = 8;

      // Metadata Bar
      sheet.mergeCells('A4:B4');
      sheet.getCell('A4').value = `Periodo: ${this.getPeriodLabel()}`;
      sheet.mergeCells('C4:D4');
      sheet.getCell('C4').value = `Rango Fechas: ${dateRangeStr}`;
      sheet.mergeCells('E4:G4');
      sheet.getCell('E4').value = `Emisión: ${nowStr}`;
      sheet.mergeCells('H4:I4');
      sheet.getCell('H4').value = `Generado por: ${adminName}`;

      ['A4', 'C4', 'E4', 'H4'].forEach(c => {
        const cell = sheet.getCell(c);
        cell.font = { name: 'Segoe UI', size: 9, bold: true, color: { argb: 'FF334155' } };
        cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFF1F5F9' } };
        cell.alignment = { horizontal: 'center', vertical: 'middle' };
        cell.border = borderThin;
      });
      sheet.getRow(4).height = 22;

      sheet.getRow(5).height = 10;

      // KPI Cards
      sheet.mergeCells('A6:B6');
      sheet.getCell('A6').value = 'SOCIOS EVALUADOS';
      sheet.mergeCells('A7:B7');
      sheet.getCell('A7').value = data?.totalEvaluated || 0;

      sheet.mergeCells('C6:D6');
      sheet.getCell('C6').value = 'MEMBRESÍAS ACTIVAS';
      sheet.mergeCells('C7:D7');
      sheet.getCell('C7').value = data?.activeCount || 0;

      sheet.mergeCells('E6:G6');
      sheet.getCell('E6').value = 'PRÓXIMAS A VENCER (<= 7d)';
      sheet.mergeCells('E7:G7');
      sheet.getCell('E7').value = data?.expiringSoonCount || 0;

      sheet.mergeCells('H6:I6');
      sheet.getCell('H6').value = 'MEMBRESÍAS VENCIDAS';
      sheet.mergeCells('H7:I7');
      sheet.getCell('H7').value = data?.expiredCount || 0;

      const kpisMem = [
        { top: 'A6', val: 'A7', fg: 'FFEEF2FF', text: 'FF4338CA' },
        { top: 'C6', val: 'C7', fg: 'FFECFDF5', text: 'FF047857' },
        { top: 'E6', val: 'E7', fg: 'FFFFFBEB', text: 'FFB45309' },
        { top: 'H6', val: 'H7', fg: 'FFFEF2F2', text: 'FFB91C1C' }
      ];

      kpisMem.forEach(card => {
        const topCell = sheet.getCell(card.top);
        topCell.font = { name: 'Segoe UI', size: 8.5, bold: true, color: { argb: card.text } };
        topCell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: card.fg } };
        topCell.alignment = { horizontal: 'center', vertical: 'middle' };
        topCell.border = borderThin;

        const valCell = sheet.getCell(card.val);
        valCell.font = { name: 'Segoe UI', size: 12, bold: true, color: { argb: card.text } };
        valCell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: card.fg } };
        valCell.alignment = { horizontal: 'center', vertical: 'middle' };
        valCell.border = borderThin;
      });
      sheet.getRow(6).height = 18;
      sheet.getRow(7).height = 24;

      sheet.getRow(8).height = 10;

      // Table Header
      sheet.mergeCells('A9:I9');
      const r9 = sheet.getCell('A9');
      r9.value = 'DETALLE CONSOLIDADO DE SOCIOS Y ESTADO DE SUSCRIPCIÓN';
      r9.font = { name: 'Segoe UI', size: 10, bold: true, color: { argb: 'FF0F172A' } };
      r9.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFF8FAFC' } };
      r9.alignment = { horizontal: 'left', vertical: 'middle', indent: 1 };
      sheet.getRow(9).height = 22;

      const headers = ['ID', 'Socio / Miembro', 'Email', 'Teléfono', 'Documento', 'Plan / Membresía', 'Fecha Vencimiento', 'Días Restantes', 'Estado'];
      const headerRow = sheet.getRow(10);
      headerRow.values = headers;
      headerRow.height = 26;

      for (let c = 1; c <= 9; c++) {
        const cell = headerRow.getCell(c);
        cell.font = { name: 'Segoe UI', size: 9.5, bold: true, color: { argb: 'FFFFFFFF' } };
        cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF1E293B' } };
        cell.alignment = { horizontal: c === 1 || c === 7 || c === 8 || c === 9 ? 'center' : 'left', vertical: 'middle' };
        cell.border = borderThin;
      }

      let curRow = 11;
      for (const m of items) {
        const row = sheet.getRow(curRow);
        const st = m.status || '';
        const statusLabel = st === 'AL_DIA' ? 'Al Día' : st === 'POR_VENCER' ? 'Por Vencer' : st === 'VENCIDO' ? 'Vencido' : 'Sin Plan';
        const rowBg = curRow % 2 === 0 ? 'FFF8FAFC' : 'FFFFFFFF';

        row.values = [
          m.id || m.userId,
          m.memberName,
          m.email,
          m.phoneNumber || 'Sin registro',
          m.document || 'N/A',
          m.membershipName,
          m.expirationDate ? this.formatDateOnly(m.expirationDate) : 'Indefinida',
          m.daysRemaining,
          statusLabel
        ];
        row.height = 22;

        for (let c = 1; c <= 9; c++) {
          const cell = row.getCell(c);
          cell.font = { name: 'Segoe UI', size: 9, color: { argb: 'FF1E293B' } };
          cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: rowBg } };
          cell.border = borderThin;
          cell.alignment = { vertical: 'middle', horizontal: c === 1 || c === 7 || c === 8 || c === 9 ? 'center' : 'left' };

          if (c === 8) {
            cell.font = { name: 'Segoe UI', size: 9, bold: true };
            if (m.daysRemaining <= 7 && m.daysRemaining >= 0) {
              cell.font = { name: 'Segoe UI', size: 9, bold: true, color: { argb: 'FFB45309' } };
            } else if (m.daysRemaining < 0) {
              cell.font = { name: 'Segoe UI', size: 9, bold: true, color: { argb: 'FFB91C1C' } };
            } else {
              cell.font = { name: 'Segoe UI', size: 9, bold: true, color: { argb: 'FF047857' } };
            }
          }

          if (c === 9) {
            cell.font = { name: 'Segoe UI', size: 8.5, bold: true };
            if (st === 'AL_DIA') {
              cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFECFDF5' } };
              cell.font = { name: 'Segoe UI', size: 8.5, bold: true, color: { argb: 'FF047857' } };
            } else if (st === 'POR_VENCER') {
              cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFFFFBEB' } };
              cell.font = { name: 'Segoe UI', size: 8.5, bold: true, color: { argb: 'FFB45309' } };
            } else {
              cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFFEF2F2' } };
              cell.font = { name: 'Segoe UI', size: 8.5, bold: true, color: { argb: 'FFB91C1C' } };
            }
          }
        }
        curRow++;
      }

      // Total Row
      const totalRow = sheet.getRow(curRow);
      totalRow.values = ['TOTAL SOCIOS', `${items.length} evaluados`, '', '', '', '', '', '', ''];
      totalRow.height = 24;

      for (let c = 1; c <= 9; c++) {
        const cell = totalRow.getCell(c);
        cell.font = { name: 'Segoe UI', size: 9.5, bold: true, color: { argb: 'FF0F172A' } };
        cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFF1F5F9' } };
        cell.border = {
          top: { style: 'double', color: { argb: 'FF0F172A' } },
          bottom: { style: 'medium', color: { argb: 'FF0F172A' } },
          left: borderThin.left,
          right: borderThin.right
        };
        cell.alignment = { vertical: 'middle', horizontal: c === 1 ? 'center' : 'left' };
      }

      sheet.autoFilter = { from: { row: 10, column: 1 }, to: { row: curRow - 1, column: 9 } };

    } else if (cat === 'CLASSES') {
      const data = this.classData();
      const items = this.filteredClassItems();
      const sheet = workbook.addWorksheet('Asistencia_Clases', { views: [{ showGridLines: true }] });

      sheet.columns = [
        { width: 8 },  // A: ID
        { width: 24 }, // B: Disciplina
        { width: 24 }, // C: Instructor
        { width: 14 }, // D: Fecha
        { width: 14 }, // E: Inicio
        { width: 14 }, // F: Fin
        { width: 16 }, // G: Sala
        { width: 14 }, // H: Aforo
        { width: 12 }, // I: Inscritos
        { width: 12 }, // J: Presentes
        { width: 12 }, // K: Ausentes
        { width: 15 }  // L: % Ocupacion
      ];

      // Banner 1
      sheet.mergeCells('A1:L1');
      const r1 = sheet.getCell('A1');
      r1.value = 'STEEL BODY GYM | SISTEMA INTEGRAL DE GESTIÓN Y CONTROL DEPORTIVO';
      r1.font = { name: 'Segoe UI', size: 13, bold: true, color: { argb: 'FFFFFFFF' } };
      r1.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF0F172A' } };
      r1.alignment = { horizontal: 'center', vertical: 'middle' };
      sheet.getRow(1).height = 32;

      // Banner 2
      sheet.mergeCells('A2:L2');
      const r2 = sheet.getCell('A2');
      r2.value = 'REPORTE EJECUTIVO: ASISTENCIA Y OCUPACIÓN DE CLASES';
      r2.font = { name: 'Segoe UI', size: 10.5, bold: true, color: { argb: 'FFFFFFFF' } };
      r2.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF4F46E5' } };
      r2.alignment = { horizontal: 'center', vertical: 'middle' };
      sheet.getRow(2).height = 24;

      sheet.getRow(3).height = 8;

      // Metadata Bar
      sheet.mergeCells('A4:C4');
      sheet.getCell('A4').value = `Periodo: ${this.getPeriodLabel()}`;
      sheet.mergeCells('D4:F4');
      sheet.getCell('D4').value = `Rango Fechas: ${dateRangeStr}`;
      sheet.mergeCells('G4:I4');
      sheet.getCell('G4').value = `Emisión: ${nowStr}`;
      sheet.mergeCells('J4:L4');
      sheet.getCell('J4').value = `Generado por: ${adminName}`;

      ['A4', 'D4', 'G4', 'J4'].forEach(c => {
        const cell = sheet.getCell(c);
        cell.font = { name: 'Segoe UI', size: 9, bold: true, color: { argb: 'FF334155' } };
        cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFF1F5F9' } };
        cell.alignment = { horizontal: 'center', vertical: 'middle' };
        cell.border = borderThin;
      });
      sheet.getRow(4).height = 22;

      sheet.getRow(5).height = 10;

      // KPI Cards
      sheet.mergeCells('A6:C6');
      sheet.getCell('A6').value = 'SESIONES PROGRAMADAS';
      sheet.mergeCells('A7:C7');
      sheet.getCell('A7').value = data?.totalSessions || 0;

      sheet.mergeCells('D6:F6');
      sheet.getCell('D6').value = 'ASISTENCIAS EFECTIVAS';
      sheet.mergeCells('D7:F7');
      sheet.getCell('D7').value = data?.totalAttendances || 0;

      sheet.mergeCells('G6:I6');
      sheet.getCell('G6').value = 'OCUPACIÓN PROMEDIO';
      sheet.mergeCells('G7:I7');
      sheet.getCell('G7').value = (data?.averageOccupancyPercent || 0) / 100;
      sheet.getCell('G7').numFmt = '0.0%';

      sheet.mergeCells('J6:L6');
      sheet.getCell('J6').value = 'INASISTENCIAS REGISTRADAS';
      sheet.mergeCells('J7:L7');
      sheet.getCell('J7').value = data?.totalAbsences || 0;

      const kpisCls = [
        { top: 'A6', val: 'A7', fg: 'FFEEF2FF', text: 'FF4338CA' },
        { top: 'D6', val: 'D7', fg: 'FFECFDF5', text: 'FF047857' },
        { top: 'G6', val: 'G7', fg: 'FFF0F9FF', text: 'FF0369A1' },
        { top: 'J6', val: 'J7', fg: 'FFFEF2F2', text: 'FFB91C1C' }
      ];

      kpisCls.forEach(card => {
        const topCell = sheet.getCell(card.top);
        topCell.font = { name: 'Segoe UI', size: 8.5, bold: true, color: { argb: card.text } };
        topCell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: card.fg } };
        topCell.alignment = { horizontal: 'center', vertical: 'middle' };
        topCell.border = borderThin;

        const valCell = sheet.getCell(card.val);
        valCell.font = { name: 'Segoe UI', size: 12, bold: true, color: { argb: card.text } };
        valCell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: card.fg } };
        valCell.alignment = { horizontal: 'center', vertical: 'middle' };
        valCell.border = borderThin;
      });
      sheet.getRow(6).height = 18;
      sheet.getRow(7).height = 24;

      sheet.getRow(8).height = 10;

      // Table Header
      sheet.mergeCells('A9:L9');
      const r9 = sheet.getCell('A9');
      r9.value = 'DETALLE CONSOLIDADO DE SESIONES Y AFORO';
      r9.font = { name: 'Segoe UI', size: 10, bold: true, color: { argb: 'FF0F172A' } };
      r9.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFF8FAFC' } };
      r9.alignment = { horizontal: 'left', vertical: 'middle', indent: 1 };
      sheet.getRow(9).height = 22;

      const headers = ['ID', 'Disciplina', 'Instructor', 'Fecha', 'Inicio', 'Fin', 'Sala', 'Aforo', 'Inscritos', 'Presentes', 'Ausentes', '% Ocupación'];
      const headerRow = sheet.getRow(10);
      headerRow.values = headers;
      headerRow.height = 26;

      for (let c = 1; c <= 12; c++) {
        const cell = headerRow.getCell(c);
        cell.font = { name: 'Segoe UI', size: 9.5, bold: true, color: { argb: 'FFFFFFFF' } };
        cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF1E293B' } };
        cell.alignment = { horizontal: c === 1 || c >= 4 ? 'center' : 'left', vertical: 'middle' };
        cell.border = borderThin;
      }

      let curRow = 11;
      for (const c of items) {
        const row = sheet.getRow(curRow);
        const rowBg = curRow % 2 === 0 ? 'FFF8FAFC' : 'FFFFFFFF';

        row.values = [
          c.scheduleId,
          c.className,
          c.instructorName,
          this.formatDateOnly(c.startTime),
          this.formatTimeOnly(c.startTime),
          this.formatTimeOnly(c.endTime),
          c.room,
          c.maxCapacity,
          c.enrolledCount,
          c.attendedCount,
          c.absentCount,
          (c.occupancyRate || 0) / 100
        ];
        row.height = 22;

        for (let col = 1; col <= 12; col++) {
          const cell = row.getCell(col);
          cell.font = { name: 'Segoe UI', size: 9, color: { argb: 'FF1E293B' } };
          cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: rowBg } };
          cell.border = borderThin;
          cell.alignment = { vertical: 'middle', horizontal: col === 1 || col >= 4 ? 'center' : 'left' };

          if (col === 10) {
            cell.font = { name: 'Segoe UI', size: 9, bold: true, color: { argb: 'FF047857' } };
          }
          if (col === 11) {
            cell.font = { name: 'Segoe UI', size: 9, bold: true, color: { argb: 'FFB91C1C' } };
          }
          if (col === 12) {
            cell.numFmt = '0.0%';
            cell.font = { name: 'Segoe UI', size: 9, bold: true };
            if (c.occupancyRate >= 80) {
              cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFECFDF5' } };
              cell.font = { name: 'Segoe UI', size: 9, bold: true, color: { argb: 'FF047857' } };
            } else if (c.occupancyRate >= 50) {
              cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFF0F9FF' } };
              cell.font = { name: 'Segoe UI', size: 9, bold: true, color: { argb: 'FF0369A1' } };
            } else {
              cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFFEF2F2' } };
              cell.font = { name: 'Segoe UI', size: 9, bold: true, color: { argb: 'FFB91C1C' } };
            }
          }
        }
        curRow++;
      }

      // Total Row
      const totalRow = sheet.getRow(curRow);
      totalRow.values = [
        'TOTALES', `${items.length} sesiones`, '', '', '', '', '',
        { formula: `SUM(H11:H${curRow - 1})` },
        { formula: `SUM(I11:I${curRow - 1})` },
        { formula: `SUM(J11:J${curRow - 1})` },
        { formula: `SUM(K11:K${curRow - 1})` },
        (data?.averageOccupancyPercent || 0) / 100
      ];
      totalRow.height = 24;

      for (let col = 1; col <= 12; col++) {
        const cell = totalRow.getCell(col);
        cell.font = { name: 'Segoe UI', size: 9.5, bold: true, color: { argb: 'FF0F172A' } };
        cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFF1F5F9' } };
        cell.border = {
          top: { style: 'double', color: { argb: 'FF0F172A' } },
          bottom: { style: 'medium', color: { argb: 'FF0F172A' } },
          left: borderThin.left,
          right: borderThin.right
        };
        cell.alignment = { vertical: 'middle', horizontal: col === 1 || col >= 4 ? 'center' : 'left' };
        if (col === 12) cell.numFmt = '0.0%';
      }

      sheet.autoFilter = { from: { row: 10, column: 1 }, to: { row: curRow - 1, column: 12 } };
    } else if (cat === 'VIP_TRAINERS') {
      const data = this.vipTrainerData();
      const trainers = this.filteredVipTrainers();
      const sheet = workbook.addWorksheet('Entrenadores_VIP', { views: [{ showGridLines: true }] });

      sheet.columns = [
        { width: 10 }, // A: Rank
        { width: 28 }, // B: Entrenador
        { width: 30 }, // C: Email
        { width: 16 }, // D: Telefono
        { width: 14 }, // E: Socios VIP
        { width: 14 }, // F: Sesiones 1h
        { width: 16 }, // G: Total Horas
        { width: 16 }, // H: % Demanda
        { width: 18 }, // I: Nivel Demanda
        { width: 38 }  // J: Socios Asignados
      ];

      // Banner 1
      sheet.mergeCells('A1:J1');
      const r1 = sheet.getCell('A1');
      r1.value = 'STEEL BODY GYM | SISTEMA INTEGRAL DE GESTIÓN Y CONTROL DEPORTIVO';
      r1.font = { name: 'Segoe UI', size: 13, bold: true, color: { argb: 'FFFFFFFF' } };
      r1.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF0F172A' } };
      r1.alignment = { horizontal: 'center', vertical: 'middle' };
      sheet.getRow(1).height = 32;

      // Banner 2
      sheet.mergeCells('A2:J2');
      const r2 = sheet.getCell('A2');
      r2.value = 'REPORTE EJECUTIVO: DEMANDA DE ENTRENADORES VIP Y SESIONES 1 A 1 (1 HORA)';
      r2.font = { name: 'Segoe UI', size: 10.5, bold: true, color: { argb: 'FFFFFFFF' } };
      r2.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF4F46E5' } };
      r2.alignment = { horizontal: 'center', vertical: 'middle' };
      sheet.getRow(2).height = 24;

      sheet.getRow(3).height = 8;

      // Metadata Bar
      sheet.mergeCells('A4:B4');
      sheet.getCell('A4').value = `Periodo: ${this.getPeriodLabel()}`;
      sheet.mergeCells('C4:E4');
      sheet.getCell('C4').value = `Rango Fechas: ${dateRangeStr}`;
      sheet.mergeCells('F4:H4');
      sheet.getCell('F4').value = `Emisión: ${nowStr}`;
      sheet.mergeCells('I4:J4');
      sheet.getCell('I4').value = `Generado por: ${adminName}`;

      ['A4', 'C4', 'F4', 'I4'].forEach(c => {
        const cell = sheet.getCell(c);
        cell.font = { name: 'Segoe UI', size: 9, bold: true, color: { argb: 'FF334155' } };
        cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFF1F5F9' } };
        cell.alignment = { horizontal: 'center', vertical: 'middle' };
        cell.border = borderThin;
      });
      sheet.getRow(4).height = 22;

      sheet.getRow(5).height = 10;

      // 4 KPI Cards
      sheet.mergeCells('A6:B6');
      sheet.getCell('A6').value = 'MÁS SOLICITADO (TOP)';
      sheet.mergeCells('A7:B7');
      sheet.getCell('A7').value = `${data?.topTrainerName || 'N/A'} (${data?.topTrainerHours || 0} hrs)`;

      sheet.mergeCells('C6:E6');
      sheet.getCell('C6').value = 'SOCIOS VIP ASIGNADOS';
      sheet.mergeCells('C7:E7');
      sheet.getCell('C7').value = data?.totalVipMembersWithTrainer || 0;

      sheet.mergeCells('F6:H6');
      sheet.getCell('F6').value = 'TOTAL HORAS 1-A-1 REALIZADAS';
      sheet.mergeCells('F7:H7');
      sheet.getCell('F7').value = `${data?.totalDedicatedHours || 0} horas`;

      sheet.mergeCells('I6:J6');
      sheet.getCell('I6').value = 'COBERTURA ASIGNACIÓN VIP';
      sheet.mergeCells('I7:J7');
      sheet.getCell('I7').value = (data?.assignmentCoverageRate || 0) / 100;
      sheet.getCell('I7').numFmt = '0.0%';

      const kpisVip = [
        { top: 'A6', val: 'A7', fg: 'FFECFDF5', text: 'FF047857' },
        { top: 'C6', val: 'C7', fg: 'FFEEF2FF', text: 'FF4338CA' },
        { top: 'F6', val: 'F7', fg: 'FFF0F9FF', text: 'FF0369A1' },
        { top: 'I6', val: 'I7', fg: 'FFFFFBEB', text: 'FFB45309' }
      ];

      kpisVip.forEach(card => {
        const topCell = sheet.getCell(card.top);
        topCell.font = { name: 'Segoe UI', size: 8.5, bold: true, color: { argb: card.text } };
        topCell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: card.fg } };
        topCell.alignment = { horizontal: 'center', vertical: 'middle' };
        topCell.border = borderThin;

        const valCell = sheet.getCell(card.val);
        valCell.font = { name: 'Segoe UI', size: 12, bold: true, color: { argb: card.text } };
        valCell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: card.fg } };
        valCell.alignment = { horizontal: 'center', vertical: 'middle' };
        valCell.border = borderThin;
      });
      sheet.getRow(6).height = 18;
      sheet.getRow(7).height = 24;

      sheet.getRow(8).height = 10;

      // Table 1 Section Header
      sheet.mergeCells('A9:J9');
      const r9 = sheet.getCell('A9');
      r9.value = 'RANKING Y CUOTA DE DEMANDA DE ENTRENADORES VIP';
      r9.font = { name: 'Segoe UI', size: 10, bold: true, color: { argb: 'FF0F172A' } };
      r9.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFF8FAFC' } };
      r9.alignment = { horizontal: 'left', vertical: 'middle', indent: 1 };
      sheet.getRow(9).height = 22;

      // Table 1 Headers
      const headers = ['Ranking', 'Entrenador Dedicado', 'Email', 'Teléfono', 'Socios VIP', 'Sesiones 1h', 'Horas Dedicadas', '% Demanda', 'Nivel Demanda', 'Socios Asignados'];
      const headerRow = sheet.getRow(10);
      headerRow.values = headers;
      headerRow.height = 26;

      for (let c = 1; c <= 10; c++) {
        const cell = headerRow.getCell(c);
        cell.font = { name: 'Segoe UI', size: 9.5, bold: true, color: { argb: 'FFFFFFFF' } };
        cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF1E293B' } };
        cell.alignment = { horizontal: c === 1 || (c >= 5 && c <= 9) ? 'center' : 'left', vertical: 'middle' };
        cell.border = borderThin;
      }

      let curRow = 11;
      trainers.forEach((t, idx) => {
        const row = sheet.getRow(curRow);
        const rowBg = curRow % 2 === 0 ? 'FFF8FAFC' : 'FFFFFFFF';
        const membersStr = (t.assignedMemberNames && t.assignedMemberNames.length > 0) ? t.assignedMemberNames.join(', ') : 'Sin socios asignados';
        const workloadLabel = t.workloadStatus === 'ALTA_DEMANDA' ? 'Alta Demanda' : t.workloadStatus === 'MODERADA' ? 'Moderada' : 'Disponible';

        row.values = [
          `#${idx + 1}`,
          t.trainerName,
          t.email,
          t.phoneNumber || 'Sin registro',
          t.assignedVipMembersCount,
          t.completedSessionsCount,
          t.totalHoursDedicated,
          t.demandSharePercent / 100,
          workloadLabel,
          membersStr
        ];
        row.height = 22;

        for (let c = 1; c <= 10; c++) {
          const cell = row.getCell(c);
          cell.font = { name: 'Segoe UI', size: 9, color: { argb: 'FF1E293B' } };
          cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: rowBg } };
          cell.border = borderThin;
          cell.alignment = { vertical: 'middle', horizontal: c === 1 || (c >= 5 && c <= 9) ? 'center' : 'left' };

          if (c === 1) {
            cell.font = { name: 'Segoe UI', size: 9, bold: true, color: { argb: idx === 0 ? 'FFB45309' : 'FF334155' } };
          }
          if (c === 7) {
            cell.font = { name: 'Segoe UI', size: 9, bold: true, color: { argb: 'FF047857' } };
          }
          if (c === 8) {
            cell.numFmt = '0.0%';
            cell.font = { name: 'Segoe UI', size: 9, bold: true };
          }
          if (c === 9) {
            cell.font = { name: 'Segoe UI', size: 8.5, bold: true };
            if (t.workloadStatus === 'ALTA_DEMANDA') {
              cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFFEF2F2' } };
              cell.font = { name: 'Segoe UI', size: 8.5, bold: true, color: { argb: 'FFB91C1C' } };
            } else if (t.workloadStatus === 'MODERADA') {
              cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFFFFBEB' } };
              cell.font = { name: 'Segoe UI', size: 8.5, bold: true, color: { argb: 'FFB45309' } };
            } else {
              cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFECFDF5' } };
              cell.font = { name: 'Segoe UI', size: 8.5, bold: true, color: { argb: 'FF047857' } };
            }
          }
        }
        curRow++;
      });

      // Total Row Table 1
      const totalRow = sheet.getRow(curRow);
      totalRow.values = [
        'TOTALES', `${trainers.length} entrenadores`, '', '',
        { formula: `SUM(E11:E${curRow - 1})` },
        { formula: `SUM(F11:F${curRow - 1})` },
        { formula: `SUM(G11:G${curRow - 1})` },
        1.0, '', ''
      ];
      totalRow.height = 24;

      for (let c = 1; c <= 10; c++) {
        const cell = totalRow.getCell(c);
        cell.font = { name: 'Segoe UI', size: 9.5, bold: true, color: { argb: 'FF0F172A' } };
        cell.fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFF1F5F9' } };
        cell.border = {
          top: { style: 'double', color: { argb: 'FF0F172A' } },
          bottom: { style: 'medium', color: { argb: 'FF0F172A' } },
          left: borderThin.left,
          right: borderThin.right
        };
        cell.alignment = { vertical: 'middle', horizontal: c === 1 || (c >= 5 && c <= 8) ? 'center' : 'left' };
        if (c === 8) cell.numFmt = '0.0%';
      }

      sheet.autoFilter = { from: { row: 10, column: 1 }, to: { row: curRow - 1, column: 10 } };
    }

    // Write buffer and trigger native share (mobile APK/PWA) or instant download in browser
    const buffer = await workbook.xlsx.writeBuffer();
    await this.platformService.exportBinaryFile(
      `${filename}.xlsx`,
      'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
      buffer as ArrayBuffer,
      `Reporte Excel Steel Body Gym - ${this.getCategoryTitle()}`
    );
  }

  exportCSV() {
    this.exportExcel();
  }
}
