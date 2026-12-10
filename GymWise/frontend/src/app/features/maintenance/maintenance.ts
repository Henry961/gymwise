import { Component, inject, signal, computed, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, FormsModule, Validators } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { MaintenanceService } from '../../core/services/maintenance.service';
import { MachineService } from '../../core/services/machine.service';
import { AuthService } from '../../core/services/auth.service';
import { extractApiError } from '../../core/utils/validation.utils';
import { MachineMaintenance } from '../../core/models/maintenance.model';
import { ExerciseMachine } from '../../core/models/machine.model';

export interface MachineWithStatus {
  machine: ExerciseMachine;
  status: 'OPERATIONAL' | 'WARNING' | 'CRITICAL';
  label: string;
  badgeClass: string;
  icon: string;
  activeAlerts: MachineMaintenance[];
}

@Component({
  selector: 'app-maintenance',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FormsModule, RouterModule],
  templateUrl: './maintenance.html',
  styleUrl: './maintenance.scss'
})
export class Maintenance implements OnInit {
  private maintenanceService = inject(MaintenanceService);
  private machineService = inject(MachineService);
  private authService = inject(AuthService);
  private fb = inject(FormBuilder);

  // Data signals
  machines = signal<ExerciseMachine[]>([]);
  allAlerts = signal<MachineMaintenance[]>([]);
  activeAlerts = signal<MachineMaintenance[]>([]);
  loading = signal<boolean>(true);

  // User role signals
  isAdmin = signal<boolean>(false);
  isTrainer = signal<boolean>(false);
  isClient = signal<boolean>(false);

  // Filters & Navigation
  activeTab = signal<'active' | 'machines' | 'history'>('active');
  priorityFilter = signal<'ALL' | 'HIGH' | 'MEDIUM' | 'LOW'>('ALL');
  searchQuery = signal<string>('');

  // Report Modal State
  showReportModal = signal<boolean>(false);
  submittingReport = signal<boolean>(false);
  reportSuccessMessage = signal<string>('');
  reportErrorMessage = signal<string>('');

  // Resolve Modal State
  showResolveModal = signal<boolean>(false);
  selectedAlertForResolve = signal<MachineMaintenance | null>(null);
  submittingResolve = signal<boolean>(false);

  // Image zoom modal
  zoomedImageUrl = signal<string | null>(null);

  // Form for reporting an issue
  reportForm: FormGroup = this.fb.group({
    machineId: ['', [Validators.required]],
    issueDescription: ['', [Validators.required, Validators.minLength(5)]],
    priority: ['MEDIUM', [Validators.required]]
  });

  // Machine lookup map
  machinesMap = computed(() => {
    const map = new Map<number, ExerciseMachine>();
    for (const m of this.machines()) {
      if (m.pkIdMch) {
        map.set(m.pkIdMch, m);
      }
    }
    return map;
  });

  // Active alerts grouped by machineId
  activeAlertsByMachineMap = computed(() => {
    const map = new Map<number, MachineMaintenance[]>();
    for (const alert of this.activeAlerts()) {
      if (!alert.machineId) continue;
      const list = map.get(alert.machineId) || [];
      list.push(alert);
      map.set(alert.machineId, list);
    }
    return map;
  });

  // Machines combined with their live operational status
  machinesWithStatus = computed<MachineWithStatus[]>(() => {
    const alertsMap = this.activeAlertsByMachineMap();
    return this.machines().map(machine => {
      const machineId = machine.pkIdMch || 0;
      const alerts = alertsMap.get(machineId) || [];

      if (alerts.length === 0) {
        return {
          machine,
          status: 'OPERATIONAL',
          label: 'Operativa',
          badgeClass: 'status-ok',
          icon: 'check_circle',
          activeAlerts: []
        };
      }

      const hasHigh = alerts.some(a => (a.priority || '').toUpperCase() === 'HIGH');
      if (hasHigh) {
        return {
          machine,
          status: 'CRITICAL',
          label: 'Fuera de Servicio',
          badgeClass: 'status-critical',
          icon: 'error',
          activeAlerts: alerts
        };
      }

      return {
        machine,
        status: 'WARNING',
        label: 'En Mantenimiento',
        badgeClass: 'status-warning',
        icon: 'build',
        activeAlerts: alerts
      };
    });
  });

