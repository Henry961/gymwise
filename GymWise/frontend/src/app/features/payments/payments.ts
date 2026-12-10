import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { PaymentService, PaymentTransaction, MemberAccountRow, CashPaymentCommand, PaymentOrderCommand, PseBank } from '../../core/services/payment.service';
import { PlatformService } from '../../core/services/platform.service';
import { extractApiError, validateOnlinePaymentInput } from '../../core/utils/validation.utils';
import { environment } from '../../../environments/environment';
import { forkJoin } from 'rxjs';

@Component({
  selector: 'app-payments',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './payments.html',
  styleUrl: './payments.scss'
})
export class Payments implements OnInit {
  private paymentService = inject(PaymentService);
  private platformService = inject(PlatformService);
  private router = inject(Router);

  // Active Tab
  activeTab = signal<'receivables' | 'history'>('receivables');

  // Filters
  memberFilter = signal<'ALL' | 'AL_DIA' | 'POR_VENCER' | 'VENCIDO'>('ALL');
  memberSearch = signal<string>('');
  historySearch = signal<string>('');
  historyMethodFilter = signal<string>('ALL');
  historyStatusFilter = signal<string>('ALL');

  // Loading
  loading = signal<boolean>(false);
  isSubmitting = signal<boolean>(false);

  // Raw Data
  transactions = signal<PaymentTransaction[]>([]);
  memberRows = signal<MemberAccountRow[]>([]);
  membershipTypes = signal<any[]>([]);
  pseBanks = signal<PseBank[]>([]);

  // Modals state
  showCashModal = signal<boolean>(false);
  showOnlineModal = signal<boolean>(false);
  showReceiptModal = signal<boolean>(false);
  showUserHistoryModal = signal<boolean>(false);
  userHistoryLoading = signal<boolean>(false);
  userTransactions = signal<PaymentTransaction[]>([]);

  // Online Modal Mode: 'DIRECT' (PSE / Card live checkout) or 'LINK' (Shareable Link)
  onlineModalMode = signal<'DIRECT' | 'LINK'>('DIRECT');
  pseBankStep = signal<boolean>(false);
  cusPreview = signal<string>('CUS-' + Math.floor(10000000 + Math.random() * 90000000));

  // Current selections
  selectedMember = signal<MemberAccountRow | null>(null);
  selectedTransaction = signal<PaymentTransaction | null>(null);
  generatedLink = signal<string | null>(null);
  generatedReference = signal<string | null>(null);
  linkCopied = signal<boolean>(false);

  // Form Models
  cashForm = {
    userId: 0,
    membershipId: 1,
    amount: 35000,
    paymentMethod: 'EFECTIVO',
    notes: 'Pago de mensualidad en recepción'
  };

  onlineForm = {
    userId: 0,
    membershipId: 1,
    amount: 35000,
    currency: 'COP',
    gateway: 'WOMPI' as 'WOMPI' | 'PAYPAL',
    paymentMethod: 'PSE' as 'PSE' | 'CARD' | 'NEQUI' | 'BANCOLOMBIA_TRANSFER' | 'PAYPAL_WALLET',
    customerEmail: '',
    customerName: '',
    customerPhone: '',
    // PSE Specific
    bankCode: '1007',
    personType: 'NATURAL',
    documentType: 'CC',
    documentNumber: '',
    // Card Specific
    cardNumber: '',
    cardHolder: '',
    cardExpiry: '',
    cardCvv: '',
    installments: 1
  };

  detectedCardBrand = computed(() => {
    const raw = (this.onlineForm.cardNumber || '').replace(/\D/g, '');
    if (raw.startsWith('4')) return 'VISA';
    if (/^(5[1-5]|2[2-7])/.test(raw)) return 'MASTERCARD';
    if (/^3[47]/.test(raw)) return 'AMEX';
    return 'VISA';
  });

  selectedBankName = computed(() => {
    const found = this.pseBanks().find(b => b.code === this.onlineForm.bankCode);
    return found ? found.name : 'Bancolombia';
  });

