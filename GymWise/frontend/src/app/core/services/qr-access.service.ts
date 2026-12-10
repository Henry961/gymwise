import { Injectable, signal } from '@angular/core';

export type QrModalTab = 'SCAN' | 'CARD' | 'SEDE';

@Injectable({
  providedIn: 'root'
})
export class QrAccessService {
  readonly isOpen = signal<boolean>(false);
  readonly activeTab = signal<QrModalTab>('SCAN');
  readonly checkInTick = signal<number>(0);

  open(tab: QrModalTab = 'SCAN'): void {
    this.activeTab.set(tab);
    this.isOpen.set(true);
  }

  close(): void {
    this.isOpen.set(false);
  }

  notifyCheckInCompleted(): void {
    this.checkInTick.update(v => v + 1);
  }
}
