import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { UserProfile } from '../models/user-profile.model';
import { environment } from '../../../environments/environment';

export interface TypeDocument {
  id: number;
  abbreviation: string;
  typeDocument: string;
}

export interface Rol {
  id: number;
  descriptionRol: string;
}

@Injectable({
  providedIn: 'root'
})
export class UserService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/user`;
  private apiUrl = environment.apiUrl;

  findAll(): Observable<UserProfile[]> {
    return this.http.get<UserProfile[]>(`${this.baseUrl}/findAll`);
  }

  findById(id: number): Observable<UserProfile> {
    return this.http.get<UserProfile>(`${this.baseUrl}/findById/${id}`);
  }

  save(userProfile: UserProfile, image: File | null = null): Observable<UserProfile> {
    const formData = new FormData();
    formData.append('user', JSON.stringify(userProfile));
    if (image) {
      formData.append('image', image);
    }
    return this.http.post<UserProfile>(`${this.baseUrl}/save`, formData);
  }

  update(id: number, userProfile: UserProfile, image: File | null = null): Observable<UserProfile> {
    const formData = new FormData();
    formData.append('user', JSON.stringify(userProfile));
    if (image) {
      formData.append('image', image);
    }
    return this.http.put<UserProfile>(`${this.baseUrl}/update/${id}`, formData);
  }

  deleteById(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/deleteById/${id}`);
  }

  getTypeDocuments(): Observable<TypeDocument[]> {
    return this.http.get<TypeDocument[]>(`${this.apiUrl}/typedocument/findAll`);
  }

  getRoles(): Observable<Rol[]> {
    return this.http.get<Rol[]>(`${this.apiUrl}/rol/findAll`);
  }
}
