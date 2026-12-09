import { Component, inject, signal, computed, OnInit, ViewChild, ElementRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, FormsModule, Validators } from '@angular/forms';
import { MachineService } from '../../core/services/machine.service';
import { ExerciseMachine } from '../../core/models/machine.model';
import { AuthService } from '../../core/services/auth.service';
import { MachineMaintenance } from '../../core/models/maintenance.model';
import { MaintenanceService } from '../../core/services/maintenance.service';

@Component({
  selector: 'app-machines',
  imports: [CommonModule, ReactiveFormsModule, FormsModule],
  templateUrl: './machines.html',
  styleUrl: './machines.scss'
})
export class Machines implements OnInit {
  private machineService = inject(MachineService);
  private maintenanceService = inject(MaintenanceService);
  private authService = inject(AuthService);
  private fb = inject(FormBuilder);
  
  machines = signal<ExerciseMachine[]>([]);
  loading = signal<boolean>(true);
  isAdmin = signal<boolean>(false);
  isTrainer = signal<boolean>(false);
  isClient = signal<boolean>(false);

  // Search & Filter state
  searchQuery = signal<string>('');
  selectedMuscle = signal<string>('ALL');

  muscleGroups: string[] = [
    'Pecho',
    'Espalda',
    'Piernas',
    'Hombros',
    'Brazos',
    'Glúteos',
    'Abdomen',
    'Cardio'
  ];
  
  // Machine Modal State
  showModal = signal<boolean>(false);
  isEditing = signal<boolean>(false);
  currentMachineId = signal<number | null>(null);
  selectedFile: File | null = null;
  selectedVideoFile: File | null = null;
  selectedFileName = signal<string>('');
  selectedVideoFileName = signal<string>('');
  errorMessage = signal<string>('');
  
  // Video Player Modal State
  showVideoModal = signal<boolean>(false);
  currentVideoUrl = signal<string>('');

  // Image Modal State
  showImageModal = signal<boolean>(false);
  currentImageUrl = signal<string>('');

  // Maintenance & Alerts State (CMMS)
  activeAlerts = signal<MachineMaintenance[]>([]);
  showAlertsDrawer = signal<boolean>(false);
  selectedMachineForAlerts = signal<ExerciseMachine | null>(null);
  machineAlerts = signal<MachineMaintenance[]>([]);
  loadingAlerts = signal<boolean>(false);
  alertSuccessMessage = signal<string>('');
  alertErrorMessage = signal<string>('');
  isSubmittingAlert = signal<boolean>(false);
  alertsFilter = signal<'ALL' | 'ACTIVE' | 'RESOLVED'>('ALL');

  alertForm: FormGroup = this.fb.group({
    issueDescription: ['', [Validators.required, Validators.minLength(5)]],
    priority: ['MEDIUM', [Validators.required]]
  });
  
  @ViewChild('fileInput') fileInput!: ElementRef;
  @ViewChild('videoInput') videoInput!: ElementRef;

  machineForm: FormGroup = this.fb.group({
    emName: ['', [Validators.required]],
    targetMuscle: ['Pecho', [Validators.required]],
    emDescription: ['', [Validators.required]]
  });

  // Map of active alerts by machineId
  alertsByMachineMap = computed(() => {
    const map = new Map<number, MachineMaintenance[]>();
    for (const alert of this.activeAlerts()) {
      if (!alert.machineId) continue;
      const list = map.get(alert.machineId) || [];
      list.push(alert);
      map.set(alert.machineId, list);
    }
    return map;
  });

  // Computed filtered machine alerts inside drawer
  filteredMachineAlerts = computed(() => {
    const list = this.machineAlerts();
    const filter = this.alertsFilter();
    if (filter === 'ACTIVE') {
      return list.filter(a => (a.status || '').toUpperCase() !== 'RESOLVED');
    }
    if (filter === 'RESOLVED') {
      return list.filter(a => (a.status || '').toUpperCase() === 'RESOLVED');
    }
    return list;
  });

  // Computed filtered machines
  filteredMachines = computed(() => {
    let list = this.machines();
    const muscle = this.selectedMuscle();
    const query = this.searchQuery().trim().toLowerCase();

    if (muscle !== 'ALL') {
      list = list.filter(m => (m.targetMuscle || '').toLowerCase() === muscle.toLowerCase());
    }

    if (query) {
      list = list.filter(m => 
        (m.emName || '').toLowerCase().includes(query) ||
        (m.emDescription || '').toLowerCase().includes(query) ||
        (m.targetMuscle || '').toLowerCase().includes(query)
      );
    }

    return list;
  });

