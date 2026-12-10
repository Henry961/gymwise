import { Component, inject, signal, computed, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule, FormBuilder, FormGroup, ReactiveFormsModule, Validators, AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';
import { UserService, TypeDocument, Rol } from '../../core/services/user.service';
import { AuthService } from '../../core/services/auth.service';
import { DashboardService, ClientBiometrics, ClientActiveRoutine } from '../../core/services/dashboard.service';
import { QrAccessService } from '../../core/services/qr-access.service';
import { UserProfile } from '../../core/models/user-profile.model';

export function minAgeValidator(minAge: number): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    if (!control.value) {
      return null;
    }
    
    const birthDate = new Date(control.value);
    // Add timezone offset to avoid being off by one day
    const utcBirthDate = new Date(birthDate.getTime() + birthDate.getTimezoneOffset() * 60000);
    const today = new Date();
    
    let age = today.getFullYear() - utcBirthDate.getFullYear();
    const m = today.getMonth() - utcBirthDate.getMonth();
    
    if (m < 0 || (m === 0 && today.getDate() < utcBirthDate.getDate())) {
      age--;
    }
    
    if (age < minAge) {
      return { minAge: { requiredAge: minAge, actualAge: age } };
    }
    
    return null;
  };
}

@Component({
  selector: 'app-members',
  imports: [CommonModule, FormsModule, ReactiveFormsModule],
  templateUrl: './members.html',
  styleUrl: './members.scss'
})
export class Members implements OnInit {
  private userService = inject(UserService);
  private authService = inject(AuthService);
  private dashboardService = inject(DashboardService);
  readonly qrAccess = inject(QrAccessService);
  private fb = inject(FormBuilder);
  
  members = signal<UserProfile[]>([]);
  documentTypes = signal<TypeDocument[]>([]);
  roles = signal<Rol[]>([]);
  loading = signal<boolean>(true);
  isAdmin = signal<boolean>(false);
  isTrainer = signal<boolean>(false);

  // Biometrics & AI Routine Modal State (Admin & Trainer)
  showBiometricsModal = signal<boolean>(false);
  selectedMemberForBio = signal<UserProfile | null>(null);
  loadingBio = signal<boolean>(false);
  savingBio = signal<boolean>(false);
  generatingAi = signal<boolean>(false);
  memberRoutine = signal<ClientActiveRoutine | null>(null);
  bioFeedback = signal<string>('');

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

  // Search & Filter
  memberSearch = signal<string>('');
  roleFilter = signal<string>('ALL');

  filteredMembers = computed(() => {
    let list = this.members();
    const query = this.memberSearch().toLowerCase().trim();
    const role = this.roleFilter();

    if (role !== 'ALL') {
      const roleId = Number(role);
      list = list.filter(m => Number(m.idRol) === roleId);
    }

    if (query) {
      list = list.filter(m => {
        const fullName = `${m.nameUser || ''} ${m.lastName || ''}`.toLowerCase();
        const email = (m.email || '').toLowerCase();
        const doc = (m.nDocument || '').toLowerCase();
        const phone = (m.phoneNumber || '').toLowerCase();
        return fullName.includes(query) || 
               email.includes(query) || 
               doc.includes(query) || 
               phone.includes(query);
      });
    }

    return list;
  });

  // Role and total member counts for the 4 filters
  roleCounts = computed(() => {
    const list = this.members();
    return {
      total: list.length,
      clients: list.filter(m => Number(m.idRol) === 3).length,
      trainers: list.filter(m => Number(m.idRol) === 2).length,
      admins: list.filter(m => Number(m.idRol) === 1).length
    };
  });

  activeRoleLabel = computed(() => {
    switch (this.roleFilter()) {
      case '3': return 'Clientes';
      case '2': return 'Entrenadores';
      case '1': return 'Administradores';
      default: return 'Todos los socios';
    }
  });
  
  // Modal State
  showModal = signal<boolean>(false);
  isEditing = signal<boolean>(false);
  currentMemberId = signal<number | null>(null);

  selectedFile: File | null = null;
  selectedFileName = signal<string>('');
  showPassword = signal<boolean>(false);

  showImageModal = signal<boolean>(false);
  currentImageUrl = signal<string>('');
  
