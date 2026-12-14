import {Component, inject, signal} from '@angular/core';
import {DecimalPipe} from '@angular/common';
import {FormsModule} from '@angular/forms';
import {AdvisorService} from './advisor.service';
import {DashboardStats} from './advisor.model';

/** Tableau de bord: compteurs par statut, delai moyen de decision, filtre de periode. */
@Component({
  selector: 'app-advisor-dashboard',
  imports: [DecimalPipe, FormsModule],
  templateUrl: './advisor-dashboard.html'
})
export class AdvisorDashboard {
  private service = inject(AdvisorService);

  from = '';
  to = '';
  stats = signal<DashboardStats | undefined>(undefined);
  error = signal<string | undefined>(undefined);

  constructor() {
    this.load();
  }

  load() {
    // Les dates saisies (jour) deviennent des instants UTC; la fin est incluse (jour suivant, exclusif).
    const from = this.from ? `${this.from}T00:00:00Z` : undefined;
    const to = this.to ? new Date(Date.parse(`${this.to}T00:00:00Z`) + 86_400_000).toISOString() : undefined;
    this.service.dashboard(from, to).subscribe({
      next: s => {
        this.stats.set(s);
        this.error.set(undefined);
      },
      error: e => this.error.set(e.error?.detail ?? 'Impossible de charger le tableau de bord.')
    });
  }

  reset() {
    this.from = '';
    this.to = '';
    this.load();
  }

  /** Delai moyen lisible: minutes, heures ou jours. */
  delay(hours: number | null | undefined): string {
    if (hours == null) return '—';
    if (hours < 1) return `${Math.round(hours * 60)} min`;
    if (hours < 48) return `${hours.toFixed(1)} h`;
    return `${(hours / 24).toFixed(1)} jours`;
  }
}
