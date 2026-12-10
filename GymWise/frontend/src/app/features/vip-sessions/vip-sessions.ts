import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { extractApiError } from '../../core/utils/validation.utils';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { 
  VipSessionService, 
  VipSession, 
  VipClientDetail, 
  CreateVipSessionPayload, 
  UpdateVipSessionPayload,
  AssignTrainerPayload 
} from '../../core/services/vip-session.service';
import { UserService } from '../../core/services/user.service';
import { AuthService } from '../../core/services/auth.service';
import { UserProfile } from '../../core/models/user-profile.model';

export type VipViewMode = 'TABLE' | 'TIMELINE' | 'CLIENTS';

@Component({
  selector: 'app-vip-sessions',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './vip-sessions.html',
  styleUrl: './vip-sessions.scss'
})
export class VipSessions implements OnInit {
  private vipService = inject(VipSessionService);
  private userService = inject(UserService);
  private authService = inject(AuthService);

  // User & Role State
  currentUserRole = signal<number>(this.authService.getUserRole() || 1);
  isAdmin = computed(() => this.currentUserRole() === 1);
  isTrainer = computed(() => this.currentUserRole() === 2);

  // Active View Mode
  viewMode = signal<VipViewMode>('TABLE');

  // Loading & Alerts
  loading = signal<boolean>(false);
  errorMessage = signal<string>('');
  successMessage = signal<string>('');

  // Sessions & Clients Data
  sessions = signal<VipSession[]>([]);
  vipClients = signal<VipClientDetail[]>([]);
  trainers = signal<UserProfile[]>([]);

  // Filters
  filterTrainerId = signal<number | 'ALL'>('ALL');
  filterStatus = signal<string>('ALL');
  filterSearch = signal<string>('');
  filterStartDate = signal<string>('');
  filterEndDate = signal<string>('');

  // Daily Timeline specific filter date
  timelineDate = signal<string>(new Date().toISOString().split('T')[0]);

  // Modals State
  showCreateEditModal = signal<boolean>(false);
  isEditing = signal<boolean>(false);
  editingSessionId = signal<number | null>(null);

  showAssignModal = signal<boolean>(false);
  showDeleteModal = signal<boolean>(false);
  sessionToDelete = signal<VipSession | null>(null);
  deleteSeriesOption = signal<'SINGLE' | 'SERIES'>('SINGLE');

  // Days of week metadata for recurring scheduler
  readonly weekDays = [
    { key: 'MONDAY', label: 'Lun', name: 'Lunes' },
    { key: 'TUESDAY', label: 'Mar', name: 'Martes' },
    { key: 'WEDNESDAY', label: 'Mié', name: 'Miércoles' },
    { key: 'THURSDAY', label: 'Jue', name: 'Jueves' },
    { key: 'FRIDAY', label: 'Vie', name: 'Viernes' },
    { key: 'SATURDAY', label: 'Sáb', name: 'Sábado' },
    { key: 'SUNDAY', label: 'Dom', name: 'Domingo' }
  ];

  // Form Models
  sessionForm: {
    userId: number;
    trainerId: number;
    sessionDate: string;
    startTime: string;
    status: string;
    notes: string;
    isRecurring: boolean;
    repeatDays: string[];
    updateSeries: boolean;
  } = {
    userId: 0,
    trainerId: 0,
    sessionDate: new Date().toISOString().split('T')[0],
    startTime: '08:00',
    status: 'SCHEDULED',
    notes: '',
    isRecurring: false,
    repeatDays: ['MONDAY'],
    updateSeries: false
  };

  assignForm: {
    userId: number;
    trainerId: number;
  } = {
    userId: 0,
    trainerId: 0
  };

  modalSubmitting = signal<boolean>(false);
  modalError = signal<string>('');

  // Timeline Hour Slots (06:00 to 21:00)
  readonly hourSlots: string[] = [
    '06:00', '07:00', '08:00', '09:00', '10:00', '11:00',
    '12:00', '13:00', '14:00', '15:00', '16:00', '17:00',
    '18:00', '19:00', '20:00', '21:00'
  ];

  ngOnInit() {
    this.setDefaultMonthDates();
    this.loadAllData();
  }

