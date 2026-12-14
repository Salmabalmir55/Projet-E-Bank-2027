import {Component, inject, signal} from '@angular/core';
import {FormBuilder, ReactiveFormsModule, Validators} from '@angular/forms';
import {RouterLink} from '@angular/router';
import {HttpErrorResponse} from '@angular/common/http';
import {CreditService} from './credit.service';
import {CreditRequest} from './credit.model';

/** Formulaire de depot: saisie, recapitulatif, confirmation, puis affichage de la reference. */
@Component({
  selector: 'app-credit-new',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './credit-new.html'
})
export class CreditNew {
  private fb = inject(FormBuilder);
  private service = inject(CreditService);

  form = this.fb.nonNullable.group({
    amount: [null as number | null, [Validators.required, Validators.min(1000), Validators.max(10_000_000)]],
    durationMonths: [null as number | null, [Validators.required, Validators.min(6), Validators.max(360)]]
  });

  step = signal<'form' | 'recap' | 'done'>('form');
  created = signal<CreditRequest | undefined>(undefined);
  error = signal<string | undefined>(undefined);
  sending = signal(false);

  review() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.error.set(undefined);
    this.step.set('recap');
  }

  edit() {
    this.step.set('form');
  }

  confirm() {
    const {amount, durationMonths} = this.form.getRawValue();
    this.sending.set(true);
    this.service.submit(amount!, durationMonths!).subscribe({
      next: req => {
        this.created.set(req);
        this.step.set('done');
        this.sending.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.error.set(e.error?.detail ?? "La demande n'a pas pu être enregistrée.");
        this.step.set('form');
        this.sending.set(false);
      }
    });
  }
}
