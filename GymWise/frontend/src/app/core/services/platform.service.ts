import { Injectable } from '@angular/core';
import { Capacitor } from '@capacitor/core';
import { App as CapApp } from '@capacitor/app';
import { StatusBar, Style } from '@capacitor/status-bar';
import { SplashScreen } from '@capacitor/splash-screen';
import { Filesystem, Directory } from '@capacitor/filesystem';
import { Share } from '@capacitor/share';

@Injectable({
  providedIn: 'root'
})
export class PlatformService {
  readonly isNative: boolean = Capacitor.isNativePlatform();

  get isStandalonePwa(): boolean {
    if (typeof window === 'undefined') return false;
    return (
      window.matchMedia?.('(display-mode: standalone)').matches === true ||
      (window.navigator as any).standalone === true
    );
  }

  /** True when running inside the installed Android/iOS APK or an installed Home Screen PWA */
  get isInstalledApp(): boolean {
    return this.isNative || this.isStandalonePwa;
  }

  get isIOS(): boolean {
    if (typeof navigator === 'undefined') return false;
    return /iPad|iPhone|iPod/.test(navigator.userAgent) ||
      (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
  }

  get isAndroid(): boolean {
    if (typeof navigator === 'undefined') return false;
    return /Android/i.test(navigator.userAgent);
  }

  async initNativeShell(onHardwareBack: () => boolean): Promise<void> {
    if (typeof document !== 'undefined' && this.isInstalledApp) {
      document.documentElement.classList.add('gymwise-installed-app');
    }
    if (!this.isNative) return;

    try {
      await StatusBar.setOverlaysWebView({ overlay: false });
      await StatusBar.setStyle({ style: Style.Dark });
      await StatusBar.setBackgroundColor({ color: '#0B0F19' });
    } catch {
      // StatusBar plugin optional on web/unsupported targets
    }

    try {
      await SplashScreen.hide();
    } catch {
      // Ignore if already hidden
    }

    try {
      await CapApp.addListener('backButton', ({ canGoBack }) => {
        const handled = onHardwareBack();
        if (!handled) {
          if (canGoBack && typeof window !== 'undefined' && window.history.length > 1) {
            window.history.back();
          } else {
            CapApp.minimizeApp();
          }
        }
      });
    } catch {
      // Ignore listener setup errors outside native shell
    }
  }

  async exportBinaryFile(
    filename: string,
    mimeType: string,
    buffer: ArrayBuffer,
    shareTitle: string
  ): Promise<void> {
    if (this.isNative) {
      const base64Data = this.arrayBufferToBase64(buffer);
      await Filesystem.writeFile({
        path: filename,
        data: base64Data,
        directory: Directory.Cache
      });
      const uriResult = await Filesystem.getUri({
        path: filename,
        directory: Directory.Cache
      });
      await Share.share({
        title: shareTitle,
        text: shareTitle,
        url: uriResult.uri,
        dialogTitle: shareTitle
      });
      return;
    }

    const blob = new Blob([buffer], { type: mimeType });

    // iOS / Mobile PWA native file share fallback
    if (this.isStandalonePwa && typeof navigator !== 'undefined' && 'canShare' in navigator) {
      try {
        const file = new File([blob], filename, { type: mimeType });
        if (navigator.canShare({ files: [file] })) {
          await navigator.share({ title: shareTitle, files: [file] });
          return;
        }
      } catch {
        // Fallback to anchor download if user cancelled or unsupported
      }
    }

    const url = window.URL.createObjectURL(blob);
    const anchor = document.createElement('a');
    anchor.href = url;
    anchor.download = filename;
    anchor.click();
    window.URL.revokeObjectURL(url);
  }

  async exportHtmlDocumentOrPrint(
    filenameWithoutExt: string,
    htmlContent: string,
    shareTitle: string,
    webPrintFallback: () => void
  ): Promise<void> {
    if (this.isNative) {
      const encoder = new TextEncoder();
      const bytes = encoder.encode(htmlContent);
      await this.exportBinaryFile(
        `${filenameWithoutExt}.html`,
        'text/html',
        bytes.buffer as ArrayBuffer,
        shareTitle
      );
      return;
    }
    webPrintFallback();
  }

  async shareTextOrOpenUrl(title: string, text: string, fallbackWebUrl?: string): Promise<void> {
    if (this.isNative) {
      await Share.share({
        title,
        text,
        dialogTitle: title
      });
      return;
    }
    if (fallbackWebUrl && typeof window !== 'undefined') {
      window.open(fallbackWebUrl, '_blank');
    }
  }

  private arrayBufferToBase64(buffer: ArrayBuffer): string {
    const bytes = new Uint8Array(buffer);
    const chunkSize = 0x8000;
    let binary = '';
    for (let i = 0; i < bytes.length; i += chunkSize) {
      const slice = bytes.subarray(i, i + chunkSize);
      binary += String.fromCharCode(...slice);
    }
    return window.btoa(binary);
  }
}