  private setDefaultMonthDates() {
    const now = new Date();
    const y = now.getFullYear();
    const m = now.getMonth();
    const start = new Date(y, m - 1, 1);
    const end = new Date(y, m + 2, 0);

    const pad = (n: number) => String(n).padStart(2, '0');
    this.filterStartDate.set(`${start.getFullYear()}-${pad(start.getMonth() + 1)}-${pad(start.getDate())}`);
    this.filterEndDate.set(`${end.getFullYear()}-${pad(end.getMonth() + 1)}-${pad(end.getDate())}`);
  }

  loadAllData() {
    this.loading.set(true);
    this.errorMessage.set('');

    // Load Trainers
    this.userService.findAll().subscribe({
      next: (users) => {
        const trs = users.filter(u => Number(u.idRol) === 2);
        this.trainers.set(trs);
      },
      error: (err) => console.error('Error cargando entrenadores:', err)
    });

    // Load VIP Clients
    this.vipService.getVipClients().subscribe({
      next: (clients) => {
        this.vipClients.set(clients);
      },
      error: (err) => console.error('Error cargando clientes VIP:', err)
    });

    // Load Sessions
    this.loadSessions();
  }

  loadSessions() {
    this.loading.set(true);
    const filters: any = {
      startDate: this.filterStartDate(),
      endDate: this.filterEndDate()
    };

    if (this.filterTrainerId() !== 'ALL') {
      filters.trainerId = this.filterTrainerId();
    }
    if (this.filterStatus() !== 'ALL') {
      filters.status = this.filterStatus();
    }

    this.vipService.getSessions(filters).subscribe({
      next: (data) => {
        this.sessions.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        this.errorMessage.set('Error al cargar sesiones: ' + (err.error?.message || err.message));
        this.loading.set(false);
      }
    });
  }

  // ==========================================
  // Computed KPIs & Filtered Data
  // ==========================================
  todaySessionsCount = computed(() => {
    const today = new Date().toISOString().split('T')[0];
    return this.sessions().filter(s => s.sessionDate === today).length;
  });

  upcomingSessionsCount = computed(() => {
    const today = new Date().toISOString().split('T')[0];
    return this.sessions().filter(s => s.sessionDate >= today && s.status === 'SCHEDULED').length;
  });

  attendedSessionsCount = computed(() => {
    return this.sessions().filter(s => s.status === 'ATTENDED' || s.status === 'COMPLETED').length;
  });

  absentSessionsCount = computed(() => {
    return this.sessions().filter(s => s.status === 'ABSENT').length;
  });

  activeVipClientsCount = computed(() => {
    return this.vipClients().filter(c => c.active !== false).length;
  });

  filteredSessions = computed<VipSession[]>(() => {
    let list = this.sessions();
    const q = this.filterSearch().toLowerCase().trim();

    if (this.filterTrainerId() !== 'ALL') {
      list = list.filter(s => s.trainerId === Number(this.filterTrainerId()));
    }

    if (this.filterStatus() !== 'ALL') {
      const targetStatus = this.filterStatus();
      if (targetStatus === 'ATTENDED') {
        list = list.filter(s => s.status === 'ATTENDED' || s.status === 'COMPLETED');
      } else {
        list = list.filter(s => s.status === targetStatus);
      }
    }

    if (q) {
      list = list.filter(s => 
        s.memberName?.toLowerCase().includes(q) ||
        s.trainerName?.toLowerCase().includes(q) ||
        s.memberEmail?.toLowerCase().includes(q) ||
        s.notes?.toLowerCase().includes(q) ||
        s.membershipName?.toLowerCase().includes(q)
      );
    }

    return list;
  });

  // Timeline sessions for selected timelineDate
  timelineSessionsForDate = computed<VipSession[]>(() => {
    const d = this.timelineDate();
    let list = this.sessions().filter(s => s.sessionDate === d);

    if (this.filterTrainerId() !== 'ALL') {
      list = list.filter(s => s.trainerId === Number(this.filterTrainerId()));
    }

    return list;
  });

  getSessionsAtHour(hourStr: string): VipSession[] {
    const targetHour = hourStr.slice(0, 2);
    return this.timelineSessionsForDate().filter(s => {
      const sHour = s.startTime?.slice(0, 2);
      return sHour === targetHour;
    });
  }

  // ==========================================
  // Concurrency & Real-Time Availability Helpers
  // ==========================================
  timeToMinutes(timeStr: string): number {
    if (!timeStr) return 0;
    const parts = timeStr.split(':');
    const h = parseInt(parts[0], 10) || 0;
    const m = parseInt(parts[1], 10) || 0;
    return h * 60 + m;
  }