  // Computed counts for header and chips
  muscleCounts = computed(() => {
    const list = this.machines();
    const counts: Record<string, number> = {
      total: list.length
    };
    for (const group of this.muscleGroups) {
      counts[group] = list.filter(m => (m.targetMuscle || '').toLowerCase() === group.toLowerCase()).length;
    }
    return counts;
  });

  ngOnInit(): void {
    const role = this.authService.getUserRole();
    this.isAdmin.set(role === 1);
    this.isTrainer.set(role === 2);
    this.isClient.set(role === 3);
    this.loadMachines();
    this.loadActiveAlerts();
  }

  loadMachines() {
    this.loading.set(true);
    this.machineService.getAll().subscribe({
      next: (data) => {
        this.machines.set(data || []);
        this.loading.set(false);
      },
      error: (err) => {
        console.error('Error loading machines', err);
        this.loading.set(false);
      }
    });
  }

  loadActiveAlerts() {
    this.maintenanceService.getActiveAlerts().subscribe({
      next: (alerts) => this.activeAlerts.set(alerts || []),
      error: (err) => console.error('Error loading active alerts', err)
    });
  }

  getMachineStatus(machineId?: number): { status: 'OPERATIONAL' | 'WARNING' | 'CRITICAL'; label: string; badgeClass: string; icon: string; alertCount: number } {
    if (!machineId) {
      return { status: 'OPERATIONAL', label: 'Operativa', badgeClass: 'status-ok', icon: 'check_circle', alertCount: 0 };
    }
    const alerts = this.alertsByMachineMap().get(machineId) || [];
    if (alerts.length === 0) {
      return { status: 'OPERATIONAL', label: 'Operativa', badgeClass: 'status-ok', icon: 'check_circle', alertCount: 0 };
    }
    const hasHigh = alerts.some(a => (a.priority || '').toUpperCase() === 'HIGH');
    if (hasHigh) {
      return { status: 'CRITICAL', label: 'Fuera de Servicio', badgeClass: 'status-critical', icon: 'error', alertCount: alerts.length };
    }
    return { status: 'WARNING', label: 'En Mantenimiento', badgeClass: 'status-warning', icon: 'build', alertCount: alerts.length };
  }

  // ==========================================
  // Maintenance & Alerts Drawer Actions
  // ==========================================
  openAlertsDrawer(machine: ExerciseMachine) {
    this.selectedMachineForAlerts.set(machine);
    this.alertSuccessMessage.set('');
    this.alertErrorMessage.set('');
    this.alertsFilter.set('ALL');
    this.alertForm.reset({
      issueDescription: '',
      priority: 'MEDIUM'
    });
    this.loadAlertsForMachine(machine.pkIdMch!);
    this.showAlertsDrawer.set(true);
  }

  closeAlertsDrawer() {
    this.showAlertsDrawer.set(false);
    this.selectedMachineForAlerts.set(null);
    this.alertSuccessMessage.set('');
    this.alertErrorMessage.set('');
  }

  loadAlertsForMachine(machineId: number) {
    this.loadingAlerts.set(true);
    this.maintenanceService.getByMachine(machineId).subscribe({
      next: (alerts) => {
        this.machineAlerts.set(alerts || []);
        this.loadingAlerts.set(false);
      },
      error: (err) => {
        console.error('Error fetching machine alerts', err);
        this.loadingAlerts.set(false);
      }
    });
  }