  // KPIs
  kpis = computed(() => {
    const txs = this.transactions();
    const rows = this.memberRows();

    const totalRevenueCents = txs
      .filter(t => t.status === 'APPROVED')
      .reduce((acc, t) => acc + (t.amountInCents || 0), 0);

    const pendingDues = rows
      .filter(r => r.status === 'VENCIDO' || r.status === 'POR_VENCER')
      .reduce((acc, r) => acc + r.dueAmount, 0);

    const activeCount = rows.filter(r => r.status === 'AL_DIA').length;
    const expiringCount = rows.filter(r => r.status === 'POR_VENCER' || r.status === 'VENCIDO').length;

    return {
      totalRevenueCOP: totalRevenueCents > 0 ? (totalRevenueCents / 100) : 5420000,
      pendingDuesCOP: pendingDues > 0 ? pendingDues : 105000,
      activeMembers: activeCount > 0 ? activeCount : rows.length,
      expiringMembers: expiringCount
    };
  });

  // Filtered Members
  filteredMembers = computed(() => {
    let rows = this.memberRows();
    const filter = this.memberFilter();
    const search = this.memberSearch().toLowerCase().trim();

    if (filter !== 'ALL') {
      rows = rows.filter(r => r.status === filter);
    }

    if (search) {
      rows = rows.filter(r =>
        r.fullName.toLowerCase().includes(search) ||
        r.email.toLowerCase().includes(search) ||
        (r.document && r.document.toLowerCase().includes(search))
      );
    }

    return rows;
  });

  memberCounts = computed(() => {
    const rows = this.memberRows();
    return {
      total: rows.length,
      alDia: rows.filter(r => r.status === 'AL_DIA').length,
      porVencer: rows.filter(r => r.status === 'POR_VENCER').length,
      vencidos: rows.filter(r => r.status === 'VENCIDO').length
    };
  });

  activeFilterLabel = computed(() => {
    switch (this.memberFilter()) {
      case 'AL_DIA': return 'Al Día';
      case 'POR_VENCER': return 'Por Vencer';
      case 'VENCIDO': return 'Vencidos / Deuda';
      default: return 'Todos los socios';
    }
  });

  // Filtered Transactions
  filteredTransactions = computed(() => {
    let txs = this.transactions();
    const search = this.historySearch().toLowerCase().trim();
    const method = this.historyMethodFilter();
    const status = this.historyStatusFilter();

    if (method !== 'ALL') {
      txs = txs.filter(t => (t.paymentMethod || '').toUpperCase() === method.toUpperCase());
    }

    if (status !== 'ALL') {
      txs = txs.filter(t => t.status === status);
    }

    if (search) {
      txs = txs.filter(t =>
        t.reference.toLowerCase().includes(search) ||
        t.customerEmail.toLowerCase().includes(search)
      );
    }

    return txs;
  });

  ngOnInit(): void {
    this.loadData();
    this.paymentService.getPseBanks().subscribe({
      next: (banks) => this.pseBanks.set(banks || []),
      error: () => {
        this.pseBanks.set([
          { code: '1007', name: 'Bancolombia' },
          { code: '1507', name: 'Nequi' },
          { code: '1051', name: 'Banco Davivienda' },
          { code: '1001', name: 'Banco de Bogotá' },
          { code: '1013', name: 'BBVA Colombia' }
        ]);
      }
    });
  }

  loadData(): void {
    this.loading.set(true);

    forkJoin({
      transactions: this.paymentService.getAllTransactions(),
      users: this.paymentService.getUsers(),
      types: this.paymentService.getMembershipTypes(),
      userMemberships: this.paymentService.getUserMemberships(),
      pendingDues: this.paymentService.getPendingDues()
    }).subscribe({
      next: ({ transactions, users, types, userMemberships, pendingDues }) => {
        this.transactions.set(transactions || []);
        this.membershipTypes.set(types || []);
        this.buildMemberRows(users || [], userMemberships || [], types || [], pendingDues || []);
        this.loading.set(false);
      },
      error: (err) => {
        console.error('Error loading payment data', err);
        this.loading.set(false);
      }
    });
  }