  isTimeOverlapping(sStartStr: string, sEndStr: string, tStartStr: string): boolean {
    if (!sStartStr || !tStartStr) return false;
    const sStart = this.timeToMinutes(sStartStr);
    const sEnd = sEndStr ? this.timeToMinutes(sEndStr) : sStart + 60;
    const tStart = this.timeToMinutes(tStartStr);
    const tEnd = tStart + 60; // strictly 1 hour VIP slot
    return sStart < tEnd && sEnd > tStart;
  }

  isTrainerBusy(trainerId: number | undefined, dateStr: string, timeStr: string, excludeSessionId?: number | null): boolean {
    if (!trainerId || !dateStr || !timeStr) return false;
    const tId = Number(trainerId);
    return this.sessions().some(s => 
      s.trainerId === tId &&
      s.sessionDate === dateStr &&
      s.status !== 'CANCELLED' &&
      (!excludeSessionId || s.sessionId !== excludeSessionId) &&
      this.isTimeOverlapping(s.startTime, s.endTime, timeStr)
    );
  }

  isClientBusy(userId: number | undefined, dateStr: string, timeStr: string, excludeSessionId?: number | null): boolean {
    if (!userId || !dateStr || !timeStr) return false;
    const uId = Number(userId);
    return this.sessions().some(s => 
      s.memberId === uId &&
      s.sessionDate === dateStr &&
      s.status !== 'CANCELLED' &&
      (!excludeSessionId || s.sessionId !== excludeSessionId) &&
      this.isTimeOverlapping(s.startTime, s.endTime, timeStr)
    );
  }

  getAvailableTrainers(dateStr: string, timeStr: string, excludeSessionId?: number | null): UserProfile[] {
    return this.trainers().filter(t => !this.isTrainerBusy(t.idUser, dateStr, timeStr, excludeSessionId));
  }

  getAvailableTrainersCount(dateStr: string, timeStr: string, excludeSessionId?: number | null): number {
    return this.getAvailableTrainers(dateStr, timeStr, excludeSessionId).length;
  }

  onDateTimeChange() {
    if (this.isEditing()) return;
    const currTrainerId = Number(this.sessionForm.trainerId);
    const isBusy = this.isTrainerBusy(currTrainerId, this.sessionForm.sessionDate, this.sessionForm.startTime);
    if (isBusy || currTrainerId === 0) {
      const available = this.getAvailableTrainers(this.sessionForm.sessionDate, this.sessionForm.startTime);
      if (available.length > 0) {
        this.sessionForm.trainerId = available[0].idUser || 0;
      }
    }
  }

  onClientSelectChange(userId: number) {
    const client = this.vipClients().find(c => c.userId === Number(userId));
    if (client && client.assignedTrainerId) {
      const isAssignedBusy = this.isTrainerBusy(client.assignedTrainerId, this.sessionForm.sessionDate, this.sessionForm.startTime, this.editingSessionId());
      if (!isAssignedBusy) {
        this.sessionForm.trainerId = client.assignedTrainerId;
        return;
      }
    }
    // If assigned trainer is busy or client has none, pick an available trainer
    const isCurrentBusy = this.isTrainerBusy(this.sessionForm.trainerId, this.sessionForm.sessionDate, this.sessionForm.startTime, this.editingSessionId());
    if (isCurrentBusy || Number(this.sessionForm.trainerId) === 0) {
      const available = this.getAvailableTrainers(this.sessionForm.sessionDate, this.sessionForm.startTime, this.editingSessionId());
      if (available.length > 0) {
        this.sessionForm.trainerId = available[0].idUser || 0;
      }
    }
  }

  // ==========================================
  // Navigation & View Mode
  // ==========================================
  setViewMode(mode: VipViewMode) {
    this.viewMode.set(mode);
    this.errorMessage.set('');
    this.successMessage.set('');
  }

  changeTimelineDate(deltaDays: number) {
    const curr = new Date(this.timelineDate() + 'T00:00:00');
    curr.setDate(curr.getDate() + deltaDays);
    const pad = (n: number) => String(n).padStart(2, '0');
    const newDate = `${curr.getFullYear()}-${pad(curr.getMonth() + 1)}-${pad(curr.getDate())}`;
    this.timelineDate.set(newDate);

    // If outside range, expand and reload
    if (newDate < this.filterStartDate() || newDate > this.filterEndDate()) {
      if (newDate < this.filterStartDate()) this.filterStartDate.set(newDate);
      if (newDate > this.filterEndDate()) this.filterEndDate.set(newDate);
      this.loadSessions();
    }
  }

