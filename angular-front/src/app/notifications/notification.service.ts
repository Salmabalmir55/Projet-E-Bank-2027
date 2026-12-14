import {Injectable, effect, inject, signal} from '@angular/core';
import {HttpClient} from '@angular/common/http';
import {Observable, tap} from 'rxjs';
import {AuthService} from '../auth/auth';

export interface AppNotification {
  id: number;
  reference: string;
  decision: 'ACCEPTED' | 'REFUSED';
  message: string;
  createdAt: string;
  read: boolean;
}

const API = '/NOTIFICATION-SERVICE/notifications';

/** Notifications du client connecte; le compteur de non lues est rafraichi toutes les 30 s. */
@Injectable({providedIn: 'root'})
export class NotificationService {
  private http = inject(HttpClient);
  private auth = inject(AuthService);

  readonly unread = signal(0);

  constructor() {
    effect(onCleanup => {
      if (!this.auth.isClient()) {
        this.unread.set(0);
        return;
      }
      this.refreshUnread();
      const timer = setInterval(() => this.refreshUnread(), 30_000);
      onCleanup(() => clearInterval(timer));
    });
  }

  refreshUnread() {
    this.http.get<{count: number}>(`${API}/mine/unread-count`).subscribe({
      next: r => this.unread.set(r.count),
      error: () => {}
    });
  }

  list(): Observable<AppNotification[]> {
    return this.http.get<AppNotification[]>(`${API}/mine`);
  }

  markRead(id: number): Observable<AppNotification> {
    return this.http.post<AppNotification>(`${API}/${id}/read`, {}).pipe(tap(() => this.refreshUnread()));
  }
}
