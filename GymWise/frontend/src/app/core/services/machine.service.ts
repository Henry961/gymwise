import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { ExerciseMachine } from '../models/machine.model';
import { environment } from '../../../environments/environment';

@Injectable({
  providedIn: 'root'
})
export class MachineService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/exercisemachine`;

  getAll(): Observable<ExerciseMachine[]> {
    return this.http.get<ExerciseMachine[]>(`${this.baseUrl}/findAll`);
  }

  getById(id: number): Observable<ExerciseMachine> {
    return this.http.get<ExerciseMachine>(`${this.baseUrl}/findById/${id}`);
  }

  create(machine: ExerciseMachine, image?: File | null, video?: File | null): Observable<ExerciseMachine> {
    const formData = new FormData();
    formData.append('machine', JSON.stringify(machine));
    if (image) {
      formData.append('image', image);
    }
    if (video) {
      formData.append('video', video);
    }
    return this.http.post<ExerciseMachine>(`${this.baseUrl}/save`, formData);
  }

  updateWithFiles(machine: ExerciseMachine, image?: File | null, video?: File | null): Observable<ExerciseMachine> {
    const formData = new FormData();
    formData.append('machine', JSON.stringify(machine));
    if (image) {
      formData.append('image', image);
    }
    if (video) {
      formData.append('video', video);
    }
    return this.http.post<ExerciseMachine>(`${this.baseUrl}/save`, formData);
  }

  updateWithImage(machine: ExerciseMachine, image: File, video?: File | null): Observable<ExerciseMachine> {
    return this.updateWithFiles(machine, image, video);
  }

  updateWithoutImage(id: number, machine: ExerciseMachine): Observable<ExerciseMachine> {
    return this.http.put<ExerciseMachine>(`${this.baseUrl}/update/${id}`, machine);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/deleteById/${id}`);
  }
}