  // KPI Metrics
  kpiStats = computed(() => {
    const list = this.machinesWithStatus();
    const operational = list.filter(m => m.status === 'OPERATIONAL').length;
    const warning = list.filter(m => m.status === 'WARNING').length;
    const critical = list.filter(m => m.status === 'CRITICAL').length;
    const activeCount = this.activeAlerts().length;

    return {
      totalMachines: list.length,
      operational,
      warning,
      critical,
      activeAlertsCount: activeCount
    };
  });

  // Filtered alerts for the Active tab
  filteredActiveAlerts = computed(() => {
    let list = this.activeAlerts();
    const priority = this.priorityFilter();
    const query = this.searchQuery().trim().toLowerCase();
    const map = this.machinesMap();

    if (priority !== 'ALL') {
      list = list.filter(a => (a.priority || '').toUpperCase() === priority);
    }

    if (query) {
      list = list.filter(a => {
        const m = map.get(a.machineId);
        const machineName = (m?.emName || '').toLowerCase();
        const desc = (a.issueDescription || '').toLowerCase();
        const prio = (a.priority || '').toLowerCase();
        return machineName.includes(query) || desc.includes(query) || prio.includes(query);
      });
    }

    return list;
  });

  // Filtered alerts for the History tab
  filteredHistoryAlerts = computed(() => {
    let list = this.allAlerts();
    const priority = this.priorityFilter();
    const query = this.searchQuery().trim().toLowerCase();
    const map = this.machinesMap();

    if (priority !== 'ALL') {
      list = list.filter(a => (a.priority || '').toUpperCase() === priority);
    }

    if (query) {
      list = list.filter(a => {
        const m = map.get(a.machineId);
        const machineName = (m?.emName || '').toLowerCase();
        const desc = (a.issueDescription || '').toLowerCase();
        const status = (a.status || '').toLowerCase();
        return machineName.includes(query) || desc.includes(query) || status.includes(query);
      });
    }

    return list;
  });

  // Filtered machines for the Machines tab
  filteredMachinesList = computed(() => {
    let list = this.machinesWithStatus();
    const query = this.searchQuery().trim().toLowerCase();

    if (query) {
      list = list.filter(item => {
        const name = (item.machine.emName || '').toLowerCase();
        const muscle = (item.machine.targetMuscle || '').toLowerCase();
        const desc = (item.machine.emDescription || '').toLowerCase();
        const label = item.label.toLowerCase();
        return name.includes(query) || muscle.includes(query) || desc.includes(query) || label.includes(query);
      });
    }

    return list;
  });

  ngOnInit(): void {
    const role = this.authService.getUserRole();
    this.isAdmin.set(role === 1);
    this.isTrainer.set(role === 2);
    this.isClient.set(role === 3);

    this.loadData();
  }

  loadData(): void {
    this.loading.set(true);

    // 1. Load machines
    this.machineService.getAll().subscribe({
      next: (machines) => {
        this.machines.set(machines || []);
        // 2. Load alerts
        this.loadAlerts();
      },
      error: (err) => {
        console.error('Error loading machines:', err);
        this.loading.set(false);
      }
    });
  }

  loadAlerts(): void {
    this.maintenanceService.getAll().subscribe({
      next: (alerts) => {
        const all = alerts || [];
        this.allAlerts.set(all);
        const active = all.filter(a => (a.status || '').toUpperCase() !== 'RESOLVED');
        this.activeAlerts.set(active);
        this.loading.set(false);
      },
      error: (err) => {
        console.error('Error loading maintenance alerts:', err);
        this.loading.set(false);
      }
    });
  }

  getMachine(machineId: number): ExerciseMachine | undefined {
    return this.machinesMap().get(machineId);
  }

  // Open Report Modal
  openReportModal(preselectedMachineId?: number): void {
    this.reportForm.reset({
      machineId: preselectedMachineId ? String(preselectedMachineId) : '',
      issueDescription: '',
      priority: 'MEDIUM'
    });
    this.reportSuccessMessage.set('');
    this.reportErrorMessage.set('');
    this.showReportModal.set(true);
  }

  closeReportModal(): void {
    this.showReportModal.set(false);
  }

