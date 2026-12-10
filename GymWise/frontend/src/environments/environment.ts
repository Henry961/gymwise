const isCapacitorNative = (): boolean => {
  if (typeof window === 'undefined') return false;
  const cap = (window as any).Capacitor;
  if (cap && typeof cap.isNativePlatform === 'function' && cap.isNativePlatform()) {
    return true;
  }
  return window.location.protocol === 'capacitor:' || window.location.protocol === 'ionic:';
};

const isLocalWebDev = (): boolean => {
  if (typeof window === 'undefined' || isCapacitorNative()) return false;
  const host = window.location.hostname;
  return (host === 'localhost' || host === '127.0.0.1') && window.location.port === '4200';
};

export const environment = {
  production: !isLocalWebDev(),
  apiUrl: isLocalWebDev()
    ? '/api'
    : 'https://backend-production-95c95.up.railway.app/api',
  publicWebUrl: 'https://frontend-production-9468.up.railway.app',
  apkDownloadPath: '/downloads/GymWise.apk'
};