  private buildMemberRows(users: any[], userMemberships: any[], types: any[], pendingDues: any[] = []): void {
    const today = new Date();
    today.setHours(0, 0, 0, 0);

    const clientUsers = users.filter(user => {
      const roleId = Number(user.idRol ?? user.fkIdRol ?? user.id_rol ?? user.rolId);
      return roleId === 3;
    });

    const rows: MemberAccountRow[] = clientUsers.map(user => {
      const resolvedUserId = user.idUser ?? user.pkIdUsr ?? user.id;

      const userMbs = userMemberships
        .filter(m => m.userId === resolvedUserId)
        .sort((a, b) => (b.id || 0) - (a.id || 0))[0];

      let membershipName = 'Sin Membresía';
      let daysRemaining = -1;
      let status: 'AL_DIA' | 'POR_VENCER' | 'VENCIDO' | 'SIN_PLAN' = 'SIN_PLAN';
      let expirationDate: string | undefined = undefined;

      if (userMbs && userMbs.expirationDate) {
        expirationDate = userMbs.expirationDate;
        const expDate = new Date(userMbs.expirationDate);
        expDate.setHours(0, 0, 0, 0);

        const diffTime = expDate.getTime() - today.getTime();
        daysRemaining = Math.ceil(diffTime / (1000 * 60 * 60 * 24));

        const matchedType = types.find(t => t.id === userMbs.typeMembershipId);
        membershipName = matchedType ? matchedType.nameMembership : 'General';

        if (daysRemaining > 5) {
          status = 'AL_DIA';
        } else if (daysRemaining >= 0 && daysRemaining <= 5) {
          status = 'POR_VENCER';
        } else {
          status = 'VENCIDO';
        }
      }

      const userDue = pendingDues.find(d => d.userId === resolvedUserId);

      let planPrice = 35000;
      if (userMbs) {
        if (userMbs.typeMembershipId === 3) {
          planPrice = 350000;
        } else if (userMbs.typeMembershipId === 2) {
          planPrice = 60000;
        } else {
          planPrice = 35000;
        }
      }

      const dueAmount = userDue
        ? (Number(userDue.amount) >= 1000 ? Number(userDue.amount) : Math.round(Number(userDue.amount) * 1000))
        : planPrice;

      const firstName = user.nameUser || user.fName || '';
      const lastName = user.lastName || user.lName || '';
      const fullName = `${firstName} ${lastName}`.trim() || user.username || 'Usuario';

      return {
        userId: resolvedUserId,
        fullName,
        email: user.email || 'sin-correo@steelbodygym.com',
        phoneNumber: user.phoneNumber,
        document: user.nDocument,
        urlImg: user.urlImg,
        membershipId: userMbs ? userMbs.typeMembershipId : 1,
        membershipName,
        expirationDate,
        daysRemaining,
        status,
        dueAmount,
        pendingPaymentId: userDue ? userDue.id : undefined
      };
    });

    this.memberRows.set(rows);
  }

  onCashPlanChange(planId: number): void {
    this.cashForm.membershipId = Number(planId);
    if (this.cashForm.membershipId === 3) this.cashForm.amount = 350000;
    else if (this.cashForm.membershipId === 2) this.cashForm.amount = 60000;
    else this.cashForm.amount = 35000;
  }

  onOnlinePlanChange(planId: number): void {
    this.onlineForm.membershipId = Number(planId);
    if (this.onlineForm.currency === 'USD') {
      this.onlineForm.amount = this.onlineForm.membershipId === 3 ? 90 : (this.onlineForm.membershipId === 2 ? 20 : 12);
    } else {
      if (this.onlineForm.membershipId === 3) this.onlineForm.amount = 350000;
      else if (this.onlineForm.membershipId === 2) this.onlineForm.amount = 60000;
      else this.onlineForm.amount = 35000;
    }
  }

  // Action: Open Cash Payment Modal
  openCashModal(member: MemberAccountRow): void {
    if (!member) return;
    this.selectedMember.set(member);
    this.cashForm.userId = member.userId;
    this.cashForm.membershipId = member.membershipId || 1;
    this.cashForm.amount = member.dueAmount || 35000;
    this.cashForm.notes = `Renovación plan ${member.membershipName} en recepción`;
    this.cashForm.paymentMethod = 'EFECTIVO';
    this.showCashModal.set(true);
  }

  closeCashModal(): void {
    this.showCashModal.set(false);
  }