  setTimelineToday() {
    this.timelineDate.set(new Date().toISOString().split('T')[0]);
  }

  // ==========================================
  // Recurring Days Selection Helpers
  // ==========================================
  toggleRepeatDay(dayKey: string) {
    const idx = this.sessionForm.repeatDays.indexOf(dayKey);
    if (idx >= 0) {
      if (this.sessionForm.repeatDays.length > 1) {
        this.sessionForm.repeatDays.splice(idx, 1);
      }
    } else {
      this.sessionForm.repeatDays.push(dayKey);
    }
  }

  isDaySelected(dayKey: string): boolean {
    return this.sessionForm.repeatDays.includes(dayKey);
  }

  setPresetDays(preset: 'MWF' | 'TTS' | 'WEEKDAYS') {
    if (preset === 'MWF') {
      this.sessionForm.repeatDays = ['MONDAY', 'WEDNESDAY', 'FRIDAY'];
    } else if (preset === 'TTS') {
      this.sessionForm.repeatDays = ['TUESDAY', 'THURSDAY', 'SATURDAY'];
    } else if (preset === 'WEEKDAYS') {
      this.sessionForm.repeatDays = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY'];
    }
  }

  getSelectedDaysSummary(): string {
    if (!this.sessionForm.isRecurring || this.sessionForm.repeatDays.length === 0) {
      return 'Sesión programada solo para la fecha seleccionada.';
    }
    const names = this.sessionForm.repeatDays.map(k => {
      const d = this.weekDays.find(w => w.key === k);
      return d ? d.name : k;
    });
    return `Se repetirá automáticamente cada semana los días: ${names.join(', ')} a las ${this.sessionForm.startTime} hasta el vencimiento del plan VIP.`;
  }

  // ==========================================
  // Status Display Helpers
  // ==========================================
  getStatusLabel(status: string): string {
    switch (status) {
      case 'ATTENDED':
      case 'COMPLETED':
        return 'Asistió';
      case 'ABSENT':
        return 'Ausente';
      case 'CANCELLED':
        return 'Cancelada';
      case 'SCHEDULED':
      default:
        return 'Agendada';
    }
  }

  getStatusBadgeClass(status: string): string {
    switch (status) {
      case 'ATTENDED':
      case 'COMPLETED':
        return 'approved';
      case 'ABSENT':
        return 'absent';
      case 'CANCELLED':
        return 'declined';
      case 'SCHEDULED':
      default:
        return 'pending';
    }
  }

  // ==========================================
  // Modal Actions: Create / Edit
  // ==========================================
  openCreateModal(defaultHour?: string) {
    this.isEditing.set(false);
    this.editingSessionId.set(null);
    this.modalError.set('');

    const defaultDate = this.viewMode() === 'TIMELINE' ? this.timelineDate() : new Date().toISOString().split('T')[0];
    const defaultTime = defaultHour || '08:00';

    // Auto-select first available client for this date/time slot
    const availableClients = this.vipClients().filter(c => !this.isClientBusy(c.userId, defaultDate, defaultTime));
    const defaultUserId = availableClients[0]?.userId || this.vipClients()[0]?.userId || 0;

    // Auto-select trainer: prefer client's assigned trainer if free; otherwise first available trainer
    const clientObj = this.vipClients().find(c => c.userId === defaultUserId);
    let defaultTrainerId = 0;
    if (clientObj?.assignedTrainerId && !this.isTrainerBusy(clientObj.assignedTrainerId, defaultDate, defaultTime)) {
      defaultTrainerId = clientObj.assignedTrainerId;
    } else {
      const availableTrainers = this.getAvailableTrainers(defaultDate, defaultTime);
      defaultTrainerId = availableTrainers[0]?.idUser || this.trainers()[0]?.idUser || 0;
    }

    const dt = new Date(defaultDate + 'T00:00:00');
    const dayIndex = dt.getDay();
    const dayKeyMap = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
    const initialDayKey = dayKeyMap[dayIndex];

    this.sessionForm = {
      userId: defaultUserId,
      trainerId: defaultTrainerId,
      sessionDate: defaultDate,
      startTime: defaultTime,
      status: 'SCHEDULED',
      notes: '',
      isRecurring: false,
      repeatDays: [initialDayKey],
      updateSeries: false
    };

    this.showCreateEditModal.set(true);
  }

