export interface GymClass {
  id?: number;
  className: string;
  description: string;
  urlImg?: string;
}

export interface ClassSchedule {
  id?: number;
  classId: number;
  className?: string;
  instructorId?: number;
  instructorName?: string;
  instructorImg?: string;
  startTime: string; // ISO string e.g. "2026-10-16T08:00:00"
  endTime: string;
  room: string;
  maxCapacity: number;
  enrolledCount?: number;
}

export interface ClassEnrollment {
  id?: number;
  scheduleId: number;
  userId: number;
  userName?: string;
  userEmail?: string;
  userImg?: string;
  enrollmentDate?: string;
  attended?: boolean;
}

export interface UserProfileSimple {
  idUser: number;
  nameUser: string;
  lastName: string;
  email: string;
  urlImg?: string;
  idRol?: number;
}
