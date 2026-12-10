import { Component, inject, signal, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { CommonModule } from '@angular/common';
import { AuthService } from '../../../core/services/auth.service';
import { PlatformService } from '../../../core/services/platform.service';
import { extractApiError } from '../../../core/utils/validation.utils';
import { minAgeValidator } from '../../landing/landing';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterModule],
  templateUrl: './login.html',
  styleUrl: './login.scss'
})
export class Login implements OnInit {
  private fb = inject(FormBuilder);
  private authService = inject(AuthService);
  private router = inject(Router);
  readonly platformService = inject(PlatformService);

  isLoginMode = signal<boolean>(true);
  isLoading = signal<boolean>(false);
  errorMessage = signal<string | null>(null);
  successMessage = signal<string | null>(null);
  showPassword = signal<boolean>(false);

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
    }
  }

  setMode(loginMode: boolean) {
    this.isLoginMode.set(loginMode);
    this.errorMessage.set(null);
    this.successMessage.set(null);
  }

  togglePasswordVisibility() {
    this.showPassword.update((val) => !val);
  }

  quickDemoLogin(username: string, password: string = '123456') {
    this.isLoginMode.set(true);
    this.loginForm.setValue({ username, password });
    this.onSubmit();
  }

  onSubmit() {
    if (this.isLoginMode()) {
      if (this.loginForm.invalid) return;
      this.isLoading.set(true);
      this.errorMessage.set(null);
      this.successMessage.set(null);

      this.authService.login(this.loginForm.getRawValue()).subscribe({
        next: () => {
          this.isLoading.set(false);
          this.router.navigate(['/dashboard']);
        },
        error: () => {
          this.errorMessage.set('Credenciales inválidas. Por favor verifica tu correo o documento.');
          this.isLoading.set(false);
        }
      });
    } else {
      if (this.registerForm.invalid) {
        this.registerForm.markAllAsTouched();
        this.errorMessage.set('Completa todos los campos requeridos (mayor de 13 años y datos válidos).');
        return;
      }
      this.isLoading.set(true);
      this.errorMessage.set(null);
      this.successMessage.set(null);

      const raw = this.registerForm.getRawValue();
      const payload = {
        ...raw,
        nDocument: raw.nDocument.trim(),
        nameUser: raw.nameUser.trim(),
        lastName: raw.lastName.trim(),
        email: raw.email.trim().toLowerCase(),
        phoneNumber: raw.phoneNumber.trim()
      };

      this.authService.register(payload, null).subscribe({
        next: () => {
          this.isLoading.set(false);
          this.isLoginMode.set(true);
          this.successMessage.set('¡Cuenta creada con éxito! Ahora inicia sesión.');
        },
        error: (err) => {
          this.errorMessage.set(extractApiError(err, 'No se pudo registrar. Verifica que documento, correo o celular no existan.'));
          this.isLoading.set(false);
        }
      });
    }
  }
}
