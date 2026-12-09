import { Component, inject, signal, computed, OnInit, ViewChild, ElementRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, FormsModule, Validators } from '@angular/forms';
import { ExerciseService } from '../../core/services/exercise.service';
import { Exercise } from '../../core/models/exercise.model';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-exercises',
  imports: [CommonModule, ReactiveFormsModule, FormsModule],
  templateUrl: './exercises.html',
  styleUrl: './exercises.scss'
})
export class Exercises implements OnInit {
  private exerciseService = inject(ExerciseService);
  private authService = inject(AuthService);
  private fb = inject(FormBuilder);
  
  exercises = signal<Exercise[]>([]);
  loading = signal<boolean>(true);
  isAdmin = signal<boolean>(false);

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
  
  // Modal State
  showModal = signal<boolean>(false);
  isEditing = signal<boolean>(false);
  currentExerciseId = signal<number | null>(null);
  selectedImageFile: File | null = null;
  selectedVideoFile: File | null = null;
  selectedImageFileName = signal<string>('');
  selectedVideoFileName = signal<string>('');
  errorMessage = signal<string>('');
  
  // Video Player Modal State
  showVideoModal = signal<boolean>(false);
  currentVideoUrl = signal<string>('');

  // Image Modal State
  showImageModal = signal<boolean>(false);
  currentImageUrl = signal<string>('');
  
  @ViewChild('imageInput') imageInput!: ElementRef;
  @ViewChild('videoInput') videoInput!: ElementRef;

  exerciseForm: FormGroup = this.fb.group({
    name: ['', [Validators.required]],
    targetMuscle: ['Hombros', [Validators.required]],
    description: ['', [Validators.required]]
  });

  // Computed filtered exercises
  filteredExercises = computed(() => {
    let list = this.exercises();
    const muscle = this.selectedMuscle();
    const query = this.searchQuery().trim().toLowerCase();

    if (muscle !== 'ALL') {
      list = list.filter(e => (e.targetMuscle || '').toLowerCase() === muscle.toLowerCase());
    }

    if (query) {
      list = list.filter(e =>
        (e.name || '').toLowerCase().includes(query) ||
        (e.description || '').toLowerCase().includes(query) ||
        (e.targetMuscle || '').toLowerCase().includes(query)
      );
    }

    return list;
  });

  // Computed counts for header and chips
  muscleCounts = computed(() => {
    const list = this.exercises();
    const counts: Record<string, number> = {
      total: list.length
    };
    for (const group of this.muscleGroups) {
      counts[group] = list.filter(e => (e.targetMuscle || '').toLowerCase() === group.toLowerCase()).length;
    }
    return counts;
  });

  ngOnInit(): void {
    const role = this.authService.getUserRole();
    this.isAdmin.set(role === 1);
    this.loadExercises();
  }

  loadExercises() {
    this.loading.set(true);
    this.exerciseService.getAll().subscribe({
      next: (data) => {
        this.exercises.set(data || []);
        this.loading.set(false);
      },
      error: (err) => {
        console.error('Error loading exercises', err);
        this.loading.set(false);
      }
    });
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

  openModal(exercise?: Exercise) {
    this.errorMessage.set('');
    this.selectedImageFile = null;
    this.selectedVideoFile = null;
    if (exercise) {
      this.isEditing.set(true);
      this.currentExerciseId.set(exercise.id || null);
      this.exerciseForm.patchValue({
        name: exercise.name,
        targetMuscle: exercise.targetMuscle || 'Hombros',
        description: exercise.description
      });
    } else {
      this.isEditing.set(false);
      this.currentExerciseId.set(null);
      this.exerciseForm.reset({
        name: '',
        targetMuscle: 'Hombros',
        description: ''
      });
    }
    this.showModal.set(true);
  }

  closeModal() {
    this.showModal.set(false);
    this.exerciseForm.reset({
      name: '',
      targetMuscle: 'Hombros',
      description: ''
    });
    this.selectedImageFile = null;
    this.selectedVideoFile = null;
    this.selectedImageFileName.set('');
    this.selectedVideoFileName.set('');
    if (this.imageInput?.nativeElement) {
      this.imageInput.nativeElement.value = '';
    }
    if (this.videoInput?.nativeElement) {
      this.videoInput.nativeElement.value = '';
    }
  }

  onImageSelected(event: any) {
    const file: File = event.target.files[0];
    if (file) {
      this.selectedImageFile = file;
      this.selectedImageFileName.set(file.name);
    } else {
      this.selectedImageFile = null;
      this.selectedImageFileName.set('');
    }
  }

  clearSelectedImage(event?: Event) {
    if (event) {
      event.preventDefault();
      event.stopPropagation();
    }
    this.selectedImageFile = null;
    this.selectedImageFileName.set('');
    if (this.imageInput?.nativeElement) {
      this.imageInput.nativeElement.value = '';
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

  saveExercise() {
    if (this.exerciseForm.invalid) {
      this.exerciseForm.markAllAsTouched();
      return;
    }

    const formValue = this.exerciseForm.value;

    const exerciseData: Exercise = {
      name: formValue.name,
      targetMuscle: formValue.targetMuscle,
      description: formValue.description
    };

    if (this.isEditing()) {
      exerciseData.id = this.currentExerciseId()!;
      exerciseData.urlImg = this.exercises().find(e => e.id === this.currentExerciseId())?.urlImg;
      exerciseData.urlVideo = this.exercises().find(e => e.id === this.currentExerciseId())?.urlVideo;

      if (this.selectedImageFile || this.selectedVideoFile) {
        this.exerciseService.updateWithFiles(exerciseData, this.selectedImageFile, this.selectedVideoFile).subscribe({
          next: () => {
            this.loadExercises();
            this.closeModal();
          },
          error: this.handleError.bind(this)
        });
      } else {
        this.exerciseService.updateWithoutImage(exerciseData.id, exerciseData).subscribe({
          next: () => {
            this.loadExercises();
            this.closeModal();
          },
          error: this.handleError.bind(this)
        });
      }
    } else {
      this.exerciseService.create(exerciseData, this.selectedImageFile, this.selectedVideoFile).subscribe({
        next: () => {
          this.loadExercises();
          this.closeModal();
        },
        error: this.handleError.bind(this)
      });
    }
  }

  deleteExercise(id: number | undefined) {
    if (!id) return;
    if (confirm('¿Estás seguro de que deseas eliminar este ejercicio?')) {
      this.exerciseService.delete(id).subscribe({
        next: () => {
          this.loadExercises();
        },
        error: (err) => {
          console.error('Error deleting exercise', err);
          alert('No se pudo eliminar el ejercicio.');
        }
      });
    }
  }

  private handleError(err: any) {
    console.error('Error saving exercise', err);
    let msg = 'Ocurrió un error al guardar el ejercicio.';
    if (err.error?.message) {
      msg = err.error.message;
    } else if (typeof err.error === 'string') {
      msg = err.error;
    }
    this.errorMessage.set(msg);
  }
}
