import {Injectable, inject} from '@angular/core';
import {HttpClient, HttpParams} from '@angular/common/http';
import {Observable} from 'rxjs';
import {AdvisorCredit, DashboardStats} from './advisor.model';
import {CreditStatus} from '../credits/credit.model';

const API = '/CREDIT-SERVICE/credits';

@Injectable({providedIn: 'root'})
export class AdvisorService {
  private http = inject(HttpClient);

  list(status?: CreditStatus): Observable<AdvisorCredit[]> {
    const params = status ? new HttpParams().set('status', status) : new HttpParams();
    return this.http.get<AdvisorCredit[]>(API, {params});
  }

  decide(reference: string, decision: 'ACCEPTED' | 'REFUSED', reason: string): Observable<AdvisorCredit> {
    return this.http.post<AdvisorCredit>(`${API}/${reference}/decision`, {decision, reason});
  }

  dashboard(from?: string, to?: string): Observable<DashboardStats> {
    let params = new HttpParams();
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    return this.http.get<DashboardStats>(`${API}/dashboard`, {params});
  }
}
