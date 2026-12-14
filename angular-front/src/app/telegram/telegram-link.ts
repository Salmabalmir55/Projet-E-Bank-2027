import {Component, inject, signal} from '@angular/core';
import {DatePipe} from '@angular/common';
import {HttpClient} from '@angular/common/http';

interface LinkCode { code: string; expiresAt: string; }

const API = '/CREDIT-SERVICE/telegram';

/** Liaison du compte Telegram a l'identite E-Bank, depuis la session authentifiee. */
@Component({
  selector: 'app-telegram-link',
  imports: [DatePipe],
  templateUrl: './telegram-link.html'
})
export class TelegramLink {
  private http = inject(HttpClient);
  linked = signal<boolean | undefined>(undefined);
  code = signal<LinkCode | undefined>(undefined);
  error = signal<string | undefined>(undefined);

  constructor() {
    this.refresh();
  }

  refresh() {
    this.http.get<{linked: boolean}>(`${API}/status`).subscribe({
      next: s => this.linked.set(s.linked),
      error: () => this.error.set("Impossible de lire l'état de la liaison.")
    });
  }

  generate() {
    this.error.set(undefined);
    this.http.post<LinkCode>(`${API}/link-code`, {}).subscribe({
      next: c => this.code.set(c),
      error: () => this.error.set('Impossible de générer le code.')
    });
  }

  unlink() {
    this.http.delete(`${API}/link`).subscribe({
      next: () => {
        this.code.set(undefined);
        this.refresh();
      },
      error: () => this.error.set('La liaison na pas pu etre supprimee.')
    });
  }
}
