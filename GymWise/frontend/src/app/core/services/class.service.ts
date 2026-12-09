import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { GymClass, ClassSchedule, ClassEnrollment, UserProfileSimple } from '../models/gym-class.model';

@Injectable({
  providedIn: 'root'
})
export class ClassService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiUrl}/classes`;

  // Catalog
  getCatalog(): Observable<GymClass[]> {
    return this.http.get<GymClass[]>(`${this.baseUrl}/catalog`);
  }

  saveCatalog(gymClass: GymClass, image?: File): Observable<GymClass> {
    if (image) {
      const formData = new FormData();
      formData.append('gymClass', JSON.stringify(gymClass));
      formData.append('image', image);
      return this.http.post<GymClass>(`${this.baseUrl}/catalog`, formData);
    }
    return this.http.post<GymClass>(`${this.baseUrl}/catalog`, gymClass);
  }

  deleteCatalog(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/catalog/${id}`);
  }

  // Schedules
  getSchedules(): Observable<ClassSchedule[]> {
    return this.http.get<ClassSchedule[]>(`${this.baseUrl}/schedules`);
  }

  getScheduleById(id: number): Observable<ClassSchedule> {
    return this.http.get<ClassSchedule>(`${this.baseUrl}/schedules/${id}`);
  }

  createSchedule(schedule: ClassSchedule): Observable<ClassSchedule> {
    return this.http.post<ClassSchedule>(`${this.baseUrl}/schedules`, schedule);
  }

  updateSchedule(id: number, schedule: ClassSchedule): Observable<ClassSchedule> {
    return this.http.put<ClassSchedule>(`${this.baseUrl}/schedules/${id}`, schedule);
  }

  deleteSchedule(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/schedules/${id}`);
  }

  // Enrollments & Attendance
  getEnrollments(scheduleId: number): Observable<ClassEnrollment[]> {
    return this.http.get<ClassEnrollment[]>(`${this.baseUrl}/schedules/${scheduleId}/enrollments`);
  }

  enrollUser(scheduleId: number, userId?: number): Observable<ClassEnrollment> {
    const body = userId ? { userId } : {};
    return this.http.post<ClassEnrollment>(`${this.baseUrl}/schedules/${scheduleId}/enroll`, body);
  }

  unenroll(enrollmentId: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/enrollments/${enrollmentId}`);
  }

  toggleAttendance(enrollmentId: number): Observable<ClassEnrollment> {
    return this.http.put<ClassEnrollment>(`${this.baseUrl}/enrollments/${enrollmentId}/attendance`, {});
  }

  // Users
  getInstructors(): Observable<UserProfileSimple[]> {
    return this.http.get<UserProfileSimple[]>(`${this.baseUrl}/instructors`);
  }

  getClients(): Observable<UserProfileSimple[]> {
    return this.http.get<UserProfileSimple[]>(`${this.baseUrl}/clients`);
  }
}