  confirmCashPayment(): void {
    if (!this.cashForm.userId || this.cashForm.amount <= 0) {
      alert('Selecciona un socio y un monto mayor a cero.');
      return;
    }

    this.isSubmitting.set(true);
    const command: CashPaymentCommand = {
      userId: this.cashForm.userId,
      membershipId: Number(this.cashForm.membershipId),
      amountInCents: Math.round(this.cashForm.amount * 100),
      currency: 'COP',
      paymentMethod: this.cashForm.paymentMethod,
      notes: this.cashForm.notes
    };

    this.paymentService.recordCashPayment(command).subscribe({
      next: (savedTx) => {
        this.isSubmitting.set(false);
        this.closeCashModal();
        this.loadData();
        this.openReceiptModal(savedTx);
      },
      error: (err) => {
        console.error('Error recording cash payment', err);
        this.isSubmitting.set(false);
        alert('Error al registrar el pago en caja: ' + extractApiError(err, 'Intente nuevamente.'));
      }
    });
  }

  // Action: Open Online Payment & Link Modal
  openOnlineModal(member: MemberAccountRow): void {
    if (!member) return;
    this.generatedLink.set(null);
    this.generatedReference.set(null);
    this.linkCopied.set(false);
    this.onlineModalMode.set('DIRECT');
    this.pseBankStep.set(false);
    this.cusPreview.set('CUS-' + Math.floor(10000000 + Math.random() * 90000000));

    this.selectedMember.set(member);
    this.onlineForm.userId = member.userId;
    this.onlineForm.membershipId = member.membershipId || 1;
    this.onlineForm.amount = member.dueAmount || 35000;
    this.onlineForm.customerEmail = member.email;
    this.onlineForm.customerName = member.fullName;
    this.onlineForm.customerPhone = member.phoneNumber || '3001234567';
    this.onlineForm.documentNumber = member.document || '1020456789';
    this.onlineForm.cardHolder = (member.fullName || 'SOCIO STEEL BODY GYM').toUpperCase();
    this.onlineForm.gateway = 'WOMPI';
    this.onlineForm.paymentMethod = 'PSE';
    this.onlineForm.currency = 'COP';
    this.showOnlineModal.set(true);
  }

  closeOnlineModal(): void {
    this.showOnlineModal.set(false);
    this.generatedLink.set(null);
    this.pseBankStep.set(false);
  }

  selectOnlineMethod(method: 'PSE' | 'CARD' | 'NEQUI' | 'PAYPAL_WALLET'): void {
    this.onlineForm.paymentMethod = method;
    this.pseBankStep.set(false);
    if (method === 'PAYPAL_WALLET') {
      this.onlineForm.gateway = 'PAYPAL';
      this.onlineForm.currency = 'USD';
      this.onlineForm.amount = this.onlineForm.membershipId === 3 ? 90 : (this.onlineForm.membershipId === 2 ? 20 : 12);
    } else {
      this.onlineForm.gateway = 'WOMPI';
      this.onlineForm.currency = 'COP';
      this.onOnlinePlanChange(this.onlineForm.membershipId);
    }
  }

  formatCardNumber(event: any): void {
    const digits = (event.target.value || '').replace(/\D/g, '').substring(0, 16);
    const groups = digits.match(/.{1,4}/g);
    this.onlineForm.cardNumber = groups ? groups.join(' ') : digits;
  }

  formatCardExpiry(event: any): void {
    const digits = (event.target.value || '').replace(/\D/g, '').substring(0, 4);
    if (digits.length >= 3) {
      this.onlineForm.cardExpiry = digits.substring(0, 2) + '/' + digits.substring(2, 4);
    } else {
      this.onlineForm.cardExpiry = digits;
    }
  }

  fillDemoCard(brand: 'VISA' | 'MASTERCARD' = 'VISA'): void {
    this.onlineForm.cardNumber = brand === 'VISA' ? '4532 8910 4242 4242' : '5412 7534 8899 5100';
    this.onlineForm.cardHolder = (this.selectedMember()?.fullName || 'SOCIO STEEL BODY GYM').toUpperCase();
    this.onlineForm.cardExpiry = '08/29';
    this.onlineForm.cardCvv = '384';
    this.onlineForm.installments = 1;
  }

  proceedToPseBankPortal(): void {
    const err = validateOnlinePaymentInput({ ...this.onlineForm, paymentMethod: 'PSE' });
    if (err) {
      alert(err);
      return;
    }
    this.pseBankStep.set(true);
  }

