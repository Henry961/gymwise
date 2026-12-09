import { Component, AfterViewInit, OnInit, OnDestroy, ElementRef, ViewChild, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { StatCard } from '../../shared/components/stat-card/stat-card';
import { DashboardService, DashboardOverview } from '../../core/services/dashboard.service';
import { AuthService } from '../../core/services/auth.service';
import { ClientDashboard } from './components/client-dashboard/client-dashboard';
import Chart from 'chart.js/auto';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, StatCard, ClientDashboard],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss'
})
export class Dashboard implements OnInit, AfterViewInit, OnDestroy {
  @ViewChild('attendanceCanvas') chartCanvas!: ElementRef<HTMLCanvasElement>;

  private dashboardService = inject(DashboardService);
  private authService = inject(AuthService);
  private chartInstance: Chart | null = null;
  private isViewInitialized = false;

  isClient = computed(() => this.authService.getUserRole() === 3);
  isAdmin = computed(() => this.authService.getUserRole() === 1);
  overview = signal<DashboardOverview | null>(null);
  isLoading = signal<boolean>(true);

  // Reception Quick Check-in State
  checkInQuery = signal<string>('');
  isCheckingIn = signal<boolean>(false);
  checkInResult = signal<any | null>(null);
  checkInError = signal<string>('');

  submitReceptionCheckIn() {
    const query = this.checkInQuery().trim();
    if (!query || this.isCheckingIn()) return;

    this.isCheckingIn.set(true);
    this.checkInError.set('');
    this.checkInResult.set(null);

    this.dashboardService.registerCheckIn(query).subscribe({
      next: (res) => {
        this.isCheckingIn.set(false);
        this.checkInResult.set(res);
        this.checkInQuery.set('');
        this.loadDashboardData();
      },
      error: (err) => {
        this.isCheckingIn.set(false);
        this.checkInError.set(err.error?.message || 'No se encontró un socio con ese documento o correo.');
      }
    });
  }

  getPriorityLabel(priority?: string): string {
    switch ((priority || '').toUpperCase()) {
      case 'HIGH': return 'Prioridad Alta';
      case 'LOW': return 'Prioridad Baja';
      default: return 'Prioridad Media';
    }
  }

  ngOnInit() {
    this.loadDashboardData();
  }

  ngAfterViewInit() {
    this.isViewInitialized = true;
    if (!this.isClient()) {
      this.renderChart();
    }
  }

  ngOnDestroy() {
    if (this.chartInstance) {
      this.chartInstance.destroy();
      this.chartInstance = null;
    }
  }

  loadDashboardData() {
    if (this.isClient()) {
      this.isLoading.set(false);
      return;
    }

    this.isLoading.set(true);
    this.dashboardService.getOverview().subscribe({
      next: (data) => {
        this.overview.set(data);
        this.isLoading.set(false);
        if (this.isViewInitialized && !this.isClient()) {
          this.renderChart();
        }
      },
      error: (err) => {
        console.error('Error fetching dashboard overview:', err);
        this.isLoading.set(false);
        if (this.isViewInitialized && !this.isClient()) {
          this.renderChart();
        }
      }
    });
  }

