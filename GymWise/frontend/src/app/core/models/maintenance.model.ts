export interface MachineMaintenance {
  id?: number;
  machineId: number;
  issueDescription: string;
  priority: 'HIGH' | 'MEDIUM' | 'LOW' | string;
  status: 'REPORTED' | 'IN_PROGRESS' | 'RESOLVED' | string;
  reportedAt?: string;
  resolvedAt?: string;
}