  openEditModal(session: VipSession) {
    this.isEditing.set(true);
    this.editingSessionId.set(session.sessionId);
    this.modalError.set('');

    this.sessionForm = {
      userId: session.memberId,
      trainerId: session.trainerId,
      sessionDate: session.sessionDate,
      startTime: session.startTime?.slice(0, 5) || '08:00',
      status: session.status,
      notes: session.notes || '',
      isRecurring: !!session.isRecurring,
      repeatDays: [],
      updateSeries: false
    };

    this.showCreateEditModal.set(true);
  }

  closeCreateEditModal() {
    this.showCreateEditModal.set(false);
    this.modalError.set('');
  }

  saveSession() {
    this.modalSubmitting.set(true);
    this.modalError.set('');

    const targetTrainerId = Number(this.sessionForm.trainerId);
    const targetUserId = Number(this.sessionForm.userId);
    if (!targetUserId || !targetTrainerId || !this.sessionForm.sessionDate || !this.sessionForm.startTime) {
      this.modalError.set('Completa socio, entrenador, fecha y hora de inicio.');
      this.modalSubmitting.set(false);
      return;
    }

    const todayLocal = new Date();
    const todayStr = `${todayLocal.getFullYear()}-${String(todayLocal.getMonth() + 1).padStart(2, '0')}-${String(todayLocal.getDate()).padStart(2, '0')}`;
    if (!this.isEditing() && this.sessionForm.sessionDate < todayStr) {
      this.modalError.set('No puedes agendar una sesión VIP en una fecha pasada.');
      this.modalSubmitting.set(false);
      return;
    }

    // Validate that trainer is not duplicated at this exact hour
    if (this.isTrainerBusy(targetTrainerId, this.sessionForm.sessionDate, this.sessionForm.startTime, this.editingSessionId())) {
      const trainerObj = this.trainers().find(t => t.idUser === targetTrainerId);
      const name = trainerObj ? `${trainerObj.nameUser} ${trainerObj.lastName}` : 'El entrenador seleccionado';
      this.modalError.set(`${name} ya tiene una sesión agendada a las ${this.sessionForm.startTime} el ${this.sessionForm.sessionDate}. Por favor selecciona otro de los entrenadores disponibles.`);
      this.modalSubmitting.set(false);
      return;
    }

    // Validate that client is not scheduled twice at this exact hour
    if (this.isClientBusy(targetUserId, this.sessionForm.sessionDate, this.sessionForm.startTime, this.editingSessionId())) {
      const clientObj = this.vipClients().find(c => c.userId === targetUserId);
      const name = clientObj ? clientObj.clientName : 'El socio seleccionado';
      this.modalError.set(`${name} ya tiene una sesión agendada a las ${this.sessionForm.startTime} el ${this.sessionForm.sessionDate}.`);
      this.modalSubmitting.set(false);
      return;
    }

    if (this.isEditing() && this.editingSessionId()) {
      const payload: UpdateVipSessionPayload = {
        userId: targetUserId,
        trainerId: targetTrainerId,
        sessionDate: this.sessionForm.sessionDate,
        startTime: this.sessionForm.startTime,
        status: this.sessionForm.status,
        notes: this.sessionForm.notes,
        updateSeries: this.sessionForm.updateSeries
      };

      this.vipService.updateSession(this.editingSessionId()!, payload).subscribe({
        next: (updated) => {
          this.modalSubmitting.set(false);
          this.closeCreateEditModal();
          this.setSuccessToast('Sesión VIP actualizada correctamente.');
          this.loadSessions();
        },
        error: (err) => {
          this.modalSubmitting.set(false);
          this.modalError.set(extractApiError(err, 'Error al actualizar sesión.'));
        }
      });
    } else {
      const payload: CreateVipSessionPayload = {
        userId: targetUserId,
        trainerId: targetTrainerId,
        sessionDate: this.sessionForm.sessionDate,
        startTime: this.sessionForm.startTime,
        notes: this.sessionForm.notes,
        isRecurring: this.sessionForm.isRecurring,
        repeatDays: this.sessionForm.isRecurring ? this.sessionForm.repeatDays : undefined
      };

      this.vipService.createSession(payload).subscribe({
        next: (created) => {
          this.modalSubmitting.set(false);
          this.closeCreateEditModal();
          const successMsg = this.sessionForm.isRecurring
            ? 'Serie de sesiones VIP recurrentes programada con éxito.'
            : 'Nueva sesión de 1 hora agendada con éxito.';
          this.setSuccessToast(successMsg);
          this.loadSessions();
        },
        error: (err) => {
          this.modalSubmitting.set(false);
          this.modalError.set(extractApiError(err, 'Error al agendar sesión.'));
        }
      });
    }
  }

