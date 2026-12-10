import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { PaymentService, PseBank, PaymentTransaction } from '../../../core/services/payment.service';
import { PlatformService } from '../../../core/services/platform.service';
import { extractApiError, validateOnlinePaymentInput } from '../../../core/utils/validation.utils';

@Component({
  selector: 'app-checkout',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './checkout.html',
  styleUrl: './checkout.scss'
})
export class Checkout implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private paymentService = inject(PaymentService);
  private platformService = inject(PlatformService);

  reference = signal<string>('');
  loading = signal<boolean>(true);
  errorMsg = signal<string>('');
  session = signal<any | null>(null);
  pseBanks = signal<PseBank[]>([]);

  // Active Method Tab
  selectedMethod = signal<'PSE' | 'CARD' | 'NEQUI' | 'PAYPAL_WALLET'>('PSE');

  // Step state: 'FORM' -> 'PSE_BANK_PORTAL' -> 'PROCESSING' -> 'RESULT'
  step = signal<'FORM' | 'PSE_BANK_PORTAL' | 'PROCESSING' | 'RESULT'>('FORM');
  completedTx = signal<PaymentTransaction | null>(null);

  // PSE Form
  pseForm = {
    bankCode: '1007',
    personType: 'NATURAL',
    documentType: 'CC',
    documentNumber: '1020456789',
    customerName: '',
    customerEmail: '',
    customerPhone: '3001234567',
    acceptTerms: true
  };

  // Bank Portal Simulation Credentials
  bankPortalUser = signal<string>('');
  bankPortalKey = signal<string>('');
  cusPreview = signal<string>('CUS-' + Math.floor(10000000 + Math.random() * 90000000));

  // Card Form
  cardForm = {
    cardNumber: '',
    cardHolder: '',
    expiry: '',
    cvv: '',
    installments: 1,
    documentType: 'CC',
    documentNumber: '1020456789'
  };

  // Nequi Form
  nequiPhone = signal<string>('3001234567');

  // PayPal Form
  paypalEmail = signal<string>('');

  detectedBrand = computed(() => {
    const raw = (this.cardForm.cardNumber || '').replace(/\D/g, '');
    if (raw.startsWith('4')) return 'VISA';
    if (/^(5[1-5]|2[2-7])/.test(raw)) return 'MASTERCARD';
    if (/^3[47]/.test(raw)) return 'AMEX';
    return 'VISA';
  });

  selectedBankName = computed(() => {
    const found = this.pseBanks().find(b => b.code === this.pseForm.bankCode);
    return found ? found.name : 'Bancolombia';
  });

  ngOnInit(): void {
    const ref = this.route.snapshot.paramMap.get('reference') || '';
    this.reference.set(ref);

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

    if (ref) {
      this.loadCheckoutSession(ref);
    } else {
      this.loading.set(false);
      this.errorMsg.set('Referencia de pago no proporcionada.');
    }
  }

  loadCheckoutSession(ref: string): void {
    this.loading.set(true);
    this.paymentService.getCheckoutSession(ref).subscribe({
      next: (data) => {
        this.session.set(data);
        const method = (data.paymentMethod || 'PSE').toUpperCase();
        if (method === 'CARD' || method === 'NEQUI' || method === 'PAYPAL_WALLET') {
          this.selectedMethod.set(method as any);
        } else {
          this.selectedMethod.set('PSE');
        }
        this.pseForm.customerName = data.customerName || 'Socio Steel Body Gym';
        this.pseForm.customerEmail = data.customerEmail || '';
        this.pseForm.customerPhone = data.customerPhone || '3001234567';
        this.pseForm.documentNumber = data.customerDocument || '1020456789';

        this.cardForm.cardHolder = (data.customerName || 'SOCIO STEEL BODY GYM').toUpperCase();
        this.cardForm.documentNumber = data.customerDocument || '1020456789';
        this.nequiPhone.set(data.customerPhone || '3001234567');
        this.paypalEmail.set(data.customerEmail || 'socio@steelbodygym.com');

        if (data.status === 'APPROVED') {
          this.step.set('RESULT');
        }
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);
        this.errorMsg.set('No se encontró la sesión de pago o el enlace ha expirado.');
      }
    });
  }

  formatCardNumber(event: any): void {
    const digits = (event.target.value || '').replace(/\D/g, '').substring(0, 16);
    const groups = digits.match(/.{1,4}/g);
    this.cardForm.cardNumber = groups ? groups.join(' ') : digits;
  }

  formatExpiry(event: any): void {
    const digits = (event.target.value || '').replace(/\D/g, '').substring(0, 4);
    if (digits.length >= 3) {
      this.cardForm.expiry = digits.substring(0, 2) + '/' + digits.substring(2, 4);
    } else {
      this.cardForm.expiry = digits;
    }
  }

  fillDemoCard(brand: 'VISA' | 'MASTERCARD' = 'VISA'): void {
    this.cardForm.cardNumber = brand === 'VISA' ? '4532 8910 4242 4242' : '5412 7534 8899 5100';
    this.cardForm.cardHolder = (this.session()?.customerName || 'SOCIO STEEL BODY GYM').toUpperCase();
    this.cardForm.expiry = '08/29';
    this.cardForm.cvv = '384';
    this.cardForm.installments = 1;
  }

  proceedPseToBank(): void {
    const err = validateOnlinePaymentInput({
      paymentMethod: 'PSE',
      bankCode: this.pseForm.bankCode,
      documentNumber: this.pseForm.documentNumber,
      customerEmail: this.pseForm.customerEmail,
      customerPhone: this.pseForm.customerPhone
    });
    if (err) {
      alert(err);
      return;
    }
    this.bankPortalUser.set(this.pseForm.documentNumber);
    this.bankPortalKey.set('1234');
    this.step.set('PSE_BANK_PORTAL');
  }

  submitPayment(simulatedOutcome: 'APPROVED' | 'DECLINED' = 'APPROVED'): void {
    const method = this.selectedMethod();
    if (simulatedOutcome === 'APPROVED') {
      const validationErr = validateOnlinePaymentInput({
        paymentMethod: method,
        bankCode: this.pseForm.bankCode,
        documentNumber: method === 'CARD' ? this.cardForm.documentNumber : this.pseForm.documentNumber,
        customerEmail: method === 'PAYPAL_WALLET' ? this.paypalEmail() : this.pseForm.customerEmail,
        customerPhone: method === 'NEQUI' ? this.nequiPhone() : this.pseForm.customerPhone,
        cardNumber: this.cardForm.cardNumber,
        cardHolder: this.cardForm.cardHolder,
        cardExpiry: this.cardForm.expiry,
        cardCvv: this.cardForm.cvv
      });
      if (validationErr) {
        alert(validationErr);
        return;
      }
    }

    this.step.set('PROCESSING');
    const rawCard = (this.cardForm.cardNumber || '').replace(/\D/g, '');
    const last4 = rawCard.length >= 4 ? rawCard.slice(-4) : '4242';

    const payload: Record<string, any> = {
      paymentMethod: method,
      simulatedOutcome,
      bankCode: this.pseForm.bankCode,
      bankName: this.selectedBankName(),
      personType: this.pseForm.personType,
      documentType: method === 'CARD' ? this.cardForm.documentType : this.pseForm.documentType,
      documentNumber: method === 'CARD' ? this.cardForm.documentNumber : this.pseForm.documentNumber,
      customerName: this.pseForm.customerName,
      customerEmail: this.pseForm.customerEmail,
      customerPhone: this.pseForm.customerPhone,
      cardBrand: this.detectedBrand(),
      cardLast4: last4,
      cardHolder: this.cardForm.cardHolder || 'TITULAR STEEL BODY GYM',
      installments: this.cardForm.installments,
      nequiPhone: this.nequiPhone(),
      paypalEmail: this.paypalEmail()
    };

    setTimeout(() => {
      this.paymentService.processOnlineCheckout(this.reference(), payload).subscribe({
        next: (tx) => {
          this.completedTx.set(tx);
          this.session.update(s => s ? { ...s, status: tx.status, metadata: tx.metadata, gatewayTransactionId: tx.gatewayTransactionId } : s);
          this.step.set('RESULT');
        },
        error: () => {
          this.step.set('FORM');
          alert('Ocurrió un error al procesar la transacción. Intenta nuevamente.');
        }
      });
    }, 1100);
  }

  printReceipt(): void {
    if (this.platformService.isNative) {
      const s = this.session();
      const summary = `Comprobante Steel Body Gym\nReferencia: ${this.reference()}\nEstado: ${s?.status || 'APROBADO'}\nCliente: ${s?.customerName || 'Socio Steel Body Gym'}`;
      this.platformService.shareTextOrOpenUrl('Comprobante de Pago Steel Body Gym', summary);
      return;
    }
    window.print();
  }

  returnToGymWise(): void {
    this.router.navigate(['/dashboard']);
  }

  formatCurrency(amount: number, currency: string = 'COP'): string {
    if (currency === 'USD') {
      return `$${(amount || 0).toLocaleString('en-US', { minimumFractionDigits: 2 })} USD`;
    }
    return `$${Math.round(amount || 0).toLocaleString('es-CO')} COP`;
  }
}