  submitAlert() {
    if (this.alertForm.invalid) {
      this.alertForm.markAllAsTouched();
      return;
    }
    const machine = this.selectedMachineForAlerts();
    if (!machine || !machine.pkIdMch) return;

    this.isSubmittingAlert.set(true);
    this.alertSuccessMessage.set('');
    this.alertErrorMessage.set('');

    const formVal = this.alertForm.value;
    const alertData: Partial<MachineMaintenance> = {
      machineId: machine.pkIdMch,
      issueDescription: formVal.issueDescription.trim(),
      priority: formVal.priority || 'MEDIUM',
      status: 'REPORTED'
    };

    this.maintenanceService.create(alertData).subscribe({
      next: (created) => {
        this.isSubmittingAlert.set(false);
        this.alertSuccessMessage.set(this.isClient() 
          ? '¡Reporte recibido exitosamente! El equipo de mantenimiento revisará el equipo a la brevedad.'
          : 'Alerta de mantenimiento registrada y publicada en el sistema.');
        this.alertForm.reset({
          issueDescription: '',
          priority: 'MEDIUM'
        });
        this.loadAlertsForMachine(machine.pkIdMch!);
        this.loadActiveAlerts();
      },
      error: (err) => {
        this.isSubmittingAlert.set(false);
        this.alertErrorMessage.set('No se pudo registrar la alerta: ' + (err.error?.message || err.message));
      }
    });
  }

  resolveAlert(alertId?: number) {
    if (!alertId || (!this.isAdmin() && !this.isTrainer())) return;
    this.maintenanceService.resolve(alertId).subscribe({
      next: () => {
        const machine = this.selectedMachineForAlerts();
        if (machine && machine.pkIdMch) {
          this.loadAlertsForMachine(machine.pkIdMch);
        }
        this.loadActiveAlerts();
      },
      error: (err) => alert('No se pudo resolver la alerta: ' + (err.error?.message || err.message))
    });
  }

  deleteAlert(alertId?: number) {
    if (!alertId || !this.isAdmin()) return;
    if (confirm('¿Eliminar este registro de mantenimiento?')) {
      this.maintenanceService.delete(alertId).subscribe({
        next: () => {
          const machine = this.selectedMachineForAlerts();
          if (machine && machine.pkIdMch) {
            this.loadAlertsForMachine(machine.pkIdMch);
          }
          this.loadActiveAlerts();
        },
        error: (err) => alert('No se pudo eliminar el registro: ' + (err.error?.message || err.message))
      });
    }
  }

  getAlertPriorityClass(priority?: string): string {
    const p = (priority || '').toUpperCase();
    if (p === 'HIGH') return 'p-high';
    if (p === 'LOW') return 'p-low';
    return 'p-medium';
  }

  getAlertStatusClass(status?: string): string {
    const s = (status || '').toUpperCase();
    if (s === 'RESOLVED') return 's-resolved';
    if (s === 'IN_PROGRESS') return 's-progress';
    return 's-reported';
  }

  formatTimeAgo(dateStr?: string): string {
    if (!dateStr) return '';
    try {
      const date = new Date(dateStr);
      const now = new Date();
      const diffMs = now.getTime() - date.getTime();
      const diffDays = Math.floor(diffMs / (1000 * 60 * 60 * 24));
      if (diffDays <= 0) return 'Hoy';
      if (diffDays === 1) return 'Hace 1 día';
      return `Hace ${diffDays} días`;
    } catch {
      return dateStr;
    }
  }

  formatDate(dateStr?: string): string {
    if (!dateStr) return '';
    try {
      return new Date(dateStr).toLocaleDateString('es-CO', {
        year: 'numeric',
        month: 'short',
        day: 'numeric',
        hour: '2-digit',
        minute: '2-digit'
      });
    } catch {
      return dateStr;
    }
  }

