import {Component, inject, signal} from '@angular/core';
import {DatePipe} from '@angular/common';
import {AppNotification, NotificationService} from './notification.service';

/** Notifications de decision de credit du client. */
@Component({
  selector: 'app-notifications',
  imports: [DatePipe],
  templateUrl: './notifications.html'
})
export class Notifications {
  private service = inject(NotificationService);
  items = signal<AppNotification[] | undefined>(undefined);
  error = signal(false);

  constructor() {
    this.service.list().subscribe({
      next: n => this.items.set(n),
      error: () => this.error.set(true)
    });
  }

  read(n: AppNotification) {
    if (n.read) return;
    this.service.markRead(n.id).subscribe(updated =>
      this.items.update(list => list?.map(x => (x.id === updated.id ? updated : x))));
  }
}
