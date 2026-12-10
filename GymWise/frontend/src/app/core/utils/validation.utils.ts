const EMAIL_REGEX = /^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,10}$/;

/**
 * Extracts a human-readable error message from Spring Boot / ProblemDetail / custom REST error responses.
 */
export function extractApiError(err: any, fallback: string): string {
  const body = err?.error;
  if (!body) {
    return err?.message || fallback;
  }
  if (typeof body === 'string') {
    return body.trim() || fallback;
  }
  if (Array.isArray(body.errors) && body.errors.length > 0) {
    return body.errors.map((e: any) => e?.defaultMessage || String(e)).join(', ');
  }
  if (body.errors && typeof body.errors === 'object') {
    const msgs = Object.values(body.errors).filter(Boolean).map(String);
    if (msgs.length > 0) return msgs.join(', ');
  }
  if (typeof body.detail === 'string' && body.detail.trim()) {
    return body.detail.trim();
  }
  if (typeof body.message === 'string' && body.message.trim()) {
    return body.message.trim();
  }
  if (typeof body.error === 'string' && body.error.trim()) {
    return body.error.trim();
  }
  return fallback;
}

export interface OnlinePaymentValidationInput {
  paymentMethod: string;
  bankCode?: string;
  documentNumber?: string;
  customerEmail?: string;
  customerPhone?: string;
  cardNumber?: string;
  cardHolder?: string;
  cardExpiry?: string;
  cardCvv?: string;
}

/**
 * Validates online checkout / payment gateway fields for PSE, Card, Nequi, or PayPal.
 */
export function validateOnlinePaymentInput(form: OnlinePaymentValidationInput): string | null {
  const method = (form.paymentMethod || '').toUpperCase();
  const email = (form.customerEmail || '').trim();
  const phone = (form.customerPhone || '').replace(/\s+/g, '');

  if (method === 'PSE') {
    if (!form.bankCode) {
      return 'Debes seleccionar un banco autorizado para pagar por PSE.';
    }
    const doc = (form.documentNumber || '').trim();
    if (doc.length < 5) {
      return 'El número de documento para PSE debe tener al menos 5 caracteres.';
    }
    if (!EMAIL_REGEX.test(email)) {
      return 'Ingresa un correo electrónico registrado en PSE válido.';
    }
    if (phone && !/^[0-9]{10,15}$/.test(phone)) {
      return 'El celular de contacto debe contener entre 10 y 15 dígitos.';
    }
    return null;
  }

  if (method === 'CARD') {
    const cardDigits = (form.cardNumber || '').replace(/\D/g, '');
    if (cardDigits.length < 13 || cardDigits.length > 19) {
      return 'Ingresa un número de tarjeta válido (13 a 19 dígitos).';
    }
    if ((form.cardHolder || '').trim().length < 3) {
      return 'Ingresa el nombre completo del titular de la tarjeta.';
    }
    const expMatch = (form.cardExpiry || '').trim().match(/^(\d{2})\/(\d{2})$/);
    if (!expMatch) {
      return 'Ingresa la fecha de vencimiento válida en formato MM/AA.';
    }
    const expMonth = parseInt(expMatch[1], 10);
    const expYear = 2000 + parseInt(expMatch[2], 10);
    const now = new Date();
    if (expMonth < 1 || expMonth > 12 || expYear < now.getFullYear() || (expYear === now.getFullYear() && expMonth < now.getMonth() + 1)) {
      return 'La fecha de vencimiento de la tarjeta es inválida o está expirada.';
    }
    if (!/^[0-9]{3,4}$/.test((form.cardCvv || '').trim())) {
      return 'El código de seguridad (CVV) debe tener 3 o 4 dígitos.';
    }
    return null;
  }

  if (method === 'NEQUI') {
    if (!/^[0-9]{10,15}$/.test(phone)) {
      return 'Ingresa un número celular Nequi válido de 10 dígitos.';
    }
    return null;
  }

  if (method === 'PAYPAL_WALLET') {
    if (!EMAIL_REGEX.test(email)) {
      return 'Ingresa un correo electrónico válido de PayPal.';
    }
    return null;
  }

  return null;
}