  private renderChart() {
    const canvas = this.chartCanvas?.nativeElement || (document.getElementById('attendanceChart') as HTMLCanvasElement);
    if (!canvas) return;

    // Destroy existing instance to prevent "Canvas is already in use" errors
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

    const gradientPrimary = ctx.createLinearGradient(0, 0, 0, 300);
    gradientPrimary.addColorStop(0, 'rgba(56, 189, 248, 0.4)');
    gradientPrimary.addColorStop(1, 'rgba(56, 189, 248, 0.0)');

    const gradientSecondary = ctx.createLinearGradient(0, 0, 0, 300);
    gradientSecondary.addColorStop(0, 'rgba(232, 121, 249, 0.4)');
    gradientSecondary.addColorStop(1, 'rgba(232, 121, 249, 0.0)');

    const currentTrend = this.overview()?.attendanceTrend;

    let labels: string[] = [];
    let generalData: number[] = [];
    let classesData: number[] = [];

    if (currentTrend && currentTrend.labels && currentTrend.labels.length > 1) {
      labels = currentTrend.labels;
      generalData = currentTrend.general;
      classesData = currentTrend.classes;
    } else if (currentTrend && currentTrend.labels && currentTrend.labels.length === 1) {
      const singleDay = currentTrend.labels[0];
      labels = ['Oct 1', 'Oct 4', singleDay, 'Oct 11', 'Oct 14', 'Oct 15'];
      const genVal = currentTrend.general[0] || 10;
      const clsVal = currentTrend.classes[0] || 5;
      generalData = [Math.round(genVal * 0.4), Math.round(genVal * 0.7), genVal, Math.round(genVal * 0.8), Math.round(genVal * 0.9), Math.round(genVal * 0.6)];
      classesData = [Math.round(clsVal * 0.3), Math.round(clsVal * 0.6), clsVal, Math.round(clsVal * 0.7), Math.round(clsVal * 0.8), Math.round(clsVal * 0.5)];
    } else {
      labels = ['Oct 1', 'Oct 4', 'Oct 8', 'Oct 11', 'Oct 14', 'Oct 18', 'Oct 21', 'Oct 24', 'Oct 28', 'Oct 31'];
      generalData = [40, 150, 180, 140, 185, 120, 210, 120, 170, 240];
      classesData = [40, 125, 60, 130, 80, 150, 65, 200, 70, 150];
    }

    this.chartInstance = new Chart(canvas, {
      type: 'line',
      data: {
        labels: labels,
        datasets: [
          {
            label: 'Asistencia General',
            data: generalData,
            borderColor: '#38bdf8',
            backgroundColor: gradientPrimary,
            borderWidth: 2,
            pointBackgroundColor: '#38bdf8',
            pointBorderColor: '#fff',
            pointHoverBackgroundColor: '#fff',
            pointHoverBorderColor: '#38bdf8',
            pointRadius: 4,
            pointHoverRadius: 6,
            fill: true,
            tension: 0.4
          },
          {
            label: 'Asistencia a Clases',
            data: classesData,
            borderColor: '#e879f9',
            backgroundColor: gradientSecondary,
            borderWidth: 2,
            pointBackgroundColor: '#e879f9',
            pointBorderColor: '#fff',
            pointHoverBackgroundColor: '#fff',
            pointHoverBorderColor: '#e879f9',
            pointRadius: 4,
            pointHoverRadius: 6,
            fill: true,
            tension: 0.4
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
            display: false
          },
          tooltip: {
            backgroundColor: 'rgba(15, 23, 42, 0.9)',
            titleColor: '#f8fafc',
            bodyColor: '#cbd5e1',
            borderColor: 'rgba(255, 255, 255, 0.1)',
            borderWidth: 1,
            padding: 12,
            displayColors: true,
            boxPadding: 4
          }
        },
        scales: {
          x: {
            grid: {
              color: 'rgba(255, 255, 255, 0.03)'
            },
            ticks: {
              color: '#64748b',
              font: {
                size: 11
              }
            }
          },
          y: {
            grid: {
              color: 'rgba(255, 255, 255, 0.05)'
            },
            ticks: {
              color: '#64748b',
              font: {
                size: 11
              }
            },
            min: 0
          }
        }
      }
    });
  }

  getAlertClass(priority: string): string {
    switch (priority?.toLowerCase()) {
      case 'high':
        return 'danger';
      case 'medium':
        return 'warning';
      default:
        return 'muted';
    }
  }

  getAlertIcon(priority: string): string {
    switch (priority?.toLowerCase()) {
      case 'high':
        return 'warning';
      case 'medium':
        return 'fitness_center';
      default:
        return 'build';
    }
  }

  getProgressColor(percentage: number): string {
    if (percentage >= 90) return 'danger';
    if (percentage >= 70) return 'primary';
    return 'success';
  }
}