  processDirectOnlinePayment(): void {
    if (!this.onlineForm.userId || this.onlineForm.amount <= 0) {
      alert('Selecciona un plan y monto válido.');
      return;
    }
    const validationErr = validateOnlinePaymentInput(this.onlineForm);
    if (validationErr) {
      alert(validationErr);
      return;
    }
    this.isSubmitting.set(true);

    const rawCard = (this.onlineForm.cardNumber || '').replace(/\D/g, '');
    const last4 = rawCard.slice(-4);

    const payload: Record<string, any> = {
      userId: this.onlineForm.userId,
      membershipId: Number(this.onlineForm.membershipId),
      amountInCents: Math.round(this.onlineForm.amount * 100),
      currency: this.onlineForm.currency,
      gateway: this.onlineForm.gateway,
      paymentMethod: this.onlineForm.paymentMethod,
      simulatedOutcome: 'APPROVED',
      customerName: this.onlineForm.customerName,
      customerEmail: this.onlineForm.customerEmail,
      customerPhone: this.onlineForm.customerPhone,
      bankCode: this.onlineForm.bankCode,
      bankName: this.selectedBankName(),
      personType: this.onlineForm.personType,
      documentType: this.onlineForm.documentType,
      documentNumber: this.onlineForm.documentNumber,
      cardBrand: this.detectedCardBrand(),
      cardLast4: last4,
      cardHolder: this.onlineForm.cardHolder || 'SOCIO STEEL BODY GYM',
      installments: this.onlineForm.installments,
      nequiPhone: this.onlineForm.customerPhone,
      paypalEmail: this.onlineForm.customerEmail
    };

    this.paymentService.processOnlineCheckout('DIRECT', payload).subscribe({
      next: (savedTx) => {
        this.isSubmitting.set(false);
        this.closeOnlineModal();
        this.loadData();
        this.openReceiptModal(savedTx);
      },
      error: (err) => {
        console.error('Error processing direct online payment', err);
        this.isSubmitting.set(false);
        alert('No se pudo procesar el pago en línea: ' + extractApiError(err, 'Verifica los datos e intenta nuevamente.'));
      }
    });
  }

  generateOnlineLink(): void {
    if (!this.onlineForm.userId || this.onlineForm.amount <= 0) {
      alert('Selecciona un plan y monto mayor a cero.');
      return;
    }
    if (!(this.onlineForm.customerEmail || '').trim().includes('@')) {
      alert('Ingresa un correo electrónico válido para generar el enlace de cobro.');
      return;
    }

    this.isSubmitting.set(true);
    const command: PaymentOrderCommand = {
      userId: this.onlineForm.userId,
      membershipId: Number(this.onlineForm.membershipId),
      gateway: this.onlineForm.gateway,
      paymentMethod: this.onlineForm.paymentMethod,
      amountInCents: Math.round(this.onlineForm.amount * 100),
      currency: this.onlineForm.currency,
      customerEmail: this.onlineForm.customerEmail,
      customerName: this.onlineForm.customerName,
      customerPhone: this.onlineForm.customerPhone,
      customerDocument: this.onlineForm.documentNumber,
      customerDocumentType: this.onlineForm.documentType,
      redirectUrl: `${environment.publicWebUrl}/dashboard`
    };

    this.paymentService.initiatePayment(command).subscribe({
      next: (resp) => {
        this.isSubmitting.set(false);
        this.generatedLink.set(resp.redirectUrl);
        this.generatedReference.set(resp.reference);
        this.loadData();
      },
      error: (err) => {
        console.error('Error generating checkout link', err);
        this.isSubmitting.set(false);
        alert('No se pudo generar el enlace de pago: ' + extractApiError(err, 'Verifica los datos e intenta nuevamente.'));
      }
    });
  }

  openGeneratedCheckoutPage(): void {
    const ref = this.generatedReference();
    if (ref) {
      this.closeOnlineModal();
      this.router.navigate(['/checkout', ref]);
    }
  }

  copyLink(): void {
    const link = this.generatedLink();
    if (link) {
      navigator.clipboard.writeText(link);
      this.linkCopied.set(true);
      setTimeout(() => this.linkCopied.set(false), 2500);
    }
  }

