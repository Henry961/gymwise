import { Component, inject, signal, computed, OnInit, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, FormsModule, Validators, AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';
import { ClassService } from '../../core/services/class.service';
import { AuthService } from '../../core/services/auth.service';
import { GymClass, ClassSchedule, ClassEnrollment, UserProfileSimple } from '../../core/models/gym-class.model';
import { extractApiError } from '../../core/utils/validation.utils';

export interface CalendarDay {
  date: Date;
  dateStr: string;
  dayName: string;
  dayShortName: string;
  dayNumber: number;
  monthName: string;
  isToday: boolean;
  isPastOrToday: boolean;
  schedules: ClassSchedule[];
}

@Component({
  selector: 'app-classes',
  imports: [CommonModule, ReactiveFormsModule, FormsModule],
  templateUrl: './classes.html',
  styleUrl: './classes.scss'
})
export class Classes implements OnInit {
  private classService = inject(ClassService);
  private authService = inject(AuthService);
  private fb = inject(FormBuilder);

  loading = signal<boolean>(true);
  isAdmin = signal<boolean>(false);
  isTrainer = signal<boolean>(false);
  isClient = signal<boolean>(false);
  enrollmentSubmitting = signal<boolean>(false);
  enrollmentSuccessMessage = signal<string>('');

  // Core Data
  schedules = signal<ClassSchedule[]>([]);
  catalog = signal<GymClass[]>([]);
  instructors = signal<UserProfileSimple[]>([]);
  clients = signal<UserProfileSimple[]>([]);

  // View Mode & Filters
  viewMode = signal<'calendar' | 'cards'>('calendar');
  searchQuery = signal<string>('');
  selectedClassFilter = signal<string>('ALL');
  currentWeekOffset = signal<number>(0);

  // Modals
  showScheduleModal = signal<boolean>(false);
  isEditingSchedule = signal<boolean>(false);
  currentScheduleId = signal<number | null>(null);
  scheduleErrorMessage = signal<string>('');

  showEnrollmentModal = signal<boolean>(false);
  selectedSchedule = signal<ClassSchedule | null>(null);
  enrollments = signal<ClassEnrollment[]>([]);
  enrollmentsLoading = signal<boolean>(false);
  enrollmentErrorMessage = signal<string>('');
  selectedUserIdToEnroll = signal<number | null>(null);
  memberSearchText = signal<string>('');
  isMemberDropdownOpen = signal<boolean>(false);

  showCatalogModal = signal<boolean>(false);
  editingCatalogId = signal<number | null>(null);
  catalogErrorMessage = signal<string>('');
  selectedCatalogFile: File | null = null;
  selectedCatalogFileName = signal<string>('');
  isUploadingCatalog = signal<boolean>(false);

  scheduleForm: FormGroup = this.fb.group({
    classId: [null, [Validators.required]],
    instructorId: [null, [Validators.required]],
    startTime: ['', [Validators.required]],
    endTime: ['', [Validators.required]],
    room: ['Zona Principal', [Validators.required]],
    maxCapacity: [20, [Validators.required, Validators.min(1), Validators.max(100)]]
  }, { validators: [this.scheduleValidation()] });

  catalogForm: FormGroup = this.fb.group({
    className: ['', [Validators.required]],
    description: ['', [Validators.required]],
    urlImg: ['']
  });

  scheduleValidation(): ValidatorFn {
    return (control: AbstractControl): ValidationErrors | null => {
      const start = control.get('startTime')?.value;
      const end = control.get('endTime')?.value;
      const instructorId = Number(control.get('instructorId')?.value);
      const room = String(control.get('room')?.value || '').trim().toLowerCase();
      const errors: ValidationErrors = {};

      if (start) {
        const startDate = new Date(start);
        const tomorrow = new Date();
        tomorrow.setDate(tomorrow.getDate() + 1);
        tomorrow.setHours(0, 0, 0, 0);

        if (startDate < tomorrow) {
          errors['pastDate'] = true;
        }
      }

      if (start && end) {
        const startDate = new Date(start);
        const endDate = new Date(end);
        if (endDate <= startDate) {
          errors['endBeforeStart'] = true;
        } else {
          const editingId = this.currentScheduleId();
          const startMs = startDate.getTime();
          const endMs = endDate.getTime();
          for (const s of this.schedules()) {
            if (editingId && s.id === editingId) continue;
            if (!s.startTime || !s.endTime) continue;
            const sStartMs = new Date(s.startTime).getTime();
            const sEndMs = new Date(s.endTime).getTime();
            if (!(sStartMs < endMs && sEndMs > startMs)) continue;

            const range = `${this.formatTime(s.startTime)} - ${this.formatTime(s.endTime)}`;
            if (instructorId && Number(s.instructorId) === instructorId) {
              errors['instructorConflict'] = `${s.className} (${range} en ${s.room})`;
            }
            if (room && (s.room || '').trim().toLowerCase() === room) {
              errors['roomConflict'] = `${s.className} (${range} con ${s.instructorName})`;
            }
          }
        }
      }

      return Object.keys(errors).length > 0 ? errors : null;
    };
  }

  // Calendar Days computation
  weekDays = computed<CalendarDay[]>(() => {
    const offset = this.currentWeekOffset();
    const today = new Date();
    // Anchor to Monday of the week
    const currentDayOfWeek = today.getDay(); // 0 is Sun, 1 is Mon...
    const diffToMonday = currentDayOfWeek === 0 ? -6 : 1 - currentDayOfWeek;
    const monday = new Date(today);
    monday.setDate(today.getDate() + diffToMonday + (offset * 7));
    monday.setHours(0, 0, 0, 0);

    const dayNames = ['Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado', 'Domingo'];
    const dayShortNames = ['LUN', 'MAR', 'MIÉ', 'JUE', 'VIE', 'SÁB', 'DOM'];
    const monthNames = ['Ene', 'Feb', 'Mar', 'Abr', 'May', 'Jun', 'Jul', 'Ago', 'Sep', 'Oct', 'Nov', 'Dic'];
    const result: CalendarDay[] = [];
    const allSchedules = this.schedules();

    for (let i = 0; i < 7; i++) {
      const d = new Date(monday);
      d.setDate(monday.getDate() + i);

      const year = d.getFullYear();
      const month = String(d.getMonth() + 1).padStart(2, '0');
      const day = String(d.getDate()).padStart(2, '0');
      const dateStr = `${year}-${month}-${day}`;

      const isToday = d.toDateString() === today.toDateString();

      const tomorrowMidnight = new Date(today);
      tomorrowMidnight.setDate(today.getDate() + 1);
      tomorrowMidnight.setHours(0, 0, 0, 0);

      const dMidnight = new Date(d);
      dMidnight.setHours(0, 0, 0, 0);
      const isPastOrToday = dMidnight < tomorrowMidnight;

      // Find schedules for this date
      const daySchedules = allSchedules.filter(s => {
        if (!s.startTime) return false;
        return s.startTime.startsWith(dateStr);
      }).sort((a, b) => a.startTime.localeCompare(b.startTime));

      result.push({
        date: d,
        dateStr,
        dayName: dayNames[i],
        dayShortName: dayShortNames[i],
        dayNumber: d.getDate(),
        monthName: monthNames[d.getMonth()],
        isToday,
        isPastOrToday,
        schedules: daySchedules
      });
    }

    return result;
  });

  weekRangeLabel = computed<string>(() => {
    const days = this.weekDays();
    if (days.length === 0) return '';
    const start = days[0];
    const end = days[6];
    return `${start.dayNumber} ${start.monthName} - ${end.dayNumber} ${end.monthName}, ${start.date.getFullYear()}`;
  });

  // Filtered schedules for Cards view
  filteredSchedules = computed<ClassSchedule[]>(() => {
    let list = this.schedules();
    const classFilter = this.selectedClassFilter();
    const query = this.searchQuery().trim().toLowerCase();

    if (classFilter !== 'ALL') {
      list = list.filter(s => (s.className || '').toLowerCase() === classFilter.toLowerCase());
    }

    if (query) {
      list = list.filter(s =>
        (s.className || '').toLowerCase().includes(query) ||
        (s.instructorName || '').toLowerCase().includes(query) ||
        (s.room || '').toLowerCase().includes(query)
      );
    }

    return list;
  });

  minScheduleDateTime = computed<string>(() => {
    const tomorrow = new Date();
    tomorrow.setDate(tomorrow.getDate() + 1);
    const y = tomorrow.getFullYear();
    const m = String(tomorrow.getMonth() + 1).padStart(2, '0');
    const d = String(tomorrow.getDate()).padStart(2, '0');
    return `${y}-${m}-${d}T00:00`;
  });

  // Counts for filter chips
  classCounts = computed<Record<string, number>>(() => {
    const list = this.schedules();
    const counts: Record<string, number> = {
      total: list.length
    };
    for (const c of this.catalog()) {
      counts[c.className] = list.filter(s => (s.className || '').toLowerCase() === c.className.toLowerCase()).length;
    }
    return counts;
  });

  selectedMember = computed<UserProfileSimple | null>(() => {
    const id = this.selectedUserIdToEnroll();
    if (!id) return null;
    return this.clients().find(c => c.idUser === id) || null;
  });

  filteredClients = computed<UserProfileSimple[]>(() => {
    const list = this.clients();
    const query = this.memberSearchText().trim().toLowerCase();
    if (!query) return list;
    return list.filter(c => {
      const full = `${c.nameUser || ''} ${c.lastName || ''}`.toLowerCase();
      const email = (c.email || '').toLowerCase();
      return full.includes(query) || email.includes(query);
    });
  });

  currentUserEmail = computed(() => (this.authService.getUserEmail() || '').trim().toLowerCase());

  currentUserId = computed<number | null>(() => {
    const fromAuth = this.authService.getUserId();
    if (fromAuth) return fromAuth;
    const email = this.currentUserEmail();
    if (!email) return null;
    const client = this.clients().find(c => (c.email || '').trim().toLowerCase() === email);
    if (client) return client.idUser;
    const instructor = this.instructors().find(i => (i.email || '').trim().toLowerCase() === email);
    if (instructor) return instructor.idUser;
    return null;
  });

  isCurrentUserEnrolled = computed<boolean>(() => {
    const email = this.currentUserEmail();
    const id = this.currentUserId();
    return this.enrollments().some(e => 
      (id != null && e.userId === id) || 
      (email !== '' && (e.userEmail || '').trim().toLowerCase() === email)
    );
  });

  currentUserEnrollment = computed<ClassEnrollment | undefined>(() => {
    const email = this.currentUserEmail();
    const id = this.currentUserId();
    return this.enrollments().find(e => 
      (id != null && e.userId === id) || 
      (email !== '' && (e.userEmail || '').trim().toLowerCase() === email)
    );
  });

  isScheduleFull = computed<boolean>(() => {
    const schedule = this.selectedSchedule();
    if (!schedule) return false;
    return this.enrollments().length >= (schedule.maxCapacity || 20);
  });

  ngOnInit(): void {
    const role = this.authService.getUserRole();
    this.isAdmin.set(role === 1);
    this.isTrainer.set(role === 2);
    this.isClient.set(role === 3);
    this.loadAllData();
  }

  loadAllData() {
    this.loading.set(true);
    this.classService.getCatalog().subscribe({
      next: (cat) => this.catalog.set(cat || []),
      error: (e) => console.error('Error loading catalog', e)
    });

    this.classService.getSchedules().subscribe({
      next: (sch) => {
        this.schedules.set(sch || []);
        this.loading.set(false);
      },
      error: (e) => {
        console.error('Error loading schedules', e);
        this.loading.set(false);
      }
    });

    this.classService.getInstructors().subscribe({
      next: (inst) => this.instructors.set(inst || []),
      error: (e) => console.error('Error loading instructors', e)
    });

    this.classService.getClients().subscribe({
      next: (cl) => this.clients.set(cl || []),
      error: (e) => console.error('Error loading clients', e)
    });
  }

  // ==========================================
  // Calendar Navigation
  // ==========================================
  prevWeek() {
    this.currentWeekOffset.update(v => v - 1);
  }

  nextWeek() {
    this.currentWeekOffset.update(v => v + 1);
  }

  resetToCurrentWeek() {
    this.currentWeekOffset.set(0);
  }

  // ==========================================
  // Visual Helpers
  // ==========================================
  getClassTheme(className?: string): string {
    if (!className) return 'theme-default';
    const norm = className.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "");
    if (norm.includes('crossfit')) return 'theme-crossfit';
    if (norm.includes('yoga')) return 'theme-yoga';
    if (norm.includes('spinning')) return 'theme-spinning';
    if (norm.includes('pilates')) return 'theme-pilates';
    if (norm.includes('zumba') || norm.includes('dance')) return 'theme-zumba';
    if (norm.includes('box')) return 'theme-box';
    return 'theme-default';
  }

  getCapacityInfo(enrolled: number = 0, max: number = 20) {
    const percent = Math.min(100, Math.round((enrolled / (max || 1)) * 100));
    let status: 'available' | 'warning' | 'full' = 'available';
    let label = `${enrolled}/${max} cupos`;

    if (enrolled >= max) {
      status = 'full';
      label = 'Agotado';
    } else if (percent >= 75) {
      status = 'warning';
      label = `Últimos ${max - enrolled} cupos`;
    }

    return { percent, status, label };
  }

  formatTime(iso?: string): string {
    if (!iso) return '';
    try {
      const parts = iso.split('T');
      if (parts.length > 1) {
        return parts[1].substring(0, 5);
      }
      return iso;
    } catch {
      return iso;
    }
  }

  formatDate(iso?: string): string {
    if (!iso) return '';
    try {
      const parts = iso.split('T');
      return parts[0];
    } catch {
      return iso;
    }
  }

  formatScheduleDayName(iso?: string): string {
    if (!iso) return '';
    try {
      const datePart = iso.split('T')[0];
      const [year, month, day] = datePart.split('-').map(Number);
      const d = new Date(year, month - 1, day);
      const dayNames = ['Domingo', 'Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado'];
      const monthNames = ['Ene', 'Feb', 'Mar', 'Abr', 'May', 'Jun', 'Jul', 'Ago', 'Sep', 'Oct', 'Nov', 'Dic'];
      return `${dayNames[d.getDay()]}, ${day} ${monthNames[d.getMonth()]}`;
    } catch {
      return '';
    }
  }

  isSchedulePast(schedule?: ClassSchedule | null): boolean {
    if (!schedule) return false;
    const target = schedule.endTime || schedule.startTime;
    if (!target) return false;
    try {
      const parts = target.includes('T') ? target.split('T') : target.split(' ');
      const [year, month, day] = parts[0].split('-').map(Number);
      const timePart = parts[1] || '00:00:00';
      const [hours, minutes, seconds] = timePart.split(':').map(Number);
      const targetDate = new Date(year, month - 1, day, hours || 0, minutes || 0, seconds || 0);
      return targetDate.getTime() <= Date.now();
    } catch {
      return false;
    }
  }

  // ==========================================
  // Schedule Modal Actions
  // ==========================================
  openScheduleModal(schedule?: ClassSchedule, defaultDate?: string) {
    if (!this.isAdmin()) return;
    this.scheduleErrorMessage.set('');
    if (schedule) {
      this.isEditingSchedule.set(true);
      this.currentScheduleId.set(schedule.id || null);
      this.scheduleForm.patchValue({
        classId: schedule.classId,
        instructorId: schedule.instructorId,
        startTime: schedule.startTime ? schedule.startTime.substring(0, 16) : '',
        endTime: schedule.endTime ? schedule.endTime.substring(0, 16) : '',
        room: schedule.room || 'Zona Principal',
        maxCapacity: schedule.maxCapacity || 20
      });
    } else {
      this.isEditingSchedule.set(false);
      this.currentScheduleId.set(null);

      const tomorrow = new Date();
      tomorrow.setDate(tomorrow.getDate() + 1);
      const y = tomorrow.getFullYear();
      const m = String(tomorrow.getMonth() + 1).padStart(2, '0');
      const d = String(tomorrow.getDate()).padStart(2, '0');
      const tomorrowStr = `${y}-${m}-${d}`;

      let targetDate = tomorrowStr;
      if (defaultDate && defaultDate >= tomorrowStr) {
        targetDate = defaultDate;
      }

      const defaultStart = `${targetDate}T08:00`;
      const defaultEnd = `${targetDate}T09:00`;
      this.scheduleForm.reset({
        classId: this.catalog().length > 0 ? this.catalog()[0].id : null,
        instructorId: this.instructors().length > 0 ? this.instructors()[0].idUser : null,
        startTime: defaultStart,
        endTime: defaultEnd,
        room: 'Zona Principal',
        maxCapacity: 20
      });
    }
    this.showScheduleModal.set(true);
  }

  closeScheduleModal() {
    this.showScheduleModal.set(false);
    this.scheduleForm.reset();
  }

  saveSchedule() {
    if (!this.isAdmin()) return;
    if (this.scheduleForm.invalid) {
      this.scheduleForm.markAllAsTouched();
      return;
    }

    const val = this.scheduleForm.value;
    const data: ClassSchedule = {
      classId: Number(val.classId),
      instructorId: Number(val.instructorId),
      startTime: val.startTime,
      endTime: val.endTime,
      room: val.room,
      maxCapacity: Number(val.maxCapacity)
    };

    if (this.isEditingSchedule()) {
      data.id = this.currentScheduleId()!;
      this.classService.updateSchedule(data.id, data).subscribe({
        next: () => {
          this.classService.getSchedules().subscribe(s => this.schedules.set(s || []));
          this.closeScheduleModal();
        },
        error: (err) => {
          this.scheduleErrorMessage.set(extractApiError(err, 'Error al actualizar la sesión'));
        }
      });
    } else {
      this.classService.createSchedule(data).subscribe({
        next: () => {
          this.classService.getSchedules().subscribe(s => this.schedules.set(s || []));
          this.closeScheduleModal();
        },
        error: (err) => {
          this.scheduleErrorMessage.set(extractApiError(err, 'Error al programar la sesión'));
        }
      });
    }
  }

  deleteSchedule(id?: number) {
    if (!this.isAdmin() || !id) return;
    if (confirm('¿Estás seguro de cancelar y eliminar esta sesión programada?')) {
      this.classService.deleteSchedule(id).subscribe({
        next: () => {
          this.schedules.update(list => list.filter(s => s.id !== id));
          if (this.selectedSchedule()?.id === id) {
            this.closeEnrollmentModal();
          }
        },
        error: (err) => alert('No se pudo eliminar la sesión: ' + (err.error?.message || err.message))
      });
    }
  }

  // ==========================================
  // Enrollment & Attendance Modal Actions
  // ==========================================
  openEnrollmentModal(schedule: ClassSchedule) {
    this.selectedSchedule.set(schedule);
    this.enrollmentErrorMessage.set('');
    this.enrollmentSuccessMessage.set('');
    this.selectedUserIdToEnroll.set(null);
    this.memberSearchText.set('');
    this.isMemberDropdownOpen.set(false);
    this.showEnrollmentModal.set(true);
    this.loadEnrollments(schedule.id!);
  }

  closeEnrollmentModal() {
    this.showEnrollmentModal.set(false);
    this.selectedSchedule.set(null);
    this.enrollments.set([]);
    this.selectedUserIdToEnroll.set(null);
    this.memberSearchText.set('');
    this.isMemberDropdownOpen.set(false);
    this.enrollmentErrorMessage.set('');
    this.enrollmentSuccessMessage.set('');
  }

  toggleMemberDropdown() {
    this.isMemberDropdownOpen.update(v => !v);
  }

  closeMemberDropdown() {
    this.isMemberDropdownOpen.set(false);
  }

  selectMemberToEnroll(client: UserProfileSimple) {
    this.selectedUserIdToEnroll.set(client.idUser);
    this.isMemberDropdownOpen.set(false);
    this.memberSearchText.set('');
  }

  clearSelectedMember() {
    this.selectedUserIdToEnroll.set(null);
    this.memberSearchText.set('');
  }

  isClientAlreadyEnrolled(userId: number): boolean {
    return this.enrollments().some(e => e.userId === userId);
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent) {
    const target = event.target as HTMLElement;
    if (!target.closest('.custom-searchable-select')) {
      this.isMemberDropdownOpen.set(false);
    }
  }

  loadEnrollments(scheduleId: number) {
    this.enrollmentsLoading.set(true);
    this.classService.getEnrollments(scheduleId).subscribe({
      next: (list) => {
        this.enrollments.set(list || []);
        this.enrollmentsLoading.set(false);
      },
      error: (e) => {
        console.error('Error loading enrollments', e);
        this.enrollmentsLoading.set(false);
      }
    });
  }

  enrollMember() {
    const schedule = this.selectedSchedule();
    if (this.isSchedulePast(schedule)) {
      this.enrollmentErrorMessage.set('No se puede inscribir socios a una clase que ya ha finalizado.');
      return;
    }

    const userId = this.selectedUserIdToEnroll();
    if (!userId || !schedule || !schedule.id) return;

    this.enrollmentErrorMessage.set('');
    this.classService.enrollUser(schedule.id, userId).subscribe({
      next: () => {
        this.loadEnrollments(schedule.id!);
        // Update enrolled count in local schedules
        this.schedules.update(list => list.map(s => s.id === schedule.id ? { ...s, enrolledCount: (s.enrolledCount || 0) + 1 } : s));
        this.selectedUserIdToEnroll.set(null);
        this.memberSearchText.set('');
        this.isMemberDropdownOpen.set(false);
      },
      error: (err) => {
        this.enrollmentErrorMessage.set(extractApiError(err, 'Error al inscribir al socio.'));
      }
    });
  }

  unenrollMember(enrollmentId: number) {
    const schedule = this.selectedSchedule();
    if (this.isSchedulePast(schedule)) {
      alert('No se puede desinscribir socios de una clase que ya ha finalizado.');
      return;
    }

    if (!confirm('¿Deseas desinscribir a este socio de la clase?')) return;

    this.classService.unenroll(enrollmentId).subscribe({
      next: () => {
        this.enrollments.update(list => list.filter(e => e.id !== enrollmentId));
        if (schedule && schedule.id) {
          this.schedules.update(list => list.map(s => s.id === schedule.id ? { ...s, enrolledCount: Math.max(0, (s.enrolledCount || 1) - 1) } : s));
        }
      },
      error: (err) => alert('No se pudo desinscribir: ' + (err.error?.message || err.message))
    });
  }

  // ==========================================
  // Client Self-Enrollment Actions
  // ==========================================
  enrollSelf() {
    const schedule = this.selectedSchedule();
    if (!schedule || !schedule.id) return;

    if (this.isSchedulePast(schedule)) {
      this.enrollmentErrorMessage.set('No puedes inscribirte a una clase que ya ha finalizado.');
      return;
    }

    if (this.isScheduleFull()) {
      this.enrollmentErrorMessage.set('Esta clase ha alcanzado su aforo máximo.');
      return;
    }

    this.enrollmentSubmitting.set(true);
    this.enrollmentErrorMessage.set('');
    this.enrollmentSuccessMessage.set('');

    const userId = this.currentUserId() || undefined;

    this.classService.enrollUser(schedule.id, userId).subscribe({
      next: () => {
        this.enrollmentSubmitting.set(false);
        this.enrollmentSuccessMessage.set('¡Te has inscrito exitosamente a esta clase!');
        this.loadEnrollments(schedule.id!);
        this.schedules.update(list => list.map(s => s.id === schedule.id ? { ...s, enrolledCount: (s.enrolledCount || 0) + 1 } : s));
      },
      error: (err) => {
        this.enrollmentSubmitting.set(false);
        this.enrollmentErrorMessage.set(extractApiError(err, 'No se pudo completar tu inscripción.'));
      }
    });
  }

  unenrollSelf() {
    const schedule = this.selectedSchedule();
    if (!schedule || !schedule.id) return;

    if (this.isSchedulePast(schedule)) {
      this.enrollmentErrorMessage.set('No puedes cancelar la reserva de una clase pasada.');
      return;
    }

    const enrollment = this.currentUserEnrollment();
    if (!enrollment || !enrollment.id) {
      this.enrollmentErrorMessage.set('No se encontró tu inscripción activa.');
      return;
    }

    const confirmCancel = confirm('¿Deseas cancelar tu reserva para esta clase? Tu cupo quedará libre para otro socio.');
    if (!confirmCancel) return;

    this.enrollmentSubmitting.set(true);
    this.enrollmentErrorMessage.set('');
    this.enrollmentSuccessMessage.set('');

    this.classService.unenroll(enrollment.id).subscribe({
      next: () => {
        this.enrollmentSubmitting.set(false);
        this.enrollmentSuccessMessage.set('Tu reserva ha sido cancelada exitosamente.');
        this.enrollments.update(list => list.filter(e => e.id !== enrollment.id));
        this.schedules.update(list => list.map(s => s.id === schedule.id ? { ...s, enrolledCount: Math.max(0, (s.enrolledCount || 1) - 1) } : s));
      },
      error: (err) => {
        this.enrollmentSubmitting.set(false);
        this.enrollmentErrorMessage.set(err.error?.message || 'Error al cancelar la reserva.');
      }
    });
  }

  toggleAttendance(enrollment: ClassEnrollment) {
    if (this.isClient() || !enrollment.id) return;
    this.classService.toggleAttendance(enrollment.id).subscribe({
      next: (updated) => {
        this.enrollments.update(list => list.map(e => e.id === enrollment.id ? { ...e, attended: updated.attended } : e));
      },
      error: (err) => console.error('Error toggling attendance', err)
    });
  }

  // ==========================================
  // Catalog Modal Actions
  // ==========================================
  openCatalogModal() {
    if (!this.isAdmin()) return;
    this.catalogErrorMessage.set('');
    this.editingCatalogId.set(null);
    this.catalogForm.reset();
    this.showCatalogModal.set(true);
  }

  closeCatalogModal() {
    this.showCatalogModal.set(false);
    this.catalogForm.reset();
    this.selectedCatalogFile = null;
    this.selectedCatalogFileName.set('');
    this.editingCatalogId.set(null);
  }

  onCatalogFileSelected(event: any) {
    const file: File = event.target.files[0];
    if (file) {
      this.selectedCatalogFile = file;
      this.selectedCatalogFileName.set(file.name);
    }
  }

  clearCatalogFile(event?: Event) {
    if (event) {
      event.preventDefault();
      event.stopPropagation();
    }
    this.selectedCatalogFile = null;
    this.selectedCatalogFileName.set('');
    const fileInput = document.getElementById('catalogImageFile') as HTMLInputElement;
    if (fileInput) {
      fileInput.value = '';
    }
  }

  editCatalogItem(item: GymClass) {
    this.editingCatalogId.set(item.id || null);
    this.catalogForm.patchValue({
      className: item.className,
      description: item.description,
      urlImg: item.urlImg || ''
    });
    this.selectedCatalogFile = null;
    this.selectedCatalogFileName.set('');
  }

  saveCatalogItem() {
    if (!this.isAdmin()) return;
    if (this.catalogForm.invalid) {
      this.catalogForm.markAllAsTouched();
      return;
    }

    const val = this.catalogForm.value;
    const item: GymClass = {
      className: String(val.className || '').trim(),
      description: String(val.description || '').trim(),
      urlImg: val.urlImg?.trim() || undefined
    };
    if (!item.className || !item.description) {
      this.catalogErrorMessage.set('El nombre y la descripción de la disciplina son obligatorios.');
      return;
    }
    if (this.editingCatalogId()) {
      item.id = this.editingCatalogId()!;
    }

    this.catalogErrorMessage.set('');
    this.isUploadingCatalog.set(true);
    this.classService.saveCatalog(item, this.selectedCatalogFile || undefined).subscribe({
      next: () => {
        this.isUploadingCatalog.set(false);
        this.classService.getCatalog().subscribe(c => this.catalog.set(c || []));
        this.editingCatalogId.set(null);
        this.catalogForm.reset();
        this.selectedCatalogFile = null;
        this.selectedCatalogFileName.set('');
      },
      error: (err) => {
        this.isUploadingCatalog.set(false);
        this.catalogErrorMessage.set(extractApiError(err, 'Error al guardar la disciplina'));
      }
    });
  }

  deleteCatalogItem(id?: number) {
    if (!this.isAdmin() || !id) return;
    if (confirm('¿Eliminar esta disciplina del catálogo?')) {
      this.classService.deleteCatalog(id).subscribe({
        next: () => {
          this.catalog.update(list => list.filter(c => c.id !== id));
        },
        error: (err) => alert('No se pudo eliminar la disciplina: ' + (err.error?.message || err.message))
      });
    }
  }
}
