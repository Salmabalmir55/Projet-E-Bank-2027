import {Component, inject, signal} from '@angular/core';
import {DatePipe, DecimalPipe} from '@angular/common';
import {RouterLink} from '@angular/router';
import {CreditService} from './credit.service';
import {CreditRequest, STATUS_LABEL} from './credit.model';

/** Espace client: mes demandes, leur statut et le motif de la decision. */
@Component({
  selector: 'app-credit-mine',
  imports: [DatePipe, DecimalPipe, RouterLink],
  templateUrl: './credit-mine.html'
})
export class CreditMine {
  private service = inject(CreditService);
  requests = signal<CreditRequest[] | undefined>(undefined);
  error = signal(false);
  readonly label = STATUS_LABEL;

  constructor() {
    this.service.mine().subscribe({
      next: r => this.requests.set(r),
      error: () => this.error.set(true)
    });
  }

  badge(status: string): string {
    return status === 'ACCEPTED' ? 'bg-success' : status === 'REFUSED' ? 'bg-danger' : 'bg-warning text-dark';
  }
}