  memberForm: FormGroup = this.fb.group({
    idDocumentType: [1, Validators.required],
    nDocument: ['', [Validators.required, Validators.minLength(6), Validators.maxLength(15), Validators.pattern(/^[0-9]+$/)]],
    nameUser: ['', [Validators.required, Validators.pattern(/^[a-zA-ZáéíóúÁÉÍÓÚñÑ\s]+$/)]],
    lastName: ['', [Validators.required, Validators.pattern(/^[a-zA-ZáéíóúÁÉÍÓÚñÑ\s]+$/)]],
    birthdate: ['', [Validators.required, minAgeValidator(13)]],
    email: ['', [Validators.required, Validators.pattern(/^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,10}$/)]],
    phoneNumber: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(15), Validators.pattern(/^[0-9]+$/)]],
    passwordUser: ['', [Validators.required, Validators.minLength(6)]],
    idRol: [3, Validators.required],
    gender: ['', Validators.required],
    urlImg: ['']
  });

  ngOnInit() {
    const role = this.authService.getUserRole();
    this.isAdmin.set(role === 1);
    this.isTrainer.set(role === 2);
    this.loadMembers();
    this.loadMasterData();
  }

  openBiometricsDrawer(member: UserProfile) {
    if (!member.idUser) return;
    this.selectedMemberForBio.set(member);
    this.bioFeedback.set('');
    this.memberRoutine.set(null);
    this.loadingBio.set(true);
    this.showBiometricsModal.set(true);

    this.dashboardService.getUserBiometrics(member.idUser).subscribe({
      next: (res) => {
        this.loadingBio.set(false);
        const b = res.biometrics;
        if (b) {
          this.bioForm = {
            weight: b.weight ?? 70,
            height: b.height ?? 1.72,
            waist: b.waist ?? 80,
            chest: b.chest ?? 96,
            leftArm: b.leftArm ?? 34,
            hip: b.hip ?? 95,
            leftThigh: b.leftThigh ?? 54,
            goal: b.goal || 'Hipertrofia y Recomposición Corporal',
            limitations: b.limitations || 'Ninguna lesión ni limitación médica reportada',
            dietaryRestrictions: b.dietaryRestrictions || 'Alta en proteína magra'
          };
        }
        if (res.activeRoutine) {
          this.memberRoutine.set(res.activeRoutine);
        }
      },
      error: () => {
        this.loadingBio.set(false);
      }
    });
  }

  closeBiometricsDrawer() {
    this.showBiometricsModal.set(false);
    this.selectedMemberForBio.set(null);
    this.bioFeedback.set('');
  }

  saveMemberBiometrics(generateRoutine: boolean) {
    const member = this.selectedMemberForBio();
    if (!member || !member.idUser) return;

    if (generateRoutine) {
      this.generatingAi.set(true);
    } else {
      this.savingBio.set(true);
    }
    this.bioFeedback.set('');

    this.dashboardService.saveUserBiometrics(member.idUser, {
      ...this.bioForm,
      generateRoutine
    }).subscribe({
      next: (res) => {
        this.savingBio.set(false);
        this.generatingAi.set(false);
        this.bioFeedback.set(res.message || 'Ficha biométrica guardada exitosamente.');
        if (res.activeRoutine) {
          this.memberRoutine.set(res.activeRoutine);
        }
      },
      error: (err) => {
        this.savingBio.set(false);
        this.generatingAi.set(false);
        this.bioFeedback.set(err.error?.message || 'Error al guardar las medidas.');
      }
    });
  }

  quickMemberCheckIn(member: UserProfile) {
    const identifier = member.nDocument || member.email;
    if (!identifier) return;
    this.dashboardService.registerCheckIn(identifier).subscribe({
      next: (res) => {
        alert(res.message || `¡Check-in registrado para ${member.nameUser}!`);
      },
      error: (err) => {
        alert(err.error?.message || 'No se pudo registrar el check-in.');
      }
    });
  }

  loadMasterData() {
    this.userService.getTypeDocuments().subscribe({
      next: (data) => this.documentTypes.set(data),
      error: (err) => console.error('Error fetching document types', err)
    });
    
    if (this.isAdmin()) {
      this.userService.getRoles().subscribe({
        next: (data) => this.roles.set(data),
        error: (err) => console.error('Error fetching roles', err)
      });
    }
  }

  loadMembers() {
    this.loading.set(true);
    this.userService.findAll().subscribe({
      next: (data) => {
        this.members.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        console.error('Error fetching members', err);
        this.loading.set(false);
      }
    });
  }

  openModal(member?: UserProfile) {
    this.showModal.set(true);
    this.selectedFile = null;
    this.selectedFileName.set('');
    if (member) {
      this.isEditing.set(true);
      this.currentMemberId.set(member.idUser!);
      this.memberForm.patchValue({
        ...member,
        gender: this.formatGender(member.gender),
        passwordUser: '' 
      });
      this.memberForm.get('passwordUser')?.clearValidators();
      this.memberForm.get('passwordUser')?.updateValueAndValidity();
    } else {
      this.isEditing.set(false);
      this.currentMemberId.set(null);
      this.memberForm.reset({ idDocumentType: 1, idRol: 3, gender: '' });
      this.memberForm.get('passwordUser')?.setValidators([Validators.required, Validators.minLength(6)]);
      this.memberForm.get('passwordUser')?.updateValueAndValidity();
    }
  }

  togglePassword() {
    this.showPassword.set(!this.showPassword());
  }

  onNumberInput(event: Event, controlName: string) {
    const input = event.target as HTMLInputElement;
    const cleanValue = input.value.replace(/[^0-9]/g, '');
    if (input.value !== cleanValue) {
      this.memberForm.get(controlName)?.setValue(cleanValue, { emitEvent: false });
      input.value = cleanValue;
    }
  }

  onLetterInput(event: Event, controlName: string) {
    const input = event.target as HTMLInputElement;
    const cleanValue = input.value.replace(/[^a-zA-ZáéíóúÁÉÍÓÚñÑ\s]/g, '');
    if (input.value !== cleanValue) {
      this.memberForm.get(controlName)?.setValue(cleanValue, { emitEvent: false });
      input.value = cleanValue;
    }
  }

  formatGender(gender: string | null | undefined): string {
    if (!gender) return '';
    const clean = gender.trim().toUpperCase();
    if (clean === 'M' || clean === 'MASCULINO' || clean === 'MALE') return 'Masculino';
    if (clean === 'F' || clean === 'FEMENINO' || clean === 'FEMALE') return 'Femenino';
    return gender.trim();
  }

  getRoleName(idRol: number | undefined): string {
    if (!idRol) return 'Socio';
    if (idRol === 1) return 'Administrador';
    if (idRol === 2) return 'Entrenador';
    if (idRol === 3) return 'Cliente / Socio';
    const role = this.roles().find(r => r.id === idRol);
    return role ? role.descriptionRol : 'Socio';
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
    const fileInput = document.getElementById('memberImageFile') as HTMLInputElement;
    if (fileInput) {
      fileInput.value = '';
    }
  }

  closeModal() {
    this.showModal.set(false);
    this.showPassword.set(false);
    this.clearSelectedFile();
  }

  viewImage(url: string | undefined | null) {
    if (url) {
      this.currentImageUrl.set(url);
      this.showImageModal.set(true);
    }
  }

  closeImageModal() {
    this.showImageModal.set(false);
    this.currentImageUrl.set('');
  }

  errorMessage = signal<string>('');

  saveMember() {
    if (this.memberForm.invalid) return;
    this.errorMessage.set('');

    const formValue = this.memberForm.value;
    
    if (this.isEditing() && this.currentMemberId()) {
      if (!formValue.passwordUser) {
        delete formValue.passwordUser;
      }
      this.userService.update(this.currentMemberId()!, formValue as UserProfile, this.selectedFile).subscribe({
        next: () => {
          this.loadMembers();
          this.closeModal();
        },
        error: (err) => {
          console.error('Error updating member', err);
          let msg = 'Ocurrió un error al actualizar el miembro.';
          if (err.error?.errors && Array.isArray(err.error.errors)) {
            msg = err.error.errors.map((e: any) => e.defaultMessage).join(', ');
          } else if (err.error?.message) {
            msg = err.error.message;
          } else if (typeof err.error === 'string') {
            msg = err.error;
          }
          this.errorMessage.set(msg);
        }
      });
    } else {
      this.userService.save(formValue as UserProfile, this.selectedFile).subscribe({
        next: () => {
          this.loadMembers();
          this.closeModal();
        },
        error: (err) => {
          console.error('Error saving member', err);
          let msg = 'Ocurrió un error al guardar el miembro.';
          if (err.error?.errors && Array.isArray(err.error.errors)) {
            msg = err.error.errors.map((e: any) => e.defaultMessage).join(', ');
          } else if (err.error?.message) {
            msg = err.error.message;
          } else if (typeof err.error === 'string') {
            msg = err.error;
          }
          this.errorMessage.set(msg);
        }
      });
    }
  }

  deleteMember(id: number | undefined) {
    if (!id) return;
    if (confirm('¿Estás seguro de que deseas eliminar este socio del sistema?')) {
      this.userService.deleteById(id).subscribe({
        next: () => this.loadMembers(),
        error: (err) => {
          console.error('Error deleting member', err);
          alert(err.error?.error || 'Error al intentar eliminar el registro.');
        }
      });
    }
  }
}
