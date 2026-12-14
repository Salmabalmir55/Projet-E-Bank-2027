import {Component, inject, signal} from '@angular/core';
import {DatePipe, DecimalPipe} from '@angular/common';
import {FormsModule} from '@angular/forms';
import {HttpErrorResponse} from '@angular/common/http';
import {AdvisorService} from './advisor.service';
import {AdvisorCredit} from './advisor.model';
import {CreditStatus, STATUS_LABEL} from '../credits/credit.model';

/** Espace conseiller: demandes a traiter, acceptation ou refus avec motif obligatoire. */
@Component({
  selector: 'app-advisor-requests',
  imports: [DatePipe, DecimalPipe, FormsModule],
  templateUrl: './advisor-requests.html'
})
export class AdvisorRequests {
  private service = inject(AdvisorService);
  readonly label = STATUS_LABEL;

  filter = signal<CreditStatus | ''>('PENDING');
  requests = signal<AdvisorCredit[] | undefined>(undefined);
  error = signal<string | undefined>(undefined);
  /** Demande en cours de traitement et motif saisi. */
  selected = signal<AdvisorCredit | undefined>(undefined);
  reason = '';

  constructor() {
    this.load();
  }

  setFilter(value: string) {
    this.filter.set(value as CreditStatus | '');
    this.selected.set(undefined);
    this.load();
  }

  load() {
    this.requests.set(undefined);
    this.service.list(this.filter() || undefined).subscribe({
      next: r => this.requests.set(r),
      error: () => this.error.set('Impossible de charger les demandes.')
    });
  }

  open(request: AdvisorCredit) {
    this.selected.set(request);
    this.reason = '';
    this.error.set(undefined);
  }

  decide(decision: 'ACCEPTED' | 'REFUSED') {
    const request = this.selected();
    if (!request) return;
    if (!this.reason.trim()) {
      this.error.set('Le motif est obligatoire.');
      return;
    }
    this.service.decide(request.reference, decision, this.reason.trim()).subscribe({
      next: () => {
        this.selected.set(undefined);
        this.error.set(undefined);
        this.load();
      },
      error: (e: HttpErrorResponse) => this.error.set(e.error?.detail ?? 'La décision a échoué.')
    });
  }

  badge(status: string): string {
    return status === 'ACCEPTED' ? 'bg-success' : status === 'REFUSED' ? 'bg-danger' : 'bg-warning text-dark';
  }
}
