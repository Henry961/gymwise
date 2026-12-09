import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Exercise } from '../models/exercise.model';
import { environment } from '../../../environments/environment';

@Injectable({
  providedIn: 'root'
})
export class ExerciseService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/exercise`;

  getAll(): Observable<Exercise[]> {
    return this.http.get<Exercise[]>(`${this.baseUrl}/findAll`);
  }

  getById(id: number): Observable<Exercise> {
    return this.http.get<Exercise>(`${this.baseUrl}/findById/${id}`);
  }

  create(exercise: Exercise, image?: File | null, video?: File | null): Observable<Exercise> {
    const formData = new FormData();
    formData.append('exercise', JSON.stringify(exercise));
    if (image) {
      formData.append('image', image);
    }
    if (video) {
      formData.append('video', video);
    }
    return this.http.post<Exercise>(`${this.baseUrl}/save`, formData);
  }

  updateWithFiles(exercise: Exercise, image?: File | null, video?: File | null): Observable<Exercise> {
    const formData = new FormData();
    formData.append('exercise', JSON.stringify(exercise));
    if (image) {
      formData.append('image', image);
    }
    if (video) {
      formData.append('video', video);
    }
    return this.http.post<Exercise>(`${this.baseUrl}/save`, formData);
  }

  updateWithoutImage(id: number, exercise: Exercise): Observable<Exercise> {
    return this.http.put<Exercise>(`${this.baseUrl}/update/${id}`, exercise);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/deleteById/${id}`);
  }
}
