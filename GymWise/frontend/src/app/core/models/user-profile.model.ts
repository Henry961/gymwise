export interface UserProfile {
  idUser?: number;
  idDocumentType: number;
  nDocument: string;
  nameUser: string;
  lastName: string;
  birthdate?: string; // LocalDate translates to string in ISO format 'YYYY-MM-DD'
  email: string;
  phoneNumber: string;
  passwordUser?: string; // Usually you don't return passwords to the frontend, but matching the model
  idRol: number;
  urlImg?: string;
  gender: string;
}