  submitReport(): void {
    if (this.reportForm.invalid) {
      this.reportForm.markAllAsTouched();
      return;
    }

    this.submittingReport.set(true);
    this.reportErrorMessage.set('');
    this.reportSuccessMessage.set('');

    const formVal = this.reportForm.value;
    const trimmedDesc = String(formVal.issueDescription || '').trim();
    if (trimmedDesc.length < 5) {
      this.submittingReport.set(false);
      this.reportErrorMessage.set('La descripción de la falla debe tener al menos 5 caracteres.');
      return;
    }

    const alertData: Partial<MachineMaintenance> = {
      machineId: Number(formVal.machineId),
      issueDescription: trimmedDesc,
      priority: formVal.priority,
      status: 'REPORTED'
    };

    this.maintenanceService.create(alertData).subscribe({
      next: () => {
        this.submittingReport.set(false);
        this.reportSuccessMessage.set('Incidencia registrada con éxito. El equipo técnico ha sido notificado.');
        this.loadAlerts();
        setTimeout(() => {
          this.closeReportModal();
        }, 1500);
      },
      error: (err) => {
        console.error('Error reporting alert:', err);
        this.submittingReport.set(false);
        this.reportErrorMessage.set(extractApiError(err, 'No se pudo registrar la alerta. Por favor intenta de nuevo.'));
      }
    });
  }

  // Resolve Alert Modal
  openResolveModal(alert: MachineMaintenance): void {
    this.selectedAlertForResolve.set(alert);
    this.showResolveModal.set(true);
  }

  closeResolveModal(): void {
    this.showResolveModal.set(false);
    this.selectedAlertForResolve.set(null);
  }

  confirmResolve(): void {
    const alert = this.selectedAlertForResolve();
    if (!alert || !alert.id) return;

    this.submittingResolve.set(true);
    this.maintenanceService.resolve(alert.id).subscribe({
      next: () => {
        this.submittingResolve.set(false);
        this.closeResolveModal();
        this.loadAlerts();
      },
      error: (err) => {
        console.error('Error resolving alert:', err);
        this.submittingResolve.set(false);
        window.alert(extractApiError(err, 'No se pudo resolver la alerta.'));
      }
    });
  }

  // Update Status to In Progress
  markInProgress(alertItem: MachineMaintenance): void {
    if (!alertItem.id) return;
    this.maintenanceService.updateStatus(alertItem.id, 'IN_PROGRESS').subscribe({
      next: () => this.loadAlerts(),
      error: (err) => alert(extractApiError(err, 'No se pudo actualizar el estado de la alerta.'))
    });
  }

  // Delete Alert (Admin only)
  deleteAlert(alertItem: MachineMaintenance): void {
    if (!alertItem.id) return;
    const confirmDelete = window.confirm(`¿Estás seguro de eliminar el reporte #${alertItem.id}?`);
    if (!confirmDelete) return;

    this.maintenanceService.delete(alertItem.id).subscribe({
      next: () => this.loadAlerts(),
      error: (err) => alert(extractApiError(err, 'No se pudo eliminar el reporte.'))
    });
  }

  // Helper formatting methods
  formatDate(dateString?: string): string {
    if (!dateString) return 'Reciente';
    try {
      const date = new Date(dateString);
      return date.toLocaleDateString('es-ES', {
        day: '2-digit',
        month: 'short',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit'
      });
    } catch {
      return dateString;
    }
  }

  getPriorityBadge(priority?: string): { label: string; class: string; icon: string } {
    const p = (priority || '').toUpperCase();
    if (p === 'HIGH') {
      return { label: 'ALTA / CRÍTICA', class: 'priority-high', icon: 'error' };
    }
    if (p === 'LOW') {
      return { label: 'BAJA', class: 'priority-low', icon: 'info' };
    }
    return { label: 'MEDIA', class: 'priority-medium', icon: 'warning' };
  }

  getStatusBadge(status?: string): { label: string; class: string } {
    const s = (status || '').toUpperCase();
    if (s === 'RESOLVED') {
      return { label: 'Resuelta', class: 'status-badge-resolved' };
    }
    if (s === 'IN_PROGRESS') {
      return { label: 'En Reparación', class: 'status-badge-progress' };
    }
    return { label: 'Reportada', class: 'status-badge-reported' };
  }
}

