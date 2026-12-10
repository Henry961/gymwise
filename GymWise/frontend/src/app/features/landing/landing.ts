import { Component, inject, signal, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators, AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';
import { Router } from '@angular/router';
import { CommonModule } from '@angular/common';
import { AuthService } from '../../core/services/auth.service';
import { MachineService } from '../../core/services/machine.service';
import { ClassService } from '../../core/services/class.service';
import { PlatformService } from '../../core/services/platform.service';
import { extractApiError } from '../../core/utils/validation.utils';
import { environment } from '../../../environments/environment';
import * as QRCode from 'qrcode';

export function minAgeValidator(minAge: number): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    if (!control.value) {
      return null;
    }
    
    const birthDate = new Date(control.value);
    const utcBirthDate = new Date(birthDate.getTime() + birthDate.getTimezoneOffset() * 60000);
    const today = new Date();
    
    let age = today.getFullYear() - utcBirthDate.getFullYear();
    const m = today.getMonth() - utcBirthDate.getMonth();
    
    if (m < 0 || (m === 0 && today.getDate() < utcBirthDate.getDate())) {
      age--;
    }
    
    if (age < minAge || age > 120) {
      return { minAge: { requiredAge: minAge, actualAge: age } };
    }
    
    return null;
  };
}

@Component({
  selector: 'app-landing',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './landing.html',
  styleUrl: './landing.scss'
})
export class Landing implements OnInit {
  private fb = inject(FormBuilder);
  private authService = inject(AuthService);
  private router = inject(Router);
  private machineService = inject(MachineService);
  private classService = inject(ClassService);
  readonly platformService = inject(PlatformService);

  readonly apkDownloadUrl = `${environment.publicWebUrl}${environment.apkDownloadPath}`;
  readonly pwaInstallUrl = `${environment.publicWebUrl}/login`;
  readonly mobileQrPlatform = signal<'ANDROID' | 'IOS'>('ANDROID');
  readonly apkQrDataUrl = signal<string>('');
  readonly iosQrDataUrl = signal<string>('');
  private deferredPwaPrompt: any = null;
  readonly canInstallPwaDirect = signal<boolean>(false);

  showLoginModal = signal<boolean>(false);
  isLoginMode = signal<boolean>(true);
  isLoading = signal<boolean>(false);
  errorMessage = signal<string | null>(null);
  showPassword = signal<boolean>(false);
  showRegisterPassword = signal<boolean>(false);

  togglePasswordVisibility() {
    this.showPassword.update((val) => !val);
  }

  toggleRegisterPasswordVisibility() {
    this.showRegisterPassword.update((val) => !val);
  }

  showFeatureModal = signal<boolean>(false);
  activeFeature = signal<'machines' | 'trainers' | 'classes' | null>(null);
  currentCarouselIndex = signal<number>(0);
  
  selectedFile: File | null = null;
  selectedFileName = signal<string>('');

  featureData = {
    machines: {
      title: 'Máquinas de Última Generación',
      images: ['assets/images/machine_1.jpg', 'assets/images/machine_2.jpg'],
      names: ['Cintas Biométricas', 'Estaciones de Fuerza'],
      descriptions: ['Cintas de correr inteligentes con seguimiento biométrico.', 'Estaciones avanzadas de fuerza para todos los niveles.']
    },
    trainers: {
      title: 'Entrenadores Certificados',
      images: ['assets/images/trainer_1.jpg', 'assets/images/trainer_2.jpg'],
      names: ['Coaches Especialistas', 'Acompañamiento 1-a-1'],
      descriptions: ['Profesionales certificados para guiar tu transformación física.', 'Coaching personalizado y corrección biomecánica.']
    },
    classes: {
      title: 'Clases Grupales Dinámicas',
      images: ['assets/images/class_1.jpg', 'assets/images/class_2.jpg'],
      names: ['Sesiones de Ritmo & Cardio', 'Yoga & Movilidad'],
      descriptions: ['Sesiones de alta energía con iluminación inmersiva.', 'Clases de yoga, pilates y movilidad para cuerpo y mente.']
    }
  };


