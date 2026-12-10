import {
  Component,
  ElementRef,
  OnDestroy,
  ViewChild,
  computed,
  effect,
  inject,
  signal
} from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import jsQR from 'jsqr';
import * as QRCode from 'qrcode';
import { QrAccessService, QrModalTab } from '../../../core/services/qr-access.service';
import { AuthService } from '../../../core/services/auth.service';
import { DashboardService } from '../../../core/services/dashboard.service';
import { extractApiError } from '../../../core/utils/validation.utils';

export interface CheckInResultCard {
  fullName: string;
  memberCode: string;
  planName: string;
  membershipStatus: string;
  attendancesThisMonth: number;
  message: string;
}

@Component({
  selector: 'app-qr-access-modal',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './qr-access-modal.html',
  styleUrl: './qr-access-modal.scss'
})
export class QrAccessModal implements OnDestroy {
  private static readonly SEDE_QR_PAYLOAD = 'GYMWISE-SEDE:CHECKIN';

  @ViewChild('videoElement') videoElement?: ElementRef<HTMLVideoElement>;
  @ViewChild('canvasElement') canvasElement?: ElementRef<HTMLCanvasElement>;

  readonly qrAccess = inject(QrAccessService);
  readonly authService = inject(AuthService);
  private dashboardService = inject(DashboardService);

  private mediaStream: MediaStream | null = null;
  private scanRafId: number | null = null;
  private facingMode: 'environment' | 'user' = 'environment';

  readonly cameraActive = signal<boolean>(false);
  readonly cameraError = signal<string | null>(null);
  readonly isProcessing = signal<boolean>(false);
  readonly checkInResult = signal<CheckInResultCard | null>(null);
  readonly errorResult = signal<string | null>(null);

  readonly memberQrDataUrl = signal<string>('');
  readonly sedeQrDataUrl = signal<string>('');
  manualIdentifier = '';

  readonly userRole = computed(() => {
    this.authService.isAuthenticated();
    return this.authService.getUserRole() || 3;
  });

  readonly isStaff = computed(() => this.userRole() === 1 || this.userRole() === 2);

  readonly memberCodeDisplay = computed(() => {
    this.authService.isAuthenticated();
    const uid = this.authService.getUserId();
    return uid ? `GW-${String(uid).padStart(4, '0')}` : 'GW-SOCIO';
  });

  constructor() {
    effect(() => {
      const open = this.qrAccess.isOpen();
      const tab = this.qrAccess.activeTab();
      if (open) {
        this.generateQrImages();
        if (tab === 'SCAN') {
          setTimeout(() => this.startCamera(), 120);
        } else {
          this.stopCamera();
        }
      } else {
        this.stopCamera();
        this.checkInResult.set(null);
        this.errorResult.set(null);
      }
    });
  }

  switchTab(tab: QrModalTab): void {
    this.checkInResult.set(null);
    this.errorResult.set(null);
    this.qrAccess.activeTab.set(tab);
  }

  closeModal(): void {
    this.stopCamera();
    this.qrAccess.close();
  }

  async toggleCameraFacing(): Promise<void> {
    this.facingMode = this.facingMode === 'environment' ? 'user' : 'environment';
    await this.startCamera();
  }

  async startCamera(): Promise<void> {
    this.stopCamera();
    this.cameraError.set(null);

    if (typeof navigator === 'undefined' || !navigator.mediaDevices?.getUserMedia) {
      this.cameraError.set('La cámara en vivo no está disponible en este navegador. Puedes subir o tomar foto del QR abajo.');
      return;
    }

    try {
      this.mediaStream = await navigator.mediaDevices.getUserMedia({
        video: {
          facingMode: { ideal: this.facingMode },
          width: { ideal: 720 },
          height: { ideal: 720 }
        },
        audio: false
      });

      const video = this.videoElement?.nativeElement;
      if (!video) {
        this.stopCamera();
        return;
      }

      video.srcObject = this.mediaStream;
      video.setAttribute('playsinline', 'true');
      await video.play();
      this.cameraActive.set(true);
      this.scanFrameLoop();
    } catch {
      this.cameraActive.set(false);
      this.cameraError.set('Permiso de cámara denegado o sin cámara activa. Usa el botón de capturar foto del QR o ingresa el código.');
    }
  }

  stopCamera(): void {
    if (this.scanRafId !== null && typeof cancelAnimationFrame !== 'undefined') {
      cancelAnimationFrame(this.scanRafId);
      this.scanRafId = null;
    }
    if (this.mediaStream) {
      this.mediaStream.getTracks().forEach(track => track.stop());
      this.mediaStream = null;
    }
    this.cameraActive.set(false);
  }

  private scanFrameLoop(): void {
    if (!this.cameraActive() || !this.qrAccess.isOpen() || this.qrAccess.activeTab() !== 'SCAN') {
      return;
    }

    const video = this.videoElement?.nativeElement;
    const canvas = this.canvasElement?.nativeElement;
    if (video && canvas && video.readyState === video.HAVE_ENOUGH_DATA && !this.isProcessing()) {
      const width = video.videoWidth;
      const height = video.videoHeight;
      if (width > 0 && height > 0) {
        canvas.width = width;
        canvas.height = height;
        const ctx = canvas.getContext('2d', { willReadFrequently: true });
        if (ctx) {
          ctx.drawImage(video, 0, 0, width, height);
          const imageData = ctx.getImageData(0, 0, width, height);
          const decoded = jsQR(imageData.data, imageData.width, imageData.height, {
            inversionAttempts: 'dontInvert'
          });
          if (decoded && decoded.data) {
            this.stopCamera();
            this.handleDecodedQrPayload(decoded.data);
            return;
          }
        }
      }
    }

    this.scanRafId = requestAnimationFrame(() => this.scanFrameLoop());
  }

  onQrImageSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) return;

    this.errorResult.set(null);
    const reader = new FileReader();
    reader.onload = () => {
      const img = new Image();
      img.onload = () => {
        const canvas = document.createElement('canvas');
        canvas.width = img.width;
        canvas.height = img.height;
        const ctx = canvas.getContext('2d');
        if (!ctx) return;
        ctx.drawImage(img, 0, 0);
        const imageData = ctx.getImageData(0, 0, canvas.width, canvas.height);
        const code = jsQR(imageData.data, imageData.width, imageData.height);
        if (code && code.data) {
          this.stopCamera();
          this.handleDecodedQrPayload(code.data);
        } else {
          this.errorResult.set('No se detectó un código QR válido en la imagen capturada. Intenta acercar más la cámara.');
        }
      };
      img.src = reader.result as string;
    };
    reader.readAsDataURL(file);
    input.value = '';
  }

  submitManualCheckIn(): void {
    const clean = this.manualIdentifier.trim();
    if (!clean) return;
    this.executeCheckIn(clean);
  }

  private handleDecodedQrPayload(raw: string): void {
    const value = raw.trim();
    if (!value) return;

    // Official Gym Entrance QR scanned by Member (or Staff)
    if (
      value.toUpperCase() === QrAccessModal.SEDE_QR_PAYLOAD ||
      value.toUpperCase().startsWith('GYMWISE-SEDE:')
    ) {
      this.executeCheckIn(undefined);
      return;
    }

    // Member Digital ID Card QR scanned by Staff (or self)
    if (value.toUpperCase().startsWith('GYMWISE-MEMBER:')) {
      const targetId = value.substring('GYMWISE-MEMBER:'.length).trim();
      if (this.isStaff()) {
        this.executeCheckIn(targetId);
      } else {
        this.executeCheckIn(undefined);
      }
      return;
    }

    // Raw GW-XXXX, document number, or email QR
    if (this.isStaff()) {
      this.executeCheckIn(value);
    } else {
      this.errorResult.set('Código QR no reconocido como acceso oficial de sede Steel Body Gym.');
    }
  }

  executeCheckIn(identifier?: string): void {
    if (this.isProcessing()) return;
    this.isProcessing.set(true);
    this.errorResult.set(null);
    this.checkInResult.set(null);

    if (typeof navigator !== 'undefined' && 'vibrate' in navigator) {
      try {
        navigator.vibrate(80);
      } catch {
        // Ignore vibration restriction
      }
    }

    this.dashboardService.registerCheckIn(identifier).subscribe({
      next: (res) => {
        this.isProcessing.set(false);
        this.manualIdentifier = '';
        this.checkInResult.set({
          fullName: res.fullName || this.authService.getUserName(),
          memberCode: res.memberCode || this.memberCodeDisplay(),
          planName: res.planName || 'Membresía Steel Body Gym',
          membershipStatus: res.membershipStatus || 'ACTIVA',
          attendancesThisMonth: res.attendancesThisMonth || 1,
          message: res.message || '¡Check-in registrado exitosamente!'
        });
        this.qrAccess.notifyCheckInCompleted();
      },
      error: (err) => {
        this.isProcessing.set(false);
        this.errorResult.set(extractApiError(err, 'No se pudo validar el código QR de asistencia.'));
      }
    });
  }

  resetScanner(): void {
    this.checkInResult.set(null);
    this.errorResult.set(null);
    this.startCamera();
  }

  downloadSedePoster(): void {
    const dataUrl = this.sedeQrDataUrl();
    if (!dataUrl) return;
    const anchor = document.createElement('a');
    anchor.href = dataUrl;
    anchor.download = 'SteelBodyGym_QR_Entrada_Sede.png';
    anchor.click();
  }

  private async generateQrImages(): Promise<void> {
    try {
      const uid = this.authService.getUserId();
      const identifier = uid ? `GW-${String(uid).padStart(4, '0')}` : (this.authService.getUserEmail() || 'SOCIO');
      const memberPayload = `GYMWISE-MEMBER:${identifier}`;

      const memberUrl = await QRCode.toDataURL(memberPayload, {
        width: 280,
        margin: 2,
        color: { dark: '#0B0F19', light: '#FFFFFF' }
      });
      this.memberQrDataUrl.set(memberUrl);

      const sedeUrl = await QRCode.toDataURL(QrAccessModal.SEDE_QR_PAYLOAD, {
        width: 300,
        margin: 2,
        color: { dark: '#0B0F19', light: '#FFFFFF' }
      });
      this.sedeQrDataUrl.set(sedeUrl);
    } catch (err) {
      console.error('Error generating QR code images', err);
    }
  }

  ngOnDestroy(): void {
    this.stopCamera();
  }
}