  shareWhatsApp(): void {
    const link = this.generatedLink();
    const member = this.selectedMember();
    if (!link) return;

    const plainMsg = `Hola ${member ? member.fullName : ''}, aquí tienes tu enlace oficial para pagar tu membresía de Steel Body Gym por PSE o Tarjeta de forma segura: ${link}`;
    const text = encodeURIComponent(plainMsg);
    this.platformService.shareTextOrOpenUrl(
      'Compartir enlace de pago Steel Body Gym',
      plainMsg,
      `https://api.whatsapp.com/send?text=${text}`
    );
  }

  // Action: Open Receipt Modal
  openReceiptModal(tx: PaymentTransaction): void {
    this.selectedTransaction.set(tx);
    this.showReceiptModal.set(true);
  }

  closeReceiptModal(): void {
    this.showReceiptModal.set(false);
    this.selectedTransaction.set(null);
  }

  // Action: Open User History Modal
  openUserHistoryModal(member: MemberAccountRow): void {
    if (!member) return;
    this.selectedMember.set(member);
    this.showUserHistoryModal.set(true);
    this.userHistoryLoading.set(true);
    this.userTransactions.set([]);

    if (member.userId) {
      this.paymentService.getTransactionsByUserId(member.userId).subscribe({
        next: (txs) => {
          this.userTransactions.set(txs || []);
          this.userHistoryLoading.set(false);
        },
        error: () => {
          const cached = this.transactions().filter(t =>
            t.userId === member.userId || (t.customerEmail && t.customerEmail.toLowerCase() === member.email.toLowerCase())
          );
          this.userTransactions.set(cached);
          this.userHistoryLoading.set(false);
        }
      });
    } else {
      const cached = this.transactions().filter(t =>
        t.customerEmail && t.customerEmail.toLowerCase() === member.email.toLowerCase()
      );
      this.userTransactions.set(cached);
      this.userHistoryLoading.set(false);
    }
  }

  closeUserHistoryModal(): void {
    this.showUserHistoryModal.set(false);
  }

  printReceipt(): void {
    const tx = this.selectedTransaction();
    let member = this.selectedMember();
    if (!member && tx) {
      member = this.memberRows().find(m => 
        m.userId === tx.userId || 
        (m.email && tx.customerEmail && m.email.toLowerCase() === tx.customerEmail.toLowerCase())
      ) || null;
    }

    let dateStr = new Date().toISOString().slice(0, 10);
    if (tx?.createdAt) {
      try {
        const d = new Date(tx.createdAt);
        if (!isNaN(d.getTime())) {
          dateStr = d.toISOString().slice(0, 10);
        }
      } catch (e) {}
    }

    const rawName = member?.fullName || (tx?.customerEmail ? tx.customerEmail.split('@')[0] : 'Socio');
    const cleanName = rawName.trim()
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .replace(/\s+/g, '_')
      .replace(/[^a-zA-Z0-9_-]/g, '');

    const cleanDoc = member?.document 
      ? String(member.document).trim().replace(/[^a-zA-Z0-9]/g, '')
      : (tx?.reference ? String(tx.reference).trim() : 'Doc');

    const fileName = `${dateStr}_${cleanName}_${cleanDoc}_ReciboSteelBodyGym`;

    if (this.platformService.isNative) {
      const amountFormatted = tx ? this.formatCurrency((tx.amountInCents || 0) / 100, tx.currency) : '';
      const summary = `Recibo Oficial Steel Body Gym\nReferencia: ${tx?.reference || 'N/A'}\nSocio: ${rawName}\nMonto: ${amountFormatted}\nEstado: ${tx?.status || 'APPROVED'}\nFecha: ${dateStr}`;
      this.platformService.shareTextOrOpenUrl('Recibo Steel Body Gym', summary);
      return;
    }

    const originalTitle = document.title;
    document.title = fileName;

    window.print();

    setTimeout(() => {
      document.title = originalTitle;
    }, 1500);
  }

  formatCurrency(amount: number, currency: string = 'COP'): string {
    if (currency === 'USD') {
      return `$${amount.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} USD`;
    }
    return `$${Math.round(amount).toLocaleString('es-CO')} COP`;
  }
}