  getMuscleClass(muscle?: string): string {
    if (!muscle) return 'muscle-default';
    const normalized = muscle.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/\s+/g, '-');
    return `muscle-${normalized}`;
  }

  playVideo(url: string) {
    this.currentVideoUrl.set(url);
    this.showVideoModal.set(true);
  }

  closeVideoModal() {
    this.showVideoModal.set(false);
    this.currentVideoUrl.set('');
  }

  viewImage(url: string | undefined) {
    if (!url) return;
    this.currentImageUrl.set(url);
    this.showImageModal.set(true);
  }

  closeImageModal() {
    this.showImageModal.set(false);
    this.currentImageUrl.set('');
  }

  openModal(machine?: ExerciseMachine) {
    this.errorMessage.set('');
    this.selectedFile = null;
    this.selectedVideoFile = null;
    this.selectedFileName.set('');
    this.selectedVideoFileName.set('');
    if (machine) {
      this.isEditing.set(true);
      this.currentMachineId.set(machine.pkIdMch || null);
      this.machineForm.patchValue({
        emName: machine.emName,
        targetMuscle: machine.targetMuscle || 'Pecho',
        emDescription: machine.emDescription
      });
    } else {
      this.isEditing.set(false);
      this.currentMachineId.set(null);
      this.machineForm.reset({
        emName: '',
        targetMuscle: 'Pecho',
        emDescription: ''
      });
    }
    this.showModal.set(true);
  }

  closeModal() {
    this.showModal.set(false);
    this.machineForm.reset({
      emName: '',
      targetMuscle: 'Pecho',
      emDescription: ''
    });
    this.selectedFile = null;
    this.selectedVideoFile = null;
    this.selectedFileName.set('');
    this.selectedVideoFileName.set('');
    if (this.fileInput?.nativeElement) {
      this.fileInput.nativeElement.value = '';
    }
    if (this.videoInput?.nativeElement) {
      this.videoInput.nativeElement.value = '';
    }
  }

  onFileSelected(event: any) {
    const file: File = event.target.files[0];
    if (file) {
      this.selectedFile = file;
      this.selectedFileName.set(file.name);
    } else {
      this.selectedFile = null;
      this.selectedFileName.set('');
    }
  }

  clearSelectedFile(event?: Event) {
    if (event) {
      event.preventDefault();
      event.stopPropagation();
    }
    this.selectedFile = null;
    this.selectedFileName.set('');
    if (this.fileInput?.nativeElement) {
      this.fileInput.nativeElement.value = '';
    }
  }

  onVideoSelected(event: any) {
    const file: File = event.target.files[0];
    if (file) {
      this.selectedVideoFile = file;
      this.selectedVideoFileName.set(file.name);
    } else {
      this.selectedVideoFile = null;
      this.selectedVideoFileName.set('');
    }
  }

  clearSelectedVideo(event?: Event) {
    if (event) {
      event.preventDefault();
      event.stopPropagation();
    }
    this.selectedVideoFile = null;
    this.selectedVideoFileName.set('');
    if (this.videoInput?.nativeElement) {
      this.videoInput.nativeElement.value = '';
    }
  }

  saveMachine() {
    if (this.machineForm.invalid) {
      this.machineForm.markAllAsTouched();
      return;
    }

    const formValue = this.machineForm.value;

    if (!this.isEditing() && !this.selectedFile) {
      this.errorMessage.set('La imagen de la máquina es requerida.');
      return;
    }

    const machineData: ExerciseMachine = {
      emName: formValue.emName,
      targetMuscle: formValue.targetMuscle,
      emDescription: formValue.emDescription
    };

    if (this.isEditing()) {
      machineData.pkIdMch = this.currentMachineId()!;
      machineData.urlImg = this.machines().find(m => m.pkIdMch === this.currentMachineId())?.urlImg;
      machineData.urlVideo = this.machines().find(m => m.pkIdMch === this.currentMachineId())?.urlVideo;

      if (this.selectedFile || this.selectedVideoFile) {
        this.machineService.updateWithFiles(machineData, this.selectedFile, this.selectedVideoFile).subscribe({
          next: () => {
            this.loadMachines();
            this.closeModal();
          },
          error: this.handleError.bind(this)
        });
      } else {
        this.machineService.updateWithoutImage(machineData.pkIdMch, machineData).subscribe({
          next: () => {
            this.loadMachines();
            this.closeModal();
          },
          error: this.handleError.bind(this)
        });
      }
    } else {
      this.machineService.create(machineData, this.selectedFile, this.selectedVideoFile).subscribe({
        next: () => {
          this.loadMachines();
          this.closeModal();
        },
        error: this.handleError.bind(this)
      });
    }
  }

  deleteMachine(id: number | undefined) {
    if (!id) return;
    if (confirm('¿Estás seguro de que deseas eliminar esta máquina?')) {
      this.machineService.delete(id).subscribe({
        next: () => {
          this.loadMachines();
        },
        error: (err) => {
          console.error('Error deleting machine', err);
          alert('No se pudo eliminar la máquina.');
        }
      });
    }
  }

  private handleError(err: any) {
    console.error('Error saving machine', err);
    let msg = 'Ocurrió un error al guardar la máquina.';
    if (err.error?.message) {
      msg = err.error.message;
    } else if (typeof err.error === 'string') {
      msg = err.error;
    }
    this.errorMessage.set(msg);
  }
}