  // Quick Action: Mark session as ATTENDED ("Asistió")
  markAsAttended(session: VipSession) {
    if (session.status === 'ATTENDED' || session.status === 'COMPLETED') return;

    this.vipService.updateSession(session.sessionId, { status: 'ATTENDED' }).subscribe({
      next: () => {
        this.setSuccessToast(`Asistencia confirmada: ${session.memberName} asistió a la sesión.`);
        this.loadSessions();
      },
      error: (err) => {
        this.errorMessage.set('Error al registrar asistencia: ' + (err.error?.error || err.message));
      }
    });
  }

  // Quick Action: Mark session as ABSENT ("Ausente")
  markAsAbsent(session: VipSession) {
    if (session.status === 'ABSENT') return;

    this.vipService.updateSession(session.sessionId, { status: 'ABSENT' }).subscribe({
      next: () => {
        this.setSuccessToast(`Sesión registrada como Ausente (${session.memberName}).`);
        this.loadSessions();
      },
      error: (err) => {
        this.errorMessage.set('Error al registrar ausencia: ' + (err.error?.error || err.message));
      }
    });
  }

  // Quick Action: Mark session as CANCELLED
  markAsCancelled(session: VipSession) {
    if (session.status === 'CANCELLED') return;

    this.vipService.updateSession(session.sessionId, { status: 'CANCELLED' }).subscribe({
      next: () => {
        this.setSuccessToast(`Sesión #${session.sessionId} cancelada.`);
        this.loadSessions();
      },
      error: (err) => {
        this.errorMessage.set('Error al cancelar sesión: ' + (err.error?.error || err.message));
      }
    });
  }

  // Delete Action
  confirmDelete(session: VipSession) {
    this.sessionToDelete.set(session);
    this.deleteSeriesOption.set('SINGLE');
    this.showDeleteModal.set(true);
  }

  closeDeleteModal() {
    this.showDeleteModal.set(false);
    this.sessionToDelete.set(null);
  }

  deleteSessionConfirmed() {
    const s = this.sessionToDelete();
    if (!s) return;

    const deleteSeries = this.deleteSeriesOption() === 'SERIES';
    this.modalSubmitting.set(true);

    this.vipService.deleteSession(s.sessionId, deleteSeries).subscribe({
      next: () => {
        this.modalSubmitting.set(false);
        this.closeDeleteModal();
        const msg = deleteSeries
          ? `Sesión #${s.sessionId} y las sesiones futuras de la serie eliminadas.`
          : `Sesión #${s.sessionId} eliminada permanentemente.`;
        this.setSuccessToast(msg);
        this.loadSessions();
      },
      error: (err) => {
        this.modalSubmitting.set(false);
        this.errorMessage.set('Error al eliminar sesión: ' + (err.error?.message || err.message));
        this.closeDeleteModal();
      }
    });
  }

  // ==========================================
  // Modal Actions: Assign Dedicated Trainer
  // ==========================================
  openAssignModal(client?: VipClientDetail) {
    this.modalError.set('');
    this.assignForm = {
      userId: client ? client.userId : (this.vipClients()[0]?.userId || 0),
      trainerId: client && client.assignedTrainerId ? client.assignedTrainerId : (this.trainers()[0]?.idUser || 0)
    };
    this.showAssignModal.set(true);
  }

  closeAssignModal() {
    this.showAssignModal.set(false);
    this.modalError.set('');
  }

  saveAssignment() {
    this.modalSubmitting.set(true);
    this.modalError.set('');

    const payload: AssignTrainerPayload = {
      userId: Number(this.assignForm.userId),
      trainerId: Number(this.assignForm.trainerId)
    };

    this.vipService.assignTrainer(payload).subscribe({
      next: (res) => {
        this.modalSubmitting.set(false);
        this.closeAssignModal();
        this.setSuccessToast(res.message || 'Entrenador asignado con éxito.');
        this.loadAllData();
      },
      error: (err) => {
        this.modalSubmitting.set(false);
        this.modalError.set(err.error?.error || err.message || 'Error al asignar entrenador.');
      }
    });
  }

  private setSuccessToast(msg: string) {
    this.successMessage.set(msg);
    setTimeout(() => {
      this.successMessage.set('');
    }, 4500);
  }
}