  loginForm = this.fb.nonNullable.group({
    username: ['', Validators.required],
    password: ['', Validators.required]
  });

  registerForm = this.fb.nonNullable.group({
    idDocumentType: [1, Validators.required],
    nDocument: ['', [Validators.required, Validators.minLength(6), Validators.maxLength(15), Validators.pattern('^[0-9]+$')]],
    nameUser: ['', [Validators.required, Validators.pattern('^[a-zA-ZáéíóúÁÉÍÓÚñÑ\\s]+$')]],
    lastName: ['', [Validators.required, Validators.pattern('^[a-zA-ZáéíóúÁÉÍÓÚñÑ\\s]+$')]],
    birthdate: ['', [Validators.required, minAgeValidator(13)]],
    email: ['', [Validators.required, Validators.pattern(/^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,10}$/)]],
    phoneNumber: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(15), Validators.pattern('^[0-9]+$')]],
    passwordUser: ['', [Validators.required, Validators.minLength(6)]],
    idRol: [3],
    gender: ['', Validators.required],
    urlImg: ['']
  });

  ngOnInit() {
    if (this.authService.isAuthenticated()) {
      this.router.navigate(['/dashboard']);
      return;
    }
    if (this.platformService.isInstalledApp) {
      this.router.navigate(['/login']);
      return;
    }

    if (this.platformService.isIOS) {
      this.mobileQrPlatform.set('IOS');
    }

    if (typeof window !== 'undefined') {
      window.addEventListener('beforeinstallprompt', (e: Event) => {
        e.preventDefault();
        this.deferredPwaPrompt = e;
        this.canInstallPwaDirect.set(true);
      });
    }

    this.generateDownloadQrCodes();

    // Fetch real machines for the carousel
    this.machineService.getAll().subscribe({
      next: (machines) => {
        if (machines && machines.length > 0) {
          this.featureData.machines.images = machines.map(m => m.urlImg || 'assets/images/machine_1.jpg');
          this.featureData.machines.names = machines.map(m => m.emName);
          this.featureData.machines.descriptions = machines.map(m => m.emDescription);
        }
      },
      error: (err) => console.error('Error fetching machines:', err)
    });

    // Fetch real trainers for the carousel
    this.classService.getInstructors().subscribe({
      next: (trainers) => {
        if (trainers && trainers.length > 0) {
          this.featureData.trainers.images = trainers.map((t, idx) => 
            t.urlImg || (idx % 2 === 0 ? 'assets/images/trainer_1.jpg' : 'assets/images/trainer_2.jpg')
          );
          this.featureData.trainers.names = trainers.map(t => 
            `${t.nameUser} ${t.lastName || ''}`.trim()
          );
          this.featureData.trainers.descriptions = trainers.map(t => 
            `Entrenador certificado Steel Body Gym • Especialista en acondicionamiento y fuerza • Contacto: ${t.email}`
          );
        }
      },
      error: (err) => console.error('Error fetching trainers:', err)
    });

    // Fetch real classes for the carousel
    this.classService.getCatalog().subscribe({
      next: (classes) => {
        if (classes && classes.length > 0) {
          this.featureData.classes.images = classes.map(c => this.resolveClassImage(c.className, c.urlImg));
          this.featureData.classes.names = classes.map(c => c.className);
          this.featureData.classes.descriptions = classes.map(c => 
            c.description || 'Sesión grupal dinámica con entrenadores certificados para todos los niveles.'
          );
        }
      },
      error: (err) => console.error('Error fetching classes:', err)
    });
  }

  resolveClassImage(className: string, urlImg?: string): string {
    if (urlImg && urlImg.trim().length > 0) {
      return urlImg.trim();
    }
    const lower = (className || '').toLowerCase();
    if (lower.includes('crossfit') || lower.includes('wod')) return 'https://images.unsplash.com/photo-1517838277536-f5f99be501cd?auto=format&fit=crop&w=800&q=80';
    if (lower.includes('yoga') || lower.includes('flow')) return 'https://images.unsplash.com/photo-1544367567-0f2fcb009e0b?auto=format&fit=crop&w=800&q=80';
    if (lower.includes('spinning') || lower.includes('ciclo') || lower.includes('bike')) return 'https://images.unsplash.com/photo-1534438327276-14e5300c3a48?auto=format&fit=crop&w=800&q=80';
    if (lower.includes('pilates') || lower.includes('core')) return 'https://images.unsplash.com/photo-1518611012118-696072aa579a?auto=format&fit=crop&w=800&q=80';
    if (lower.includes('zumba') || lower.includes('dance') || lower.includes('baile')) return 'https://images.unsplash.com/photo-1524594152303-9fd13543fe6e?auto=format&fit=crop&w=800&q=80';
    if (lower.includes('box') || lower.includes('combate') || lower.includes('fight')) return 'https://images.unsplash.com/photo-1549719386-74dfcbf7dbed?auto=format&fit=crop&w=800&q=80';
    if (lower.includes('trx') || lower.includes('suspensi')) return 'https://images.unsplash.com/photo-1571019614242-c5c5dee9f50b?auto=format&fit=crop&w=800&q=80';
    if (lower.includes('hiit') || lower.includes('tabata') || lower.includes('burn')) return 'https://images.unsplash.com/photo-1601422407692-ec4eeec1d9b3?auto=format&fit=crop&w=800&q=80';
    if (lower.includes('powerlifting') || lower.includes('fuerza') || lower.includes('pesa')) return 'https://images.unsplash.com/photo-1534367507873-d2d7e24c797f?auto=format&fit=crop&w=800&q=80';
    if (lower.includes('gap') || lower.includes('gluteo') || lower.includes('pierna')) return 'https://images.unsplash.com/photo-1574680096145-d05b474e2155?auto=format&fit=crop&w=800&q=80';
    if (lower.includes('calistenia') || lower.includes('anilla') || lower.includes('barra')) return 'https://images.unsplash.com/photo-1526506118085-60ce8714f8c5?auto=format&fit=crop&w=800&q=80';
    if (lower.includes('stretching') || lower.includes('movilidad') || lower.includes('estiramiento')) return 'https://images.unsplash.com/photo-1552196563-5523e7a0229c?auto=format&fit=crop&w=800&q=80';
    return 'assets/images/class_1.jpg';
  }

  async triggerPwaInstallPrompt() {
    if (!this.deferredPwaPrompt) return;
    this.deferredPwaPrompt.prompt();
    await this.deferredPwaPrompt.userChoice;
    this.deferredPwaPrompt = null;
    this.canInstallPwaDirect.set(false);
  }

  private async generateDownloadQrCodes() {
    try {
      const apkQr = await QRCode.toDataURL(this.apkDownloadUrl, {
        width: 240,
        margin: 2,
        color: { dark: '#0B0F19', light: '#FFFFFF' }
      });
      this.apkQrDataUrl.set(apkQr);

      const iosQr = await QRCode.toDataURL(this.pwaInstallUrl, {
        width: 240,
        margin: 2,
        color: { dark: '#0B0F19', light: '#FFFFFF' }
      });
      this.iosQrDataUrl.set(iosQr);
    } catch (err) {
      console.error('Error generating mobile download QR codes', err);
    }
  }

  openFeature(feature: 'machines' | 'trainers' | 'classes') {
    this.activeFeature.set(feature);
    this.currentCarouselIndex.set(0);
    this.showFeatureModal.set(true);
  }

  nextSlide() {
    const feature = this.activeFeature();
    if (!feature) return;
    const max = this.featureData[feature].images.length;
    if (max === 0) return;
    this.currentCarouselIndex.set((this.currentCarouselIndex() + 1) % max);
  }

  prevSlide() {
    const feature = this.activeFeature();
    if (!feature) return;
    const max = this.featureData[feature].images.length;
    if (max === 0) return;
    this.currentCarouselIndex.set((this.currentCarouselIndex() - 1 + max) % max);
  }

  handleImageError(event: any) {
    const feature = this.activeFeature();
    const fallback = feature === 'trainers' 
      ? 'assets/images/trainer_1.jpg' 
      : feature === 'classes' 
        ? 'assets/images/class_1.jpg' 
        : 'assets/images/machine_1.jpg';
    event.target.src = fallback;
  }

  openLoginModal(mode: 'login' | 'register' = 'login') {
    this.isLoginMode.set(mode === 'login');
    this.loginForm.reset();
    this.registerForm.reset({ idDocumentType: 1, idRol: 3, gender: '' });
    this.clearSelectedFile();
    this.errorMessage.set(null);
    this.showLoginModal.set(true);
  }

  closeLoginModal() {
    this.showLoginModal.set(false);
    this.clearSelectedFile();
  }

  toggleMode() {
    this.isLoginMode.set(!this.isLoginMode());
    this.errorMessage.set(null);
  }

  quickDemoLogin(username: string, password: string = '123456') {
    this.isLoginMode.set(true);
    this.loginForm.setValue({ username, password });
    this.onSubmit();
  }

  onLetterInput(event: any, controlName: string) {
    const input = event.target.value;
    const filtered = input.replace(/[^a-zA-ZáéíóúÁÉÍÓÚñÑ\s]/g, '');
    if (input !== filtered) {
      this.registerForm.get(controlName)?.setValue(filtered);
    }
  }

  onNumberInput(event: any, controlName: string) {
    const input = event.target.value;
    const filtered = input.replace(/[^0-9]/g, '');
    if (input !== filtered) {
      this.registerForm.get(controlName)?.setValue(filtered);
    }
  }

  onFileSelected(event: any) {
    const file = event.target.files[0];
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
    const fileInput = document.getElementById('landingUserImageFile') as HTMLInputElement;
    if (fileInput) {
      fileInput.value = '';
    }
  }

  onSubmit() {
    if (this.isLoginMode()) {
      if (this.loginForm.invalid) return;
      
      this.isLoading.set(true);
      this.errorMessage.set(null);
      
      this.authService.login(this.loginForm.getRawValue()).subscribe({
        next: () => {
          this.isLoading.set(false);
          this.closeLoginModal();
          this.router.navigate(['/dashboard']);
        },
        error: () => {
          this.errorMessage.set('Credenciales inválidas. Verifica tu documento/correo y contraseña.');
          this.isLoading.set(false);
        }
      });
    } else {
      if (this.registerForm.invalid) {
        this.registerForm.markAllAsTouched();
        this.errorMessage.set('Por favor completa todos los campos correctamente (mayor de 13 años).');
        return;
      }
      
      this.isLoading.set(true);
      this.errorMessage.set(null);

      const raw = this.registerForm.getRawValue();
      const payload = {
        ...raw,
        nDocument: raw.nDocument.trim(),
        nameUser: raw.nameUser.trim(),
        lastName: raw.lastName.trim(),
        email: raw.email.trim().toLowerCase(),
        phoneNumber: raw.phoneNumber.trim()
      };
      
      this.authService.register(payload, this.selectedFile).subscribe({
        next: () => {
          this.isLoading.set(false);
          this.isLoginMode.set(true);
          this.errorMessage.set('¡Registro exitoso! Ahora puedes iniciar sesión.');
          this.selectedFile = null;
          this.selectedFileName.set('');
        },
        error: (err) => {
          this.errorMessage.set(extractApiError(err, 'No se pudo completar el registro. Verifica tus datos.'));
          this.isLoading.set(false);
        }
      });
    }
  }
}
