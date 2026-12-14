import {Injectable, inject} from '@angular/core';
import {HttpClient} from '@angular/common/http';
import {Observable} from 'rxjs';
import {CreditRequest} from './credit.model';

const API = '/CREDIT-SERVICE/credits';

@Injectable({providedIn: 'root'})
export class CreditService {
  private http = inject(HttpClient);

  submit(amount: number, durationMonths: number): Observable<CreditRequest> {
    return this.http.post<CreditRequest>(API, {amount, durationMonths});
  }

  mine(): Observable<CreditRequest[]> {
    return this.http.get<CreditRequest[]>(`${API}/mine`);
  }
}
